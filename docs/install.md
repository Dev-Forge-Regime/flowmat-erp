# Installing and looking after the ERP

One image holds the service and its screens. [`deploy/compose.example.yaml`](../deploy/compose.example.yaml) runs it with a Postgres of its own and a proxy that puts FlowMat at `/`, this ERP's screens at `/erp/` and its API at `/erp-api/`. It is an example to copy; this repository deploys nothing. Installing moves no data from FlowMat and switches nobody over ([ADR-001](adr/ADR-001-standalone-service.md)).

## Two ERPs behind one address

**FlowMat has an ERP of its own, and this service's API has the same paths and bodies:** FlowMat's `/api/sales-orders` is here `/erp-api/sales-orders`. The two have separate databases, and a document number such as `SO-0001` can be in both.

- FlowMat's screens call `/api` and go on using FlowMat's own ERP. Nothing they show comes from this service. The screens at `/erp/` look the same and show this service's data only; a line at the top of each says so.
- **Do not route single paths of `/api` to this service**, such as `/api/sales-orders`. FlowMat's production, inspections, CRM and file imports would go on writing to FlowMat's stock while its screens show this one.
- Keep each project in one of the two. Nothing stops a user from entering the same order in both, and nobody adds the two up.
- A project that also uses production has to stay in FlowMat (ADR-001, "Who has to wait").

## Install

Needs Docker with Compose, and a running FlowMat the containers can reach. FlowMat answers who is signed in and which projects they have, so **while FlowMat is down every request here is refused with 502**.

```bash
docker build -t flowmat-erp:local .
cp deploy/env.example deploy/.env && chmod 600 deploy/.env     # then fill it in; git ignores it
docker compose -f deploy/compose.example.yaml --env-file deploy/.env up -d --wait
```

People use `SITE` for both: FlowMat at `/`, this ERP at `/erp/`. One sign-in is good for both.

- **Use `https://` for anything but a trial on the same machine.** The token is all it takes to act as its user, and browsers give some of what the screens need to secure pages only.
- Keep a copy of `deploy/.env` where you keep other secrets. Postgres takes `ERP_DB_PASSWORD` only when its volume is new; changing the file later does not change the database.
- Give each version a tag of its own (`flowmat-erp:2027-01-05`) and name it in `ERP_IMAGE`, so the one before is still there.
- If another proxy is there already, such as the MES's or the CRM's, copy the two `/erp` routes and `/erp-api/*` from [`deploy/Caddyfile`](../deploy/Caddyfile) and leave `proxy` out. The proxy must share a network with `erp`.

## Back up

```bash
deploy/backup.sh /safe/place/erp-$(date +%F).dump
```

The service keeps running. **The file holds customers, prices, invoices and bank names**: only its owner can read it; keep it on another machine and delete old ones. It has the ERP's records only. Projects, members and users are in FlowMat's own back-up; the ERP keeps only their ids, so take the two close together.

## Restore

Everything written since the back-up is lost, so if the database still answers, back it up first.

```bash
deploy/restore.sh /safe/place/erp-2027-01-05.dump --replace-everything
```

It reads the whole file first and refuses one that is cut short, before anything stops. Then it stops the service, replaces the database in one transaction, and starts the service. If the restore itself fails, the database is as it was and the service stays stopped.

Afterwards:

- Receipts, shipments and payments made after the back-up are missing though the goods and the money moved. Count the stock and compare with the bank before going on.
- **Document numbers are given out again.** An invoice sent to a customer after the back-up has a number that the next invoice will also get. Enter the lost ones again first, in order.

## Upgrade

Flyway changes the database as the new version starts, and there is no script that changes it back. So:

1. `deploy/backup.sh <file>`
2. Build or pull the new image, and name it in `ERP_IMAGE`.
3. `docker compose -f deploy/compose.example.yaml --env-file deploy/.env up -d --wait`

To go back: name the old image in `ERP_IMAGE` and restore the back-up of step 1. The old image alone is not enough.

Postgres 16 to 17 is not an upgrade of this kind: the new one does not read the old volume. Back up, start with an empty volume, restore.

## When it is down

Start with `docker compose -f deploy/compose.example.yaml --env-file deploy/.env ps`, then `logs --tail 100 erp`.

| What you see | Look at |
|---|---|
| Nothing opens, FlowMat neither | `proxy`: its log, ports 80 and 443, the certificate |
| FlowMat opens, `/erp/` and `/erp-api/` answer 502 without a JSON message | `erp` is not running; its log says why |
| `/erp-api/` answers 502 with a JSON message | FlowMat, or `FLOWMAT_ORIGIN`. The log says "FlowMat did not answer". The ERP stays healthy then |
| `erp` restarts again and again | The end of its log. `password authentication failed`: `.env` and the volume differ. `Migration … failed` or `Validate failed`: go back as above |
| `erp` runs but is `unhealthy` | `erp-db`, and the disk: `df -h` |
| 403 "This project's edition leaves out ERP" | The project's owner turns ERP on in FlowMat's project settings |
| The log says "FlowMat is asked … inside a transaction" | Report it: that request holds a database connection while FlowMat answers |

Health: `docker compose … exec erp wget -qO- http://127.0.0.1:8083/api/actuator/health`. It is not on the public site.

## What was tried

`scripts/try-install.sh` does the above on throwaway containers with a made-up FlowMat, and CI runs it on every pull request with the image built from the `Dockerfile`: the routes, the screens and their caching, the refusals, stock entered, a back-up, the volume lost, a cut back-up refused, the restore, and that the ledger still adds up. Not tried: a real certificate, an upgrade between two versions, large databases.
