# Change workflow

`main` takes changes only through pull requests, one squashed commit each. Nobody can bypass this, the owner included.

1. Branch from an up-to-date `main`: `change/<name>`, where `<name>` is the OpenSpec change when there is one.
2. Propose the change there (`/opsx:propose`), then push and open a **draft** pull request.
3. Implement it (`/opsx:apply`). Before marking it ready, run the checks below. Run the Maestro areas it affects if the
   change calls for it (`test-strategy.md`, "When to run Maestro").
   If it changes how the app looks, the screenshot tests fail. Look at the differences, take new pictures
   (`./gradlew :androidApp:recordRoborazziFakeDebug`), commit and push them, and put the table that
   `scripts/screenshot-table.sh` prints in the description: before and after, for every picture that changed. For a look
   that has no picture yet, add a preview (`test-strategy.md`). Older pull requests have theirs in the branch
   `pr-screenshots`, which must stay.
4. If it changes what testers get, add a `## Release notes` section to the description: short, plain bullets about what
   they will notice. Without one, the notes are the names of the archived changes.
5. Once review is settled, archive the change (`/opsx:archive`) as the last commit. It moves to `openspec/changes/archive/` and
   updates `openspec/specs/`. The `change-archived` check fails until then, except on a draft.
6. Squash-merge when the checks pass. **Merging publishes to the testers** (`distribution.md`).

So code, specs and archive reach `main` in one commit, and `main` describes only what is built. Proposals in progress are the
open pull requests. Two rules follow:

- **Checks that need the released build don't hold up archiving.** They go in `pixel-checklist.md`, not in the change's tasks. If
  one fails, the fix is a new change.
- **Changes that build on each other are archived in order.** The later one names the earlier in its `.openspec.yaml`
  (`x-depends-on: [<change>]`), and merges `main` in before it is archived.

Changes to tooling, CI, tests or docs alone need no OpenSpec change. Specs describe the app's behavior; how it is built and
released is described in `docs/`.

## Checks

| Check | Runs | Required |
|---|---|---|
| `tests-and-build` | `./gradlew testFakeDebugUnitTest :noteparser:test :androidApp:assembleDebug` | Yes |
| `code-quality` | `./gradlew codeQuality` | Yes |
| `spec-validation` | The scripts' tests and `scripts/validate-specs.sh` | Yes |
| `change-archived` | No change is left unarchived (`scripts/ci/change-archived.sh`). Passes on a draft | Yes |
| `release-notes` | Shows in its summary what merging would publish | No |

Maestro runs only when asked, in CI or locally (`test-strategy.md`, "Maestro in CI"). It isn't required.

## GitHub settings

These live in GitHub, not in the repository:

- Ruleset `main-is-pr-only`: pull requests only, with the four required checks passed and every review thread resolved.
  No approval is needed, and the branch needn't be up to date.
- Ruleset `main-retain`: `main` can't be deleted or force-pushed.
- Squash merging only, with the pull request's title and description as the commit message. Merged branches are deleted.
