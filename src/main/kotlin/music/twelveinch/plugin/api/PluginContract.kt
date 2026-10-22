package music.twelveinch.plugin.api

/**
 * The names both sides agree on: how a plugin is found, what it's asked
 * and the keys of its answers. A plugin is an exported `ContentProvider`
 * (see [MusicPluginProvider]); the host talks to it through [PluginClient].
 * README.md describes the same protocol for plugins written without this
 * library. Additions keep [API_VERSION]; anything that changes or removes
 * a name raises it.
 */
object PluginContract {
    /** The protocol's version, in [KEY_API_VERSION] of `info`. A host talks only to plugins of its own version. */
    const val API_VERSION = 1

    /** The intent filter action on a plugin's provider, which is how hosts find it. */
    const val ACTION_MUSIC_PROVIDER = "music.twelveinch.action.MUSIC_PROVIDER"

    /**
     * The provider's `readPermission`. The host app defines it (normal
     * protection level) and holds it; a plugin must not define it, since
     * two apps signed with different keys can't define the same permission.
     * Queries and opened files are checked by the platform; `call` isn't,
     * so [MusicPluginProvider] checks it there.
     */
    const val PERMISSION_READ = "music.twelveinch.permission.READ_MUSIC_PROVIDERS"

    /**
     * Provider `<meta-data>`: the class name of the plugin's own activity
     * for signing in and its settings, exported, in the plugin's package.
     * The host opens it by name; it never launches an intent a plugin
     * hands it.
     */
    const val META_SETTINGS_ACTIVITY = "music.twelveinch.plugin.SETTINGS_ACTIVITY"

    // Paths queried under content://<authority>/.
    const val PATH_ALBUMS = "albums"
    const val PATH_TRACKS = "tracks"

    // call() methods.
    /** Arg: none. Answer: [KEY_API_VERSION], [KEY_NAME], [KEY_CAPABILITIES], [KEY_SIGNED_IN]. */
    const val METHOD_INFO = "info"
    /**
     * Arg: none. Answer: [KEY_GENERATION], [KEY_SYNCING], [KEY_DONE],
     * [KEY_TOTAL], [KEY_SYNC_ERROR] if the last sync failed, and
     * [KEY_DOWNLOADING], [KEY_DOWNLOAD_DONE], [KEY_DOWNLOAD_TOTAL].
     */
    const val METHOD_STATUS = "status"
    /** Arg: none. Starts a sync (or queues one after the running one) and answers at once. */
    const val METHOD_REFRESH = "refresh"
    /** Arg: a track's key. Answer: a stream to play now (see [ResolvedStream]). */
    const val METHOD_RESOLVE = "resolve"
    /**
     * Arg: an album's or a track's key. Starts downloading it to the
     * plugin's own storage, or queues it, and answers at once (empty);
     * progress is in `status`, and each track done is `downloaded` in the
     * catalog (a new generation). Only with [CAPABILITY_DOWNLOAD].
     */
    const val METHOD_DOWNLOAD = "download"
    /** Arg: an album's or a track's key. Deletes its download (or cancels it) and answers at once (empty). Only with [CAPABILITY_DOWNLOAD]. */
    const val METHOD_REMOVE_DOWNLOAD = "remove_download"

    // Capabilities, in KEY_CAPABILITIES.
    /** It downloads to its own storage ([METHOD_DOWNLOAD], [METHOD_REMOVE_DOWNLOAD]), and serves what it downloaded. */
    const val CAPABILITY_DOWNLOAD = "download"

    // Answer keys.
    const val KEY_API_VERSION = "api_version"
    const val KEY_NAME = "name"
    /** A string array of capabilities. */
    const val KEY_CAPABILITIES = "capabilities"
    const val KEY_SIGNED_IN = "signed_in"
    /** A long that changes whenever the catalog does; the host reads the catalog again when it does. */
    const val KEY_GENERATION = "generation"
    const val KEY_SYNCING = "syncing"
    const val KEY_DONE = "done"
    const val KEY_TOTAL = "total"
    /** A string array: the album and track keys being downloaded or waiting to be, as `download` was asked for them. */
    const val KEY_DOWNLOADING = "downloading"
    /** Of everything [KEY_DOWNLOADING] lists, how far along, in the plugin's own units (bytes, tracks). */
    const val KEY_DOWNLOAD_DONE = "download_done"
    const val KEY_DOWNLOAD_TOTAL = "download_total"
    /** An error code (the ERROR_ constants); with [KEY_ERROR_MESSAGE], in any answer that failed. */
    const val KEY_ERROR = "error"
    const val KEY_ERROR_MESSAGE = "error_message"
    /**
     * In `status`: why the plugin's last sync failed, an error code, with
     * [KEY_SYNC_ERROR_MESSAGE]. Not [KEY_ERROR], which would make the status
     * itself a failed call.
     */
    const val KEY_SYNC_ERROR = "sync_error"
    const val KEY_SYNC_ERROR_MESSAGE = "sync_error_message"
    /** [STREAM_REMOTE] or [STREAM_SERVED]. */
    const val KEY_STREAM = "stream"
    const val KEY_URI = "uri"
    /** A Bundle of header name to value. */
    const val KEY_HEADERS = "headers"
    /** Ms since the epoch after which [KEY_URI] stops working; absent if it doesn't expire. */
    const val KEY_EXPIRES_AT = "expires_at"
    /** True for a live stream: no seeks and no range requests. */
    const val KEY_LIVE = "live"

    const val STREAM_REMOTE = "remote"
    const val STREAM_SERVED = "served"

    // Error codes.
    /** Not signed in, or the sign-in stopped working: the user should open the settings activity. */
    const val ERROR_SIGNED_OUT = "signed_out"
    /** The plugin's service can't be reached (offline, down). */
    const val ERROR_UNREACHABLE = "unreachable"
    const val ERROR_RATE_LIMITED = "rate_limited"
    /** No such key. */
    const val ERROR_NOT_FOUND = "not_found"
    /** A method or capability the plugin doesn't have. */
    const val ERROR_UNSUPPORTED = "unsupported"
    const val ERROR_OTHER = "other"
    /** Host side only: the plugin's answer broke the contract (see [Checks]). */
    const val ERROR_REFUSED = "refused"
    /** Host side only: the plugin isn't installed, or its process died during the call. */
    const val ERROR_GONE = "gone"
}
