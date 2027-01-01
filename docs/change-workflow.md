# Change workflow

`main` takes changes only through pull requests, one squashed commit each. Nobody can bypass this, the owner included.

1. Branch from an up-to-date `main`: `change/<name>`, where `<name>` is the OpenSpec change when there is one.
2. Propose the change there (`/opsx:propose`), then push and open a **draft** pull request.
3. Implement it (`/opsx:apply`). Before marking it ready, run the checks below and the Maestro areas it touches.
4. If it changes what testers get, add a `## Release notes` section to the description: short, plain bullets about what
   they will notice. Without one, the notes are the names of the archived changes.
5. Once review is settled, archive the change (`/opsx:archive`) as the last commit.
6. Squash-merge when the checks pass. **Merging publishes to the testers** (`distribution.md`).

Changes to tooling, CI, tests or docs alone need no OpenSpec change. Specs describe the app's behavior; how it is built and
released is described in `docs/`.

## Checks

| Check | Runs | Required |
|---|---|---|
| `tests-and-build` | `./gradlew testFakeDebugUnitTest :androidApp:assembleDebug` | Yes |
| `code-quality` | `./gradlew codeQuality` | Yes |
| `spec-validation` | The scripts' tests and `scripts/validate-specs.sh` | Yes |
| `release-notes` | Shows in its summary what merging would publish | No |

Maestro isn't run in CI. Run it locally.

## GitHub settings

These live in GitHub, not in the repository:

- Ruleset `main-is-pr-only`: pull requests only, with the three required checks passed and every review thread resolved.
  No approval is needed, and the branch needn't be up to date.
- Ruleset `main-retain`: `main` can't be deleted or force-pushed.
- Squash merging only, with the pull request's title and description as the commit message. Merged branches are deleted.
