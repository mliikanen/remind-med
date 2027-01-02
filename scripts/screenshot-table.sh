#!/usr/bin/env bash
# The screenshots that this branch adds or changes, as a table for the pull request's description (docs/change-workflow.md).
# Push first: the table links to the pictures by commit, so they stay when the branch is gone.
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"
DIR=androidApp/src/testFake/screenshots
before="$(git merge-base origin/main HEAD)"
after="$(git rev-parse HEAD)"
site="$(git remote get-url origin | sed -E 's#^(git@|ssh://git@|https://)([^/:]+)[:/]#https://\2/#; s#\.git$##')"

# picture <commit> <file>: empty if the commit doesn't have it.
picture() {
  git cat-file -e "$1:$2" 2>/dev/null || return 0
  echo "<img width=\"260\" src=\"$site/raw/$1/$2\">"
}

changed="$(git diff --name-only --no-renames "$before" "$after" -- "$DIR")"
[ -n "$changed" ] || { echo "No screenshots changed." >&2; exit 0; }
echo "| | Before | After |"
echo "|---|---|---|"
while read -r file; do
  # com.mikonoma.remindmed.previews.TodayPreviewsKt.TodayNothingDue.light.png
  name="$(basename "$file" .png | sed -E 's/^.*PreviewsKt\.//; s/_.*//; s/\./, /')"
  echo "| $name | $(picture "$before" "$file") | $(picture "$after" "$file") |"
done <<< "$changed"
