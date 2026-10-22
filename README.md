# twelveinch plugin API

How an Android app gives [twelveinch](../12inch) music from somewhere else (a
store, a service) without twelveinch knowing about it: the plugin app
exports a `ContentProvider` that answers a small protocol, and twelveinch
(the host) finds it, reads its catalog, shows it beside the user's other
music and plays it.

This library is both sides of the protocol: `MusicPluginProvider` for
plugins, `PluginClient` and `PluginDiscovery` for hosts. Using it is
optional; this file is the protocol, for a plugin written without it.

Licensed LGPL-3.0-or-later (`COPYING.LESSER`, with `COPYING`): a plugin
using it may be under any licence, and changes to the library itself stay
open.

## Using it

Add the repo as a git submodule and include its build:

```kotlin
// settings.gradle.kts
includeBuild("third_party/twelveinch-plugin-api")
// app/build.gradle.kts
dependencies { implementation("music.twelveinch:plugin-api") }
```

Subclass `MusicPluginProvider` and declare it as its KDoc shows.

## The protocol (API version 1)

### Finding a plugin

The provider is exported, with:
- `android:readPermission="music.twelveinch.permission.READ_MUSIC_PROVIDERS"`.
  The **host** defines this permission (normal protection level); a plugin
  must not define it, since apps signed with different keys can't define
  the same permission. Any app may request it.
- An intent filter with action `music.twelveinch.action.MUSIC_PROVIDER`.
  Hosts find plugins with `PackageManager.queryIntentContentProviders`,
  and need a `<queries>` entry for the action on Android 11+.
- Optionally `<meta-data android:name="music.twelveinch.plugin.SETTINGS_ACTIVITY"
  android:value="<activity class>"/>`: an exported activity of the plugin's
  for signing in and settings. The host opens it by component name in the
  plugin's package, never an intent the plugin hands over.

**The authority never changes.** Hosts make their ids from it and from the
plugin's keys, and key everything the user keeps (favorites, plays,
playlists) by them.

### Calls

`ContentResolver.call(authority, method, arg, null)`. The platform doesn't
check `readPermission` for `call`, so the provider must
(`checkCallingOrSelfPermission`) and throw `SecurityException`. Calls
arrive on Binder threads and may block. Every answer is a `Bundle` of
strings, numbers, booleans, string arrays and Bundles of strings only. A
failed call answers `error` (a code below) and `error_message` (for logs,
not users) instead of throwing: most exceptions can't cross Binder.

| method | arg | answer |
|---|---|---|
| `info` | | `api_version` (int, 1), `name`, `capabilities` (string array: `download`), `signed_in` (boolean) |
| `status` | | `generation` (long, changes with every catalog change), `syncing`, `done`, `total` (ints), `sync_error`/`sync_error_message` if the last sync failed (not `error`, which would make the status a failed call), and downloads: `downloading` (string array of keys), `download_done`, `download_total` (longs) |
| `refresh` | | empty; starts a sync, or queues one after the running one |
| `resolve` | track key | a stream to play now, see below |
| `download` | album or track key | empty; starts downloading it, see below. Only with the `download` capability |
| `remove_download` | album or track key | empty; deletes its download or cancels it. Only with the `download` capability |

After any change to the status or the catalog, the provider calls
`notifyChange(content://<authority>/)`.

Error codes: `signed_out` (the user should open the settings activity),
`unreachable`, `rate_limited`, `not_found`, `unsupported`, `other`. Hosts
add `refused` (an answer that breaks this protocol) and `gone` (the plugin
isn't installed, or its process died).

### Catalog

`query(content://<authority>/albums)` and `.../tracks`, with no selection
or sort. Columns a plugin leaves out read as their defaults (0, empty, disc
1); a host reads columns by name, so more can be added within a version.

- **albums:** `key`, `title`, `artist_key`, `artist_name`, `year`,
  `genre`, `cover`, `added_at`
- **tracks:** `key`, `title`, `artist_key`, `artist_name`, `album_key`,
  `album_title`, `track_number`, `disc_number`, `duration_ms`, `genre`
  (several separated by `; `), `year`, `added_at`, `format`, `bitrate`,
  `sample_rate`, `size_bytes`, `cover`, `musicbrainz_recording`,
  `downloaded` (1 or 0)

Keys are the plugin's own strings (at most 1024 characters), never changed
or reused. Times are ms since the epoch. `cover` is an http(s) URL, a
`content://` URI under the plugin's authority, or empty.

### Streams: `resolve`

Asked when a track is about to play (and for the next one, for gapless
playback), so links that expire are fine. The answer is one of:

- **`stream` = `remote`**: `uri` is an http(s) URL the host's player opens
  itself (it seeks, reconnects and plays gaplessly), sending `headers` (a
  Bundle of name to value: a cookie, `Authorization`, a `User-Agent`) with
  each request. The player's own headers are refused: `Range`, `Host`,
  `Icy-MetaData`, `Accept-Encoding`, `Content-Length` and the
  connection-level ones. Header values can't contain line breaks. A host
  doesn't send `Cookie` or `Authorization` on to another host after a
  redirect. Prefer this kind whenever the player can fetch the stream.
- **`stream` = `served`**: `uri` is a `content://` URI under the plugin's own
  authority, which the host opens with `openFileDescriptor(uri, "r")` (the
  platform checks `readPermission`). For streams the player can't fetch
  (custom auth, decryption, another protocol). A descriptor from
  `StorageManager.openProxyFileDescriptor` (API 26) is seekable and has a
  size, so the track seeks and has a duration; a pipe plays from start to
  end only.

Either may add `expires_at` (long, ms since the epoch), after which the host
asks again, and `live` (boolean): a live stream gets no seeks or range
requests. Any other scheme, `file://` included, is refused.

A host may keep an answer until it expires, but when a stream fails to
open or play (not a network failure), it forgets the answer and asks
`resolve` again once for that track, right after, and plays the new
answer; if that fails too, it gives up on the track (or plays another
copy). So a plugin can expect a second `resolve` for the same track after
a failure, and should answer it afresh (a new link, not one it cached).

### Downloads

A plugin with the `download` capability downloads into its own storage,
and the host asks it to (`download`, an album's key or a track's) or to
delete one (`remove_download`). Both answer at once; the work goes on in
the plugin, which:
- lists what it's working on in `status` (`downloading`: the keys as
  they were asked for, until they're done or cancelled) with how far
  along all of it is (`download_done` of `download_total`, in its own
  units), and calls `notifyChange` as that changes;
- marks each finished track `downloaded` (a new `generation`), with its
  `format`, `bitrate` and the rest describing the download;
- answers `resolve` for a downloaded track with a `served` stream of the
  file (`ParcelFileDescriptor.open`: seekable, with a size, and offline).

The host counts a downloaded track as a copy on the device. Where the
files go, which quality, and downloading everything are the plugin's own
settings, in its settings activity. The files live and die with the
plugin: uninstalling it, or clearing its data, deletes them.

## Building and testing

`./gradlew testDebugUnitTest` runs the JVM tests (the checks and the
columns); it needs `local.properties` with `sdk.dir`. Versions follow
twelveinch's `gradle/libs.versions.toml` (an app that includes this build
loads one AGP for both).
