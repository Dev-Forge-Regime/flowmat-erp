#!/usr/bin/env bash
# Brings up deploy/compose.example.yaml with a made-up FlowMat, and tries what docs/install.md says: the site, a back-up, losing the
# database, and restoring it. Under a project name of its own and on a free port, and everything of it is removed at the end.
#   scripts/try-install.sh        the image flowmat-erp:local must be there (docker build -t flowmat-erp:local .)
set -euo pipefail
cd "$(dirname "$0")/.."

work=$(mktemp -d)
project="erp-try-$$"
port=$(node -e "const s=require('net').createServer().listen(0,'127.0.0.1',()=>{console.log(s.address().port);s.close()})")
cat >"$work/env" <<EOF
ERP_DB_PASSWORD=$(head -c 24 /dev/urandom | od -An -tx1 | tr -d ' \n')
FLOWMAT_ORIGIN=http://flowmat:8080
SITE=http://localhost
HTTP_PORT=127.0.0.1:$port
HTTPS_PORT=127.0.0.1:0
EOF
export COMPOSE="docker compose -p $project -f deploy/compose.example.yaml -f deploy/test/fake-flowmat.yaml --env-file $work/env"
cleanup() { status=$?; [ $status = 0 ] || $COMPOSE logs --tail 40 erp proxy; $COMPOSE down -v --timeout 5 >/dev/null 2>&1 || true; rm -rf "$work"; exit $status; }
trap cleanup EXIT

site="http://localhost:$port"
fail() { echo "FAILED: $*" >&2; exit 1; }
# check <what> <expected> <actual>
check() { [ "$2" = "$3" ] || fail "$1: expected $2, got $3"; echo "ok: $1"; }
code() { curl -s -o /dev/null -w '%{http_code}' "$@"; }
as_kim() { curl -fs -H 'Authorization: Bearer kim' -H 'Content-Type: application/json' "$@"; }
# What is in stock, as the ledger and the stock records both have it.
items() { as_kim "$site/erp-api/inventories?projectId=p1" | node -p "JSON.parse(require('fs').readFileSync(0)).data.map((one) => one.location + ' ' + Number(one.quantity)).sort().join(',')"; }
ledger() { $COMPOSE exec -T erp-db psql -h 127.0.0.1 -U erp -d erp -Atc "select coalesce(sum(quantity_delta),0)::int from inventory_transaction"; }
add() { as_kim -d "{\"projectId\":\"p1\",\"itemId\":\"$item\",\"quantity\":$2,\"location\":\"$1\"}" "$site/erp-api/inventories" >/dev/null; }
flour() { item=$(as_kim -d '{"projectId":"p1","itemCode":"FLOUR","itemName":"flour","itemType":"raw_material","unitId":"unit_kg"}' "$site/erp-api/items" | node -p "JSON.parse(require('fs').readFileSync(0)).data.itemId"); }

$COMPOSE up -d --wait --no-build
check "the service runs as an ordinary user" erp "$($COMPOSE exec -T erp id -un)"
check "FlowMat is at /" 1 "$(curl -fs "$site/" | grep -c 'made-up FlowMat')"
check "FlowMat's own ERP paths stay FlowMat's" 404 "$(code -H 'Authorization: Bearer kim' "$site/api/inventories?projectId=p1")"
check "the ERP's screens are at /erp/" 1 "$(curl -fs "$site/erp/" | grep -c '<title>FlowMat ERP</title>')"
check "/erp goes there too" /erp/ "$(curl -s -o /dev/null -w '%{redirect_url}' "$site/erp" | sed "s#^$site##")"
check "an address of a screen gets the page" 1 "$(curl -fs "$site/erp/projects/p1/overview" | grep -c '<title>FlowMat ERP</title>')"
asset=$(curl -fs "$site/erp/" | grep -o '/erp/assets/[^"]*\.js' | head -1)
check "a built file is kept by browsers" 1 "$(curl -fsI "$site$asset" | grep -ci 'cache-control:.*immutable')"
check "the page itself is asked for again" 1 "$(curl -fsI "$site/erp/" | grep -ci 'cache-control: no-cache')"
check "a built file that is not there is not the page" 404 "$(code "$site/erp/assets/none.js")"
check "the API wants a sign-in" 401 "$(code "$site/erp-api/inventories?projectId=p1")"
check "someone else's project is refused" 403 "$(code -H 'Authorization: Bearer lee' "$site/erp-api/inventories?projectId=p1")"
check "the service's own health is not on the site" 404 "$(code "$site/erp-api/actuator/health")"

flour
add before 7
deploy/backup.sh "$work/erp.dump"
add after 5
check "both are in stock" "after 5,before 7" "$(items)"

# The volume is gone, as with a lost disk; the service starts on an empty database, and the back-up brings the stock back.
$COMPOSE rm -sfv erp erp-db >/dev/null
docker volume rm "${project}_erp-data" >/dev/null
$COMPOSE up -d --wait --no-build
check "a new database is empty" "" "$(items)"
if deploy/restore.sh "$work/erp.dump" 2>/dev/null; then fail "a restore must be confirmed"; fi
# Cut in its data, where its list of contents is still whole.
head -c -20 "$work/erp.dump" >"$work/cut.dump"
$COMPOSE exec -T erp-db pg_restore --list <"$work/cut.dump" >/dev/null || fail "the cut back-up should still list its contents"
flour
add kept 1
if deploy/restore.sh "$work/cut.dump" --replace-everything 2>/dev/null; then fail "a cut back-up must be refused"; fi
check "a cut back-up changes nothing" "kept 1" "$(items)"
deploy/restore.sh "$work/erp.dump" --replace-everything
check "the stock from before the back-up is back" "before 7" "$(items)"
check "and the ledger adds up to it" 7 "$(ledger)"
item=$(as_kim "$site/erp-api/items?projectId=p1" | node -p "JSON.parse(require('fs').readFileSync(0)).data[0].itemId")
add again 2
check "and new stock can be added" "again 2,before 7" "$(items)"
echo "All good."
