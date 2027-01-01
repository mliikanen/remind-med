# Debugging the running app

Debug builds, `production` and `fake`, contain Kide's debug server. Through it Claude Code, or any other MCP client, can list the
screens' processors, read their state, and see which intents led to it.

```
adb -s emulator-5580 forward tcp:8765 tcp:8765
```

Then start Claude Code in this directory. `.mcp.json` registers the server as `kide`, and it answers while the app is running.

The server only accepts connections from the phone itself and over `adb`. Any app on the phone counts as the phone itself, and could read
the names of meds and their notes, so don't keep real ones in a debug build. API keys are never in a screen's state.

Release builds contain none of this:

- `kide-devtools` is a `debugImplementation` dependency, `src/debug` starts it, and `src/release` has an empty function instead.
- `check<Variant>Contents` fails if its classes are in a release. Packaging a release depends on it, and so
  does merging a pull request.
