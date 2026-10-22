package music.twelveinch.plugin.api

/**
 * One album in a plugin's catalog. Keys are the plugin's own and must
 * never change or be reused: the host's ids, and with them everything the
 * user keeps (favorites, plays, playlists), are made from them.
 * [cover] is an https URL or a `content://` URI under the plugin's own
 * authority; empty if none. Unknown numbers are 0; unknown text is empty.
 */
data class PluginAlbum(
    val key: String,
    val title: String,
    val artistKey: String = "",
    val artistName: String = "",
    val year: Int = 0,
    val genre: String = "",
    val cover: String = "",
    /** When it entered the user's collection, in ms since the epoch. */
    val addedAt: Long = 0,
)

/** One track in a plugin's catalog; see [PluginAlbum] for keys, covers and unknowns. */
data class PluginTrack(
    val key: String,
    val title: String,
    val artistKey: String = "",
    val artistName: String = "",
    /** One of the catalog's albums; a track without one gets an album of its own on the host. */
    val albumKey: String = "",
    val albumTitle: String = "",
    val trackNumber: Int = 0,
    val discNumber: Int = 1,
    val durationMs: Long = 0,
    /** Several genres separated by "; ". */
    val genre: String = "",
    val year: Int = 0,
    val addedAt: Long = 0,
    /** What it streams as, as a codec or container name ("MP3"). */
    val format: String = "",
    /** Bits per second. */
    val bitrate: Int = 0,
    val sampleRate: Int = 0,
    val sizeBytes: Long = 0,
    /** Its own cover, if it has one apart from its album's. */
    val cover: String = "",
    val musicBrainzRecording: String = "",
    /**
     * Downloaded to the plugin's storage: it plays offline (`resolve`
     * serves the file), and the host counts it as a copy on the device.
     * [format] and the rest then describe the download.
     */
    val downloaded: Boolean = false,
)

/** What `info` answers. */
data class PluginInfo(
    val apiVersion: Int,
    /** Shown to the user as where the music comes from. */
    val name: String,
    val capabilities: Set<String> = emptySet(),
    val signedIn: Boolean,
)

/**
 * What `status` answers. [error] is why the last sync failed, or null.
 * [downloading] are the album and track keys being downloaded or waiting
 * to be, as `download` was asked for them; [downloadDone] of
 * [downloadTotal] is how far along all of them are, in the plugin's units.
 */
data class PluginStatus(
    val generation: Long,
    val syncing: Boolean = false,
    val done: Int = 0,
    val total: Int = 0,
    val error: PluginError? = null,
    val downloading: Set<String> = emptySet(),
    val downloadDone: Long = 0,
    val downloadTotal: Long = 0,
)

/** An error [code] (`PluginContract.ERROR_*`) and a message for logs, not for the user. */
data class PluginError(val code: String, val message: String = "")

/** A failed call, carrying its [error]. */
class PluginException(val error: PluginError, cause: Throwable? = null) :
    Exception("${error.code}: ${error.message}", cause) {
    constructor(code: String, message: String = "", cause: Throwable? = null) : this(PluginError(code, message), cause)
}

/** What `resolve` answers: a stream to play now, of one of two kinds. */
sealed interface ResolvedStream {
    val uri: String
    /** Ms since the epoch after which [uri] stops working; null if it doesn't. */
    val expiresAt: Long?
    val live: Boolean

    /**
     * An http(s) URL the host's player opens itself, sending [headers]
     * with every request to it (not after a redirect to another host).
     * The player's own headers can't be set (see [Checks.REFUSED_HEADERS]).
     */
    data class Remote(
        override val uri: String,
        val headers: Map<String, String> = emptyMap(),
        override val expiresAt: Long? = null,
        override val live: Boolean = false,
    ) : ResolvedStream

    /**
     * A `content://` URI under the plugin's own authority that it serves
     * from `openFile`. A seekable descriptor of known size
     * (`StorageManager.openProxyFileDescriptor`) seeks and has a duration;
     * a pipe plays from start to end only.
     */
    data class Served(
        override val uri: String,
        override val expiresAt: Long? = null,
        override val live: Boolean = false,
    ) : ResolvedStream
}
