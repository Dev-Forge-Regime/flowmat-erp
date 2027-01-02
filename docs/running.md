# Running and testing

Needs Java 21 and a PostgreSQL database used by this service only: Flyway migrates it at start, so never point it at FlowMat's. Settings are shown in [`.env.example`](../.env.example). It needs a running FlowMat to answer anything.

```bash
./gradlew bootRun                               # with the variables of .env.example set
./gradlew test jacocoTestCoverageVerification   # needs Docker; at least 45 % of lines, 30 % of branches
./gradlew test --tests SalesShipmentIntegrationTest
```

The API is under `/api`, with FlowMat's own paths and bodies, and takes FlowMat's access token. There are no screens yet.

Tests start one Postgres for each JVM; `-Ptest.forks=N` sets how many run side by side (2).
