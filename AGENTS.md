# twelveinch-plugin-api

The protocol between twelveinch (the host, `../12inch`) and the apps that
give it music (plugins), as an Android library: both sides of it.
README.md is the protocol itself; keep it and the code in step, in the same
commit. Licensed LGPL-3.0-or-later.

This repo is a git submodule of twelveinch (`third_party/twelveinch-plugin-api`)
and of each plugin's repo. Commit here first, then the new submodule
commit in the repos that use it.

## Rules

- **Nothing on the wire changes within an API version.** Method names,
  Bundle keys, column names and error codes are what plugins already built
  against read. Adding is fine; renaming or removing raises
  `PluginContract.API_VERSION` and is a decision for the user, not a
  refactor. `ColumnsTest.columnNamesArePinned` guards the columns.
- **Both sides check.** A host can't know a plugin used this library, so
  `PluginClient` checks every answer (`Checks`) as `MusicPluginProvider`
  does before sending it.
- **Only platform types cross the process boundary**: strings, numbers,
  booleans, string arrays, Bundles of those, and cursors. A Parcelable of
  ours would need the other app's classes to unparcel, and an Intent from
  a plugin could make the host launch its own private activities.
- Most exceptions can't cross Binder: `call` answers errors as Bundles,
  `query` throws `IllegalStateException`.
- Never put a URL or a header value in an exception message or a log: they
  carry credentials.
- No dependencies beyond the platform and the Kotlin standard library, so
  any plugin can use it.

## Commands

```sh
./gradlew testDebugUnitTest   # JVM tests (needs local.properties with sdk.dir)
./gradlew assembleRelease
```

Versions in `gradle/libs.versions.toml` follow twelveinch's: an app that
includes this build loads one AGP.

## Commits

- End AI-assisted commit messages with a single trailer
  `Assisted-by: <agent-name>:<model-id>`; no `Co-Authored-By:` or
  `Claude-Session:` lines.
- Create and change files with the agent's file-editing tools, not
  through the shell.
