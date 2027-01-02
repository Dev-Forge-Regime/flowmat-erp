# Taking changes from FlowMat

Until a project is switched, FlowMat's ERP modules are the live copy and change there first. `scripts/extract/extract.sh` takes them out with their history, as a branch. The same FlowMat commit gives the same commit ids, so a later run adds to the branch and a merge brings only what is new.

```bash
scripts/extract/extract.sh <FlowMat clone with its whole history> <commit>     # needs git-filter-repo
git switch -c feature/<what> origin/dev && git merge flowmat-history
```

Then, until `V1` reached `main`, write it again; afterwards add a migration with the same changes instead:

```bash
scripts/extract/baseline.sh <FlowMat clone> <commit> > src/main/resources/db/migration/V1__erp_baseline.sql
```

A pull request with extracted commits has to be **merged, not squashed**, or the next merge has no common history.

## What is taken

`scripts/extract/modules.txt` (whole modules), `shared.txt` (single files of `platform`, `project`, `notification`, `rule`) and `tests.txt`. Changing a list changes every commit id after the file's first commit, so copy a new test by hand instead.

Commits keep their authors and dates. In messages `#12` became `FlowMat-12`, a FlowMat pull request, and names lost their `@`. References to `docs/...` in comments are to FlowMat's documents.

Last taken: FlowMat `dev` at `@COMMIT@`.

## What is different here

- `rule`'s three contract types moved into `inventory`'s public API: three import lines in `InventoryServiceImpl`. No other line of the modules' main code changed.
- New: the FlowMat client (`platform`, `global.flowmat`), the implementations in `project`, `WithoutRules`, `WithoutNotifications`, `UnitAccessPreparation`.
- Not taken: accounts, login, files, mail, API document.

## Tests

@TESTS@

The tests came unchanged except where noted below. They run against a made-up FlowMat (`src/test/java/.../standin`) through the real client. It has FlowMat's tables in a schema of its own, for tests that set up users and projects with SQL, and keeps notifications, so tests still prove who would be told.

- Five tests that call a service directly sign in through the request instead of Spring Security.
- The two isolation sweeps and `ProjectAccessStructureTest` lost the endpoints and methods of other products; their limits were set to what is left.

Left in FlowMat: tests that also use production, quality, equipment, workforce or flows, such as `BomIntegrationTest`, `LotIntegrationTest`, `WarehouseTaskIntegrationTest` and `SalesReservationIntegrationTest`.
