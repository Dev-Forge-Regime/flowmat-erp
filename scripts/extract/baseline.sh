#!/usr/bin/env bash
# Writes V1__erp_baseline.sql: the ERP modules' tables as FlowMat's migrations leave them (docs/extraction.md).
#   scripts/extract/baseline.sh <FlowMat clone> <commit> > src/main/resources/db/migration/V1__erp_baseline.sql
# More tables of FlowMat can be named after the commit: that is how src/test/resources/flowmat-source/ is written, FlowMat's side
# of the rehearsal of docs/data-copy.md.
# Uses a throwaway Postgres container. Only until V1 reached main; after that a change is a new migration.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
repo=$(git -C "$here" rev-parse --show-toplevel)
source=$1
commit=$(git -C "$source" rev-parse --verify "$2^{commit}")
box="erp-baseline-$$"
trap 'docker rm -f "$box" >/dev/null 2>&1 || true' EXIT
docker run -d --name "$box" -e POSTGRES_PASSWORD=throwaway --tmpfs /var/lib/postgresql/data postgres:16 -c fsync=off >/dev/null
until docker exec "$box" pg_isready -q -h 127.0.0.1 -U postgres; do sleep 0.3; done

migrations=flowmat_backend/src/main/resources/db/migration
last=
{
	while read -r name; do
		echo "BEGIN;"
		git -C "$source" show "$commit:$migrations/$name"
		echo "; COMMIT;"
		last=$name
	done < <(git -C "$source" ls-tree --name-only "$commit:$migrations" | grep -E '^V[0-9]+__.*\.sql$' | sort -V)
} | docker exec -i "$box" psql -q -v ON_ERROR_STOP=1 -U postgres -d postgres >/dev/null

# The tables the modules' entities are kept in, and the outbox.
tables=$( { while read -r module; do
		grep -rhoE '@Table\(name ?= ?"[a-z_]+"' "$repo/modules/$module/src/main" || true
	done < "$here/modules.txt"; grep -rhoE '@Table\(name ?= ?"[a-z_]+"' "$repo/modules/platform/src/main"; printf '%s\n' "${@:3}"; } |
	sed -E 's/.*"(.*)"/\1/' | sort -u)

python3 - "$box" "$commit" "$(git -C "$source" ls-tree --name-only "$commit:$migrations" | sort -V | tail -1 | sed -E 's/__.*//')" $tables <<'PY'
import re, subprocess, sys
box, commit, last, tables = sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4:]
dump = subprocess.run(["docker", "exec", box, "pg_dump", "-U", "postgres", "--schema-only", "--no-owner", "--no-privileges",
                       "--no-comments", *[a for t in tables for a in ("-t", "public." + t)], "postgres"],
                      check=True, capture_output=True, text=True).stdout
dump = "\n".join(l for l in dump.splitlines() if not re.match(r"(--|SET |SELECT pg_catalog|\\)", l)).replace("public.", "")
out, cut = [], []
for statement in (s.strip() for s in re.split(r";\n", dump + "\n") if s.strip()):
    key = re.search(r"ALTER TABLE ONLY (\w+)\s+ADD CONSTRAINT \w+ FOREIGN KEY \((\w+(?:, \w+)*)\) REFERENCES (\w+)", statement)
    if key and key.group(3) not in tables:
        cut.append(f"{key.group(1)}.{key.group(2)} -> {key.group(3)}")
    else:
        out.append(statement.rstrip(";") + ";")
print(f"-- The ERP's tables as FlowMat {commit[:8]} has them after V1 to {last}, written by scripts/extract/baseline.sh.")
print("-- Foreign keys to tables that are not here were left out; their columns stay as values:")
for line in sorted(cut):
    print("--   " + line)
print("\n" + "\n\n".join(out))
PY
