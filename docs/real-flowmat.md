# Trying the ERP against a real FlowMat

The CI tests make FlowMat up (`src/test/java/.../standin`). This runs the built service against a real one.

```bash
(cd <FlowMat checkout>/flowmat_backend && ./gradlew bootJar)      # once
scripts/with-real-flowmat.sh <FlowMat checkout>
```

It takes about a minute and needs Docker, Java 21 and Node 22. It starts two Postgres containers and a Redis on free ports, FlowMat with its demo data, and this service, and removes them at the end. It reads no `.env` and uses no other database. It is not in CI, because it builds FlowMat.

`scripts/real-flowmat.mjs` checks:

- every field the client reads of FlowMat's answers, and FlowMat's refusals;
- a journey: buy, receive, pay, sell, ship, invoice, collect. It runs here and on FlowMat's own ERP, and amounts, tax, document numbers, stock and ledger have to be the same. Nothing of it reaches FlowMat's tables;
- a viewer, an outsider, a member taken out, and a project without ERP, refused in FlowMat's words;
- FlowMat hanging: 502 within the time limit, nothing written, and the next request works;
- that the service never asked FlowMat inside a transaction.

## First run: 2027-01-02, FlowMat `dev` at `6270715f`

All passed, and nothing in the service had to change.

Run again the same day at `62838ecc`, with the same result.

## The screens

```bash
(cd <FlowMat checkout>/flowmat_frontend && npm ci && npx vite build)   # once; FLOWMAT_SCREENS names another folder
(cd web && npm ci)
scripts/with-real-flowmat.sh <FlowMat checkout> screens
```

Serves FlowMat's own screens and this service's at one address (`web/e2e-real/site.mjs`, the same paths as `deploy/Caddyfile`) and walks through them in Chromium (`web/e2e-real/screens.spec.ts`), in about two minutes. A token lasts 20 seconds there, so it is renewed all the time. What a user sees:

| What happens | What the user sees |
|---|---|
| Signed in on FlowMat, opens `/erp/` | The projects, with no second sign-in. |
| Chooses another project | The same screen with that project's own data. |
| A day's trade: partner, item, purchase, receipt, quote, order, shipment, invoice, payment | It ends with nothing owed, and nothing of it is in FlowMat's ERP. |
| Saves a form after the token has run out | It is saved once, as typed. |
| Saves while FlowMat is down | "FlowMat이 응답하지 않아 처리하지 않았습니다." Nothing is saved and the form keeps what was typed, also when the token has run out. Afterwards the same button saves it once. |
| Opens a page while FlowMat is down | That the sign-in cannot be checked and they are not signed out. The page opens by itself, at the same address, when FlowMat answers. |
| The answer to a payment is lost on the way | "서버의 응답을 받지 못했습니다. 저장됐는지 먼저 확인한 뒤 다시 하세요." Pressing again records nothing twice. |
| Signs out on FlowMat | This service's open pages go to the sign-in form at once. |
| Signs out here | FlowMat is signed out. A FlowMat page that is already open goes on until it is loaded again or its token runs out (an hour by default), as its own second tab does. |

The run on 2027-01-02 at `62838ecc` found four things, now fixed here: the message while FlowMat is down was in English and did not say who; a page opened meanwhile showed the sign-in form and lost its address; signing out in one tab left the others signed in; and a lost answer was shown as the browser's own English text. FlowMat's own screens have the last three.

What is sent with a request id (stock, orders' receipts, shipments, invoices, payments) is safe to send again. A partner, an item or a draft has none, which is why the message says to look first.

Not tried: load, both writing to the same project, and browsers other than Chromium.
