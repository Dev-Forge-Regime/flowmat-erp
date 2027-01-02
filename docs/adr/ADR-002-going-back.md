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
2. **Refused unless FlowMat is exactly as the switch left it.** Any difference in a table of the project's ERP records is named. Two tables are left out: `stock_alert`, which FlowMat's own sweep opens and closes, and `unit_master`, which all companies share. A project that began to use production, inspections, the CRM or integrations in FlowMat since is refused too, by the check of the copy.
3. **One transaction in FlowMat.** Rows that are gone here are deleted, children first; then rows are changed and added, parents first. Only rows of the chosen projects, in the tables of the copy.
4. **Units are only added.** A unit that differs between the two is a refusal: changing it would change other companies' quantities.
5. **Compared with the check of the copy before it is kept**, and undone when anything differs. FlowMat's rules and foreign keys stay on; one that refuses undoes everything.
6. **A dry run** does all of this, says how many rows of each table would be added, changed and deleted, and then undoes it.
7. **Not after 14 days** from the copy. The tool refuses. The reasoning: a fault that makes the service unusable shows in the first days, and two weeks cover most first month ends. Later, FlowMat will have had releases that may change its tables, people have learnt the new place, and the undone switch costs more than a repair here. The number is the owner's to change before a switch, in the code, not on the command line on the day.

## What is still lost

- Alerts not yet sent here, and the record of those sent.
- Nobody can work in the project while it runs, in either place. Other companies in FlowMat can read but not write ERP records while it compares and writes.
- A few renamings cannot be done one after the other, such as two items that swapped their codes. The return then stops and names the table; one of them has to be renamed here first.
- After a restore of this service's back-up, what was written since the back-up. The return brings back what is here.

## What FlowMat has to do first

This is separate work there, and **without it a switch should not be asked for**:

1. Refuse ERP writes for a project that has moved, from its screens, its API and its other modules. Without this, one stray entry closes the way back, and it is found only on the day.
2. Say that the project has moved, so that nobody works in the old copy.
3. Leave moved projects out of the stock alert sweep. The return works without this, but people would get alerts about old stock.
4. Take the refusal away again after a return.
