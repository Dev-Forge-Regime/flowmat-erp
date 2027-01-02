# ADR-002: Going back to FlowMat after a switch

Date: 2027-01-02. Status: **Proposed.** Implements the tool and the time limit that FlowMat ADR-110 decision 4 asks for before its step R5 can even be requested. Nothing is switched over, and nothing here switches or returns a company: both stay the owner's decision.

## The question

[The copy](../data-copy.md) puts a project's ERP records here. From the first document written here, FlowMat's tables are old. If the new service then has to be given up, what was written here must get back into FlowMat, or be lost.

What makes it hard:

- **FlowMat's rows cannot be deleted and put back.** `inspection_standard`, `nonconformity`, `work_instruction`, `equipment_changeover` and `stock_allocation` point to `item`, `lot_master` and `inventory` with foreign keys.
- FlowMat's tables hold other companies' records too, and those companies are working.
- Documents numbered here are with customers and suppliers. The number is the count of documents plus one, so a lost document means its number is given out again.
- Two databases cannot be written in one transaction.

## The ways

| | A. Bring the whole state back | B. Replay what changed since | C. Forward only, repair here |
|---|---|---|---|
| How | Compare each table with FlowMat's by id; add, change and delete rows until FlowMat has what is here | Keep a log of every write here, and enter it in FlowMat again | Never go back. Fix the service, or restore its back-up |
| Documents numbered here | Kept, same number | Kept only if replayed in the same order; numbers are given anew by FlowMat's code | Kept. After a restore, those since the back-up are lost |
| Closed months | Kept | A document of a month closed since is refused on replay | Kept |
| Stock booked | The ledger's rows come back as they are; stock equals the ledger | Booked again: new ids and times; a refusal in the middle leaves half | Kept |
| Rows other modules point to | Stay, since a row is changed and not replaced. A row that is pointed to and was deleted here stops the return | Stay | Not touched |
| Alerts sent | Not sent again; what was not yet sent here is not sent | Every one is sent again | Not touched |
| What it needs | Nobody wrote the project's ERP records in FlowMat since the switch; the same tables on both sides | A log of every write, which does not exist, and every request accepted again | The service can be repaired. Of no use if it is the service that fails |
| Safe for | As long as FlowMat's side is as the switch left it | Less with every write | Always, but it is not going back |

## Decision

**A, and C once A is no longer offered.** A has one rule an owner can check: afterwards both sides say the same, by the check used for the copy. B would be a second way to book stock and money, and is trusted least when it is needed most.

1. **The copy writes down what it left**: for each project and table, the rows and a checksum, in a table of this service (`flowmat_copy`, V3, only added). In a file it could be lost, and then there is no proof and no way back.
2. **Refused unless the project is marked as moved in FlowMat**, and run under that project's lock there (FlowMat ADR-124): every ERP write in FlowMat takes the shared lock and reads the mark, the tools take the exclusive one. The copy does the same. There is no switch to do without: a rehearsal marks its copy of FlowMat as on the day.
3. **Refused unless FlowMat is exactly as the switch left it.** Any difference in a table of the project's ERP records is named. Two tables are left out: `stock_alert`, which FlowMat's own sweep opens and closes, and `unit_master`, which all companies share. A project that began to use production, inspections, the CRM or integrations in FlowMat since is refused too, by the check of the copy.
4. **One transaction in FlowMat.** Rows that are gone here are deleted, children first; then rows are changed and added, parents first. Only rows of the chosen projects, in the tables of the copy.
5. **A FlowMat that moved on is refused.** The copy also writes down the last migration of FlowMat's database and how many there were. Any later one is a refusal that says which it was and is, even when the columns are the same: a migration can give old rows a new meaning. **So for these 14 days FlowMat cannot release a migration without closing the way back.**
6. **Records that only grow may only have grown.** The stock ledger and 22 tables beside it, such as receipts, invoice lines and period closes (`ErpTables.ONLY_GROW`), are only ever added to by the code. A row of them that changed or is gone here means something is wrong; it is named and refused, never written over FlowMat's. The rehearsal runs the service with triggers that forbid such changes, so the list is proven by the service's own work.
7. **Units are only added.** A unit that differs between the two is a refusal: changing it would change other companies' quantities.
8. **Compared with the check of the copy before it is kept**, and undone when anything differs. FlowMat's rules and foreign keys stay on; one that refuses undoes everything.
9. **A dry run** does all of this, says how many rows of each table would be added, changed and deleted, and then undoes it.
10. **Not after 14 days** from the copy. The tool refuses. The reasoning: a fault that makes the service unusable shows in the first days, and two weeks cover most first month ends. Later, FlowMat will have had releases that may change its tables, people have learnt the new place, and the undone switch costs more than a repair here. The number is the owner's to change before a switch, in the code, not on the command line on the day.

## How long the others wait

They do not. The return holds the lock of its own projects only, and other companies go on writing ERP records in FlowMat; the rehearsal stops a return halfway and writes as another company on a second connection. The returning project cannot be written in FlowMat meanwhile, nor after it until the mark is lifted.

Until FlowMat had the mark, the tool locked FlowMat's ERP tables. With 2,018,111 made-up rows a return took 30.2 s, and for 23.5 s of that no company could write. PostgreSQL has no lock on "all rows of this project", and FlowMat's own locks are per document, item or kind of work, so nothing narrower was possible from outside.

What the lock does not stop: someone writing in FlowMat's database by hand, and a release of FlowMat. The comparison at the end finds the first in the returning project's records, and the version is checked again just before anything is written.

The order matters: **mark, copy, compare, open** for a switch, and **return, commit, lift the mark** for a return. FlowMat refuses a write whose transaction began before the mark was lifted, so the mark is lifted in a transaction of its own, after the return has committed.

## What is still lost

- Alerts not yet sent here, and the record of those sent.
- Nobody can work in the project while it runs, in either place, until the mark is lifted.
- A few renamings cannot be done one after the other, such as two items that swapped their codes. The return then stops and names the table; one of them has to be renamed here first.
- After a restore of this service's back-up, what was written since the back-up. The return brings back what is here.

## What FlowMat has to do first

FlowMat ADR-124 (V200, Proposed there) does the first four; the tools refuse a FlowMat without it.

1. Refuse ERP writes for a project that has moved, from its screens, its API and its other modules. Without this, one stray entry closes the way back, and it is found only on the day.
2. Say that the project has moved, so that nobody works in the old copy.
3. Leave moved projects out of the stock alert sweep.
4. Take the refusal away again after a return.
5. Hold back database migrations for the 14 days after a switch, or accept that the first one ends the way back. This stays a rule for people.
