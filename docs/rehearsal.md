# ERP extraction rehearsal

2027-01-01, from FlowMat `dev` 3754e7c4. This is step R1 of FlowMat ADR-110. Nothing was cut over and FlowMat was not changed.

## Result

The ERP modules compile and start without MES, CRM or the flow engine.

| Check | Result |
|---|---|
| Boot jar on an empty Postgres 16, Hibernate `validate` | ready in about 10 s |
| Over HTTP: log in, purchase, receive, order, confirm, ship, invoice, collect | balance 0, stock 6 of 10, no error logged |
| `ErpAloneJourneyIntegrationTest` (also pays the supplier and compares stock with the ledger) | passes |
| 147 test classes, one of them new, 566 tests | all pass; line and branch coverage over 45% and 30% |

## What is here

- History: 198 FlowMat commits that touched these files, with their authors and dates. Commit ids differ. `(#123)` in a message is a FlowMat pull request. Three annotation names lost their `@` so that they mention nobody, and the owner's address is the GitHub noreply one.
- ERP modules: `catalog`, `bom`, `inventory`, `purchasing`, `partner`, `sales`, `billing`.
- Copied whole from FlowMat: `platform`, `project`, `notification`, `rule`.
- New: build files, `V1__erp_baseline.sql` (103 tables dumped after FlowMat V1 to V190), `V2__reference_data.sql`, and `standalone/WithoutMes`.

## Foreign keys

Two foreign keys left the ERP tables. Both were dropped from the baseline and their columns kept as values.

| ADR-081 | From | To |
|---|---|---|
| #16 | `warehouse_task.work_order_id` | `work_order` (MES) |
| #17 | `warehouse_task.allocation_id` | `stock_allocation` (MES today; stays inside ERP if ADR-110 decision 5 is approved) |

Keys that point into ERP from MES are not visible here. They are #11 to #14 and #18 to #20 in ADR-081 and must be cut on the FlowMat side.

## What still points at FlowMat

| What | Why it matters |
|---|---|
| `platform`, `project`, `notification`, `rule` are copies, with users, login and projects in this database | ADR-110 decision 3 replaces them with calls to FlowMat. Not tried here |
| Foreign keys to `project` | Go away with the above |
| `catalog` still holds equipment | Moves to MES in step C2a |
| `inventory` does not start without `PickWorkOrders`, `WorkOrderAllocations` and `LotReceiptChecks` | `WithoutMes` answers them with "nothing". FlowMat should ship such defaults |
| `EditionModule` and the edition table know MES and flow | A project here can turn on products that do not exist |
| Scheduled reminders, except stock alerts | They live in FlowMat's root project |
| Screens, API contract file, file import by `integration` | Not moved |
| Javadoc links to `docs/architecture/...` | Point at FlowMat documents |

## Tests left out

Tests that name another product's code, paths or tables were not taken. Nine more were removed because they failed for a reason outside ERP:

- FlowMat migration files that are not here: `DemoSeedCleanupMigrationTest`, `EquipmentCalendarVersionMigrationIntegrationTest`, `ItemIdentityMigrationIntegrationTest`, `OrganizationSecurityRegressionIntegrationTest`, `ProdMigrationIsolationTest`, `PurchaseOrderSupplierMigrationIntegrationTest`, `SupplierPartnerMigrationIntegrationTest`
- An MES endpoint: `BuildableQuantityIntegrationTest`
- The API contract file: `OpenApiContractTest`

`OrganizationSecurityRegressionIntegrationTest` has other cases that would pass; bring it back in a real extraction.

## Not tried

Moving data, two services talking to each other, running next to FlowMat, load, backup and restore.
