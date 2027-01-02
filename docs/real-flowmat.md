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

Not tried: FlowMat's screens on this service, load, and both writing to the same project.
