# Contributing

The [organization guide](https://github.com/Dev-Forge-Regime/.github/blob/main/CONTRIBUTING.md) applies. In this repository:

- Branch from `origin/dev` and open pull requests against `dev`. `main` changes only by promotion. Merge instead of rebasing or force pushing.
- The ERP uses its own database only, never FlowMat's. Tests use throwaway containers.
- **The stock ledger's rules, write paths, lock order and amounts change only with the owner's own approval.**
- Until a project is switched, FlowMat's ERP is the live copy. A change to a module goes into FlowMat and comes here by [extraction](docs/extraction.md).
- FlowMat is never asked inside a database transaction. The tests fail when it is.
- A migration that reached `main` is not edited; add a new one.
- Coverage stays at or above 45 % of lines and 30 % of branches. Do not switch off checks or delete assertions to pass.
- Never commit `.env` or secrets.
