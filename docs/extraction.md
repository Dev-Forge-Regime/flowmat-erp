# Taking changes from FlowMat

Until a project is switched, FlowMat's ERP modules are the live copy and change there first. `scripts/extract/extract.sh` takes them out with their history, as a branch. The same FlowMat commit gives the same commit ids, so a later run adds to the branch and a merge brings only what is new.

```bash
scripts/extract/extract.sh <FlowMat clone with its whole history> <commit>     # needs git-filter-repo 2.47.0
git switch -c feature/<what> origin/dev && git merge flowmat-history
```

Another version may give other commit ids. Install this one outside the repository:

```bash
echo 'git-filter-repo==2.47.0 --hash=sha256:2cd04929b9024e83e65db571cbe36aec65ead0cb5f9ec5abe42158654af5ad83' > /tmp/filter-repo.txt
pip install --only-binary :all: --require-hashes -r /tmp/filter-repo.txt
```

Then, until `V1` reached `main`, write it again; afterwards add a migration with the same changes instead:

```bash
scripts/extract/baseline.sh <FlowMat clone> <commit> > src/main/resources/db/migration/V1__erp_baseline.sql
```

FlowMat's tables for the rehearsal of the [data copy](data-copy.md) come from the same script, with FlowMat's other tables that the copy looks at named after the commit. Write them again with `V1`:

```bash
scripts/extract/baseline.sh <FlowMat clone> <commit> project project_edition work_order production_run stock_allocation quality_inspection \
  inspection_standard opportunity integration_job flow_rule nonconformity project_product_move > src/test/resources/flowmat-source/V200.sql
```

A pull request with extracted commits has to be **merged, not squashed**, or the next merge has no common history.

## What is taken

`scripts/extract/modules.txt` (whole modules), `shared.txt` (single files of `platform`, `project`, `notification`, `rule`) and `tests.txt`. Changing a list changes every commit id after the file's first commit, so copy a new test by hand instead.

Commits keep their authors and dates. In messages `#12` became `FlowMat-12`, a FlowMat pull request, and names lost their `@`. References to `docs/...` in comments are to FlowMat's documents.

Last taken: FlowMat `dev` at `62838ecc`, modules and screens.

## Screens

`scripts/extract/extract.sh <FlowMat clone> <commit> web-shell` takes the screens of one area, listed in `scripts/extract/web-shell.txt`, as the branch `flowmat-web-shell` with their history. The areas so far are `web-shell`, `web-stock` (items, units, stock, LOTs, places), `web-buying` (partners, suppliers, purchase orders and receipts), `web-sales` (quotes, sales orders, reservations, shipments, returns, prices, margins), `web-billing` (invoices, receivables, payables, month closing, expenses, cash, ledgers) and `web-bom-and-warehouse` (BOMs, warehouse tasks, stock counts and count plans). Each area has its own list and branch, and a file is in one list only, so a new area does not change the ids of an older one. Merge the branch as above, and merge the pull request with a merge commit.

What is different in `web/` from FlowMat's screens:

- `httpClient` sends accounts and projects to `/api` and everything else to `/erp-api`.
- The menu, the routes and the start page have only what is here. An address that is not says so. Project settings and the password are links to FlowMat.
- The overview leaves out open deals (CRM) and work orders (MES).
- Items, stock and LOTs leave out inspections, receipt checks and defects (quality) and the needs of open work orders (production). Of the files that also serve equipment and workers, `versionHistoryModel` and `equipmentScheduleModel`, only the one function that is used is here.
- Purchase orders leave out receipt checks, and a return to a supplier cannot be tied to a nonconformity (quality). A return made in FlowMat that names one still shows its number.
- BOMs leave out what the stock can make now and actual against planned scrap, whose figures FlowMat's production module works out. A pick list is for items, not for a work order (MES).
- Sales orders leave out opening a quote from a deal (CRM), planning production and cancelling work orders with an order (MES).
- Shipping also reloads what can still be held for the order (`useSalesShipments`); FlowMat shows the old amount until the page is opened again.
- Found by clicking through the less used functions: a BOM revision's cost is read again after its lines change; the BOM line form fits its panel; LOT and where-used rows open from the keyboard; messages, import problems and the ledger's own notes that were still in English are in Korean (`errorMessage`, `ledgerNote`, `serverMessages.ko.json`).
- Quantities typed for a shipment, a hold or an offset stay when the choices are read again (`ShipPanel`, `ReservePanel`, `OffsetForm`). FlowMat puts its suggestion back over them.
- The item list and the stock analysis draw 200 rows at a time (`firstRows.ts`). Searching still covers all.
- The wide tables of the cash book and the cash forecast take the keyboard, and the button that opens a customer's documents is named by the words on it.
- Words that only this service has are at the end of `shared/i18n/ko.ts`. Secondary text is no longer faded, because it was too pale to read (`src/readable.css`).

## What is different here

- `rule`'s three contract types moved into `inventory`'s public API: three import lines in `InventoryServiceImpl`. No other line of the modules' main code changed.
- New: the FlowMat client (`platform`, `global.flowmat`), the implementations in `project`, `WithoutRules`, `WithoutNotifications`, `UnitAccessPreparation`.
- Not taken: accounts, login, files, mail, API document.

## Tests

Of FlowMat's 173 test files taken, 158 are unchanged. They run against a made-up FlowMat (`src/test/java/.../standin`) through the real client. It has FlowMat's tables in a schema of its own, for tests that set up users and projects with SQL, and keeps notifications, so tests still prove who would be told.

Changed, apart from the base class and imports:

- Five tests that call a service directly sign in through the request instead of Spring Security.
- The two isolation sweeps and `ProjectAccessStructureTest` cover the ERP's endpoints and methods only, with limits set to what there is: 132 reads, 134 writes and at least 234 methods.
- `PurchaseOrderSearchIntegrationTest` no longer inserts a nonconformity, whose table is not here.
- **Behaviour that differs** ([ADR-001](adr/ADR-001-standalone-service.md#what-differs-from-flowmat)): `PurchaseApprovalSafetyIntegrationTest` has one test turned around, `PurchaseApprovalStageSafetyIntegrationTest` and `PurchaseApprovalOwnerTransferStageIntegrationTest` were not taken, and `OutboxIntegrationTest` expects nobody to be told.

Left in FlowMat: tests that also use production, quality, equipment, workforce or flows, such as `BomIntegrationTest`, `LotIntegrationTest`, `WarehouseTaskIntegrationTest` and `SalesReservationIntegrationTest`. What they prove about the ERP is proven there, on the same code.
