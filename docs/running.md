# Running and testing

Needs Java 21 and a PostgreSQL database used by this service only: Flyway migrates it at start, so never point it at FlowMat's. Settings are shown in [`.env.example`](../.env.example). It needs a running FlowMat to answer anything.

```bash
./gradlew bootRun                               # with the variables of .env.example set
./gradlew test jacocoTestCoverageVerification   # needs Docker; at least 45 % of lines, 30 % of branches
./gradlew test --tests SalesShipmentIntegrationTest
```

The API is under `/api`, with FlowMat's own paths and bodies, and takes FlowMat's access token.

Tests start one Postgres for each JVM; `-Ptest.forks=N` sets how many run side by side (2).

## Screens

`web/` holds FlowMat's ERP screens, taken over area by area ([extraction](extraction.md#screens)), and the sign-in with a FlowMat account.

```bash
cd web && npm ci
npm run dev                                     # http://localhost:5175/erp/; ERP_API_TARGET and FLOWMAT_API_TARGET point elsewhere
npm run lint && npm test && npm run build
../gradlew -p .. bootJar && E2E_DB_URL=jdbc:postgresql://localhost:5432/... npm run test:e2e   # a throwaway database only
```

The page, this service and FlowMat share one origin: `/erp-api/*` goes to this service's `/api/*`, and `/api/*` to FlowMat, whose sign-in cookie is set for `/api/auth`. The paths of the two APIs are the same, so `web/src/shared/api/httpClient.ts` decides in one place who is asked: accounts and projects FlowMat, everything else this service. Signing in at FlowMat, the MES or here is one sign-in.

The screens are built for `/erp/` (`ERP_WEB_BASE`). The image serves them itself. Set `CHROMIUM_PATH` to use a browser that is already installed.
