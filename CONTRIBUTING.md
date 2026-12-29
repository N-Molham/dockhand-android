# Contributing

## Change checklist

Every change that lands on `main` must keep code and docs in sync:

1. Propose the version bump in `version.properties` (`versionCode` +1; `versionName` per the policy in `README.md`) and confirm the version with the maintainer before committing it. CI fails if a docs check disagrees with the version.
2. Update `README.md` when you:
   - add/remove a feature (Features section),
   - change workflow inputs or release behavior,
   - change build/signing behavior.
3. Update `SECURITY.md` when token/header storage, network behavior, or permissions change.
4. Run the docs check locally:

   ```sh
   node scripts/check-docs.mjs
   ```

   The same script runs first in the reusable `Verify` workflow, so stale docs fail CI before tests even start.

## Rules of thumb

- `version.properties` is the only place a version number is written; docs reference it instead of hardcoding versions.
- Do not duplicate workflow inputs by hand in more than one place; `check-docs.mjs` verifies README coverage against the workflow file.
- Never commit keystores, `keystore.properties`, `local.properties`, tokens or server URLs.
