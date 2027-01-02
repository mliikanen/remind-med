#!/usr/bin/env bash
# Evaluates one of Google Gemini's two models, which can be used only in the app on a phone (docs/adding-an-engine.md).
#   ANDROID_SERIAL=<phone> scripts/eval-on-phone.sh <gemini-3.8-flash|gemini-nano> [--save] [--continue]
# Remind Med Debug must be installed, and the phone unlocked. Only gemini-nano can be saved; the other needs a signed-in user. --continue goes on from the replies that the
# phone has. APP is another application ID, such as the fake app's.
set -euo pipefail
cd "$(dirname "$0")/.."
: "${ANDROID_SERIAL:?Say which phone}"
model=${1:?Say which model}
shift
app=${APP:-com.mikonoma.remindmed.debug}
save=()
is_new=true
for option in "$@"; do
  case $option in
    --save) save=(--save) ;;
    --continue) is_new=false ;;
    *) echo "Unknown option: $option" >&2; exit 1 ;;
  esac
done

inside() { adb shell "run-as $app sh -c '$1'"; }

inside "mkdir -p files/evals; rm -f files/evals/$model.status"
if $is_new; then inside "rm -f files/evals/$model.json"; fi
jq '[.[].note]' noteparser/evals/cases.json | inside "cat > files/evals/notes.json"
# A new task, so that an earlier run ends. Ending the app instead would take its alarms.
adb shell am start -n "$app/com.mikonoma.remindmed.evals.EvalActivity" -f 0x10008000 --es model "$model" > /dev/null

last=
while true; do
  now=$(inside "cat files/evals/$model.status 2> /dev/null || true" < /dev/null)
  [[ $now == "$last" ]] || echo "$now"
  last=$now
  case $now in done | stopped*) break ;; esac
  sleep 5
done
replies=$(mktemp)
trap 'rm -f "$replies"' EXIT
inside "cat files/evals/$model.json" < /dev/null > "$replies"
./gradlew -q :noteparser:eval --engine=google-gemini --model="$model" --replies="$replies" "${save[@]}"
