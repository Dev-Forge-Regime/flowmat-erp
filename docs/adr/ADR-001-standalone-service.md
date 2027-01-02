# ADR-001: The ERP as a service of its own

Date: 2027-01-02. Status: Accepted for building. Nothing is switched over: FlowMat keeps serving its users from its own copy. Implements decisions 2 and 3 of FlowMat ADR-110; its decisions 4 (data, cut-over) and 5 (allocations, stock moves of production) are not touched and need the owner's approval.

## Decisions

1. **One service with its own database** holds `catalog` (items, units), `bom`, `inventory` with the stock ledger, `purchasing`, `partner`, `sales` and `billing`. They share transactions, so they stay together. It has its own event outbox.
2. **The modules are FlowMat's, unchanged**, with their history and package names, so that FlowMat's changes can be merged ([extraction](../extraction.md)). The ledger's rules, write paths, lock order and amounts are the same code. `V1` is the tables as FlowMat's migrations leave them.
3. **No accounts and no projects here.** `project_id` and user ids are values. The modules still use FlowMat's interfaces; the implementations ask its public API with the caller's token:

   | Interface | Asked | Used for |
   |---|---|---|
   | `ProjectAccess` | `GET /users/me`, `/projects/{id}`, `/project-members`, `/projects/{id}/edition` | Who calls, their role, whether the project uses ERP |
   | `ProjectCalendarQuery` | `/projects/{id}` | The time zone of business dates |
   | `ProjectMemberQuery` | `/project-members` | Approvers and assignees |
   | `ProjectDirectory` | `/projects/{id}`, `/projects/{id}/edition` | The organization written in events |
   | `PermissionService` | `/users/me/permissions` | Changing units, which every project shares |

   No module reads holidays yet, so they are not asked for.
4. **An answer is kept for one request only**, a refusal too. A right that was taken away is gone with the next request.
5. **FlowMat is not asked inside a transaction.** `ProjectPreparation` finds the projects of a request from the ids in its path, parameters and body, and asks before the service starts. The services still decide, in FlowMat's order and with its messages. Something it does not find is asked late and logged as a warning; in the tests that fails.
6. **What is not here yet answers "nothing":**

   | Port | Without an implementation |
   |---|---|
   | `PickWorkOrders`, `WorkOrderAllocations`, `LotReceiptChecks` (inventory), `OrderProduction`, `MadeUnitCostSource` (sales), `ReturnNcrSource` (purchasing) | No work orders, allocations, inspections or nonconformities |
   | `FlowRuleEngineService`, now owned by inventory | No rules on stock |
   | `NotificationCommand` | Nobody is told. FlowMat has no API that takes a notification |

## When FlowMat is down

Every request is refused with 502 within the time limits (2 s to connect, 5 s to answer, for each question), and nothing is written. What was written stays. The service itself reports healthy, because a restart would not help.

Work of its own goes on: the outbox, and the sweep that opens and closes stock alerts. Nobody signed in for it, so it uses `erp.zone` instead of the project's time zone: for a project in another zone an expiry alert can open or close up to a day off until the next movement.

## What differs from FlowMat

1. **Rights are those the caller came in with.** FlowMat checks an approver again after waiting for the order's lock. Here that would be a question over the network while the order is locked, so a right taken away while a request waits still counts for that request, and is gone with the next. The same goes for every service that checks after a lock. **This changes who may approve, so the owner confirms it before any project is switched.** Two FlowMat tests that prove the second check are not here and nothing stands in for them: `PurchaseApprovalStageSafetyIntegrationTest` (an approver made a viewer while waiting) and `PurchaseApprovalOwnerTransferStageIntegrationTest` (an owner replaced while waiting).
2. **Nobody is told** about approvals, warehouse tasks, counts, stock alerts or what is left to plan.
3. The list of a project's members in FlowMat decides who its owner is.

## Who has to wait

- **A company that also uses production** in FlowMat cannot use this service for its stock. Runs write their materials and output to the ledger in their own transaction, and work orders hold allocations. That needs FlowMat ADR-110 decision 5: allocations owned by inventory, and stock moves of production as requests with an answer. Both need the owner's approval.
- So do inspections that hold a receipt's LOT, quotes won in the CRM that become orders, and file imports: FlowMat's other modules call its own ERP.
- Everyone with data in FlowMat waits for the move of their data, which is separate work. A tool copies and compares it ([rehearsal](../data-copy.md)); switching is not part of it.

## Alternatives

- **Copies of users, projects and members here.** Rejected in ADR-110: a right taken away would linger.
- **New package names, as the MES has.** Rejected: every later change of FlowMat would have to be carried over by hand.
- **Checking access before the services instead of in them.** Rejected: the services' own checks are what FlowMat's tests and sweeps prove.

## Not decided

- Whether an approval may rest on the rights its caller came in with (above). The owner decides before a switch.
- Services signing in to each other, notifications, deleting a project's data when FlowMat deletes the project.
