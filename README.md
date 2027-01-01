# flowmat-erp

> Extraction rehearsal. FlowMat is still the source of truth; do not change code here or use it in operation.

FlowMat의 ERP(품목·BOM·재고·구매·거래처·수주·출하·전표·수금)를 이력과 함께 떼어, MES와 흐름 엔진 없이 혼자 뜨는지 본 브랜치다. 정본은 FlowMat이고 이 브랜치는 `dev`나 `main`에 넣지 않는다. 결과는 [docs/rehearsal.md](docs/rehearsal.md)에 있다.

```bash
./gradlew test jacocoTestCoverageVerification   # needs Docker (Testcontainers)
```
