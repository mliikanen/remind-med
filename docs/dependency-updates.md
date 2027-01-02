# Dependency updates

Dependabot proposes updates on the first day of each month (`.github/dependabot.yml`), in at most one pull request for each group. Nothing is
merged without the owner.

CI runs the tests, the code checks and the shrunk builds on them. It can't notice that R8 broke something
when the app runs, as Maestro runs only when asked. So each group needs something of its own before it is merged. CI can run Maestro's part
of it too (`test-strategy.md`, "Maestro in CI"):

| Group | Before merging |
|---|---|
| `actions` | CI is enough, except for `google-github-actions/auth`, which only a release uses: see that the next one works |
| `tests-and-checks` | CI is enough |
| `build`: Gradle, AGP and Kotlin | `maestro/run.sh --all` and `maestro/run.sh real` |
| `libraries` | What the table below says for each library in it |

| Library | Run |
|---|---|
| ML Kit text recognition | `maestro/run.sh scan real` |
| ML Kit GenAI (`genai-prompt`) | Check 4 of part 10 in [pixel-checklist.md](pixel-checklist.md) |
| Firebase, `google-services` | `maestro/run.sh real`, and part 10 on the Pixel |
| Google sign-in (`credentials`, `googleid`) | `maestro/run.sh real`, and check 2 of part 10 on the Pixel |
| WorkManager | `maestro/run.sh sync`, and check 2 of part 10 on the Pixel |
| SQLDelight | `maestro/run.sh launch sync recovery` |
| `kotlinx-serialization` | `maestro/run.sh notes sync` |
| Kide, Compose, `activity`, `core`, coroutines | `maestro/run.sh --all` |
| The App Distribution plugin | Nothing can be run before. See that the next release works |

If one library of a group has to wait, push a commit that takes its version back. Dependabot proposes it again the next month.

## Changing a pull request of Dependabot's

Push to its branch when an update needs a change, such as new screenshots. Dependabot then leaves the branch alone.

An update publishes nothing to the testers by itself, as its description has no `## Release notes`. It goes out with the next release
that has notes. To release it at once, add the section just before merging.

## By hand

- **`composablePreviewScanner`** has to be the one Roborazzi is built with. When Roborazzi gets a new version, look at
  `gradle/libs.versions.toml` in its repository at that version, and push the change to the same pull request.
- **`ktlint`**, the tool itself: Dependabot sees only its Gradle plugin.
- **`guava`** is only a minimum version, and the apps have the one that Firebase brings. It needs no updates.
- The Firebase and OpenSpec command-line tools in the workflows.

Android Lint's version needs nothing: `lint/build.gradle.kts` counts it from AGP's.

## Security updates

They don't wait for the monthly run, and come one library at a time. They are switched on in GitHub, under *Settings → Advanced Security*:
the dependency graph, *Dependabot alerts* and *Dependabot security updates*. GitHub can't read Gradle's libraries by itself, so they also
need *Automatic dependency submission*. Without it, only the actions are covered.
