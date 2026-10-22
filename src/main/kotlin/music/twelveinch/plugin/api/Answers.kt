package music.twelveinch.plugin.api

import android.os.Bundle
import music.twelveinch.plugin.api.PluginContract.KEY_API_VERSION
import music.twelveinch.plugin.api.PluginContract.KEY_CAPABILITIES
import music.twelveinch.plugin.api.PluginContract.KEY_DONE
import music.twelveinch.plugin.api.PluginContract.KEY_DOWNLOADING
import music.twelveinch.plugin.api.PluginContract.KEY_DOWNLOAD_DONE
import music.twelveinch.plugin.api.PluginContract.KEY_DOWNLOAD_TOTAL
import music.twelveinch.plugin.api.PluginContract.KEY_ERROR
import music.twelveinch.plugin.api.PluginContract.KEY_ERROR_MESSAGE
import music.twelveinch.plugin.api.PluginContract.KEY_EXPIRES_AT
import music.twelveinch.plugin.api.PluginContract.KEY_GENERATION
import music.twelveinch.plugin.api.PluginContract.KEY_HEADERS
import music.twelveinch.plugin.api.PluginContract.KEY_LIVE
import music.twelveinch.plugin.api.PluginContract.KEY_NAME
import music.twelveinch.plugin.api.PluginContract.KEY_SIGNED_IN
import music.twelveinch.plugin.api.PluginContract.KEY_STREAM
import music.twelveinch.plugin.api.PluginContract.KEY_SYNCING
import music.twelveinch.plugin.api.PluginContract.KEY_SYNC_ERROR
import music.twelveinch.plugin.api.PluginContract.KEY_SYNC_ERROR_MESSAGE
import music.twelveinch.plugin.api.PluginContract.KEY_TOTAL
import music.twelveinch.plugin.api.PluginContract.KEY_URI

/**
 * `call` answers as Bundles and back. Only strings, numbers, booleans,
 * string arrays and Bundles of strings go in them: anything else would need
 * the other app's classes to unparcel.
 */
internal object Answers {
    fun info(info: PluginInfo) = Bundle().apply {
        putInt(KEY_API_VERSION, info.apiVersion)
        putString(KEY_NAME, info.name)
        putStringArray(KEY_CAPABILITIES, info.capabilities.toTypedArray())
        putBoolean(KEY_SIGNED_IN, info.signedIn)
    }

    fun info(bundle: Bundle) = PluginInfo(
        apiVersion = bundle.getInt(KEY_API_VERSION, 0),
        name = bundle.getString(KEY_NAME).orEmpty(),
        capabilities = bundle.getStringArray(KEY_CAPABILITIES)?.toSet().orEmpty(),
        signedIn = bundle.getBoolean(KEY_SIGNED_IN, false),
    )

    fun status(status: PluginStatus) = Bundle().apply {
        putLong(KEY_GENERATION, status.generation)
        putBoolean(KEY_SYNCING, status.syncing)
        putInt(KEY_DONE, status.done)
        putInt(KEY_TOTAL, status.total)
        // Its own keys: under KEY_ERROR, the status itself would read as a failed call.
        status.error?.let {
            putString(KEY_SYNC_ERROR, it.code)
            putString(KEY_SYNC_ERROR_MESSAGE, it.message)
        }
        putStringArray(KEY_DOWNLOADING, status.downloading.toTypedArray())
        putLong(KEY_DOWNLOAD_DONE, status.downloadDone)
        putLong(KEY_DOWNLOAD_TOTAL, status.downloadTotal)
    }

    fun status(bundle: Bundle) = PluginStatus(
        generation = bundle.getLong(KEY_GENERATION, 0),
        syncing = bundle.getBoolean(KEY_SYNCING, false),
        done = bundle.getInt(KEY_DONE, 0),
        total = bundle.getInt(KEY_TOTAL, 0),
        error = bundle.getString(KEY_SYNC_ERROR)?.let { PluginError(it, bundle.getString(KEY_SYNC_ERROR_MESSAGE).orEmpty()) },
        downloading = bundle.getStringArray(KEY_DOWNLOADING)?.toSet().orEmpty(),
        downloadDone = bundle.getLong(KEY_DOWNLOAD_DONE, 0),
        downloadTotal = bundle.getLong(KEY_DOWNLOAD_TOTAL, 0),
    )

    fun resolved(stream: ResolvedStream) = Bundle().apply {
        putString(KEY_URI, stream.uri)
        stream.expiresAt?.let { putLong(KEY_EXPIRES_AT, it) }
        putBoolean(KEY_LIVE, stream.live)
        when (stream) {
            is ResolvedStream.Remote -> {
                putString(KEY_STREAM, PluginContract.STREAM_REMOTE)
                putBundle(KEY_HEADERS, headers(stream.headers))
            }
            is ResolvedStream.Served -> putString(KEY_STREAM, PluginContract.STREAM_SERVED)
        }
    }

    fun resolved(bundle: Bundle): ResolvedStream {
        val uri = bundle.getString(KEY_URI) ?: throw PluginException(PluginContract.ERROR_REFUSED, "No uri in the answer")
        val expiresAt = if (bundle.containsKey(KEY_EXPIRES_AT)) bundle.getLong(KEY_EXPIRES_AT) else null
        val live = bundle.getBoolean(KEY_LIVE, false)
        return when (val kind = bundle.getString(KEY_STREAM)) {
            PluginContract.STREAM_REMOTE -> ResolvedStream.Remote(uri, headers(bundle.getBundle(KEY_HEADERS)), expiresAt, live)
            PluginContract.STREAM_SERVED -> ResolvedStream.Served(uri, expiresAt, live)
            else -> throw PluginException(PluginContract.ERROR_REFUSED, "Unknown stream kind $kind")
        }
    }

    fun error(error: PluginError) = Bundle().apply { putError(error) }

    /** The error in [bundle], or null if it has none. */
    fun error(bundle: Bundle): PluginError? =
        bundle.getString(KEY_ERROR)?.let { PluginError(it, bundle.getString(KEY_ERROR_MESSAGE).orEmpty()) }

    private fun Bundle.putError(error: PluginError) {
        putString(KEY_ERROR, error.code)
        putString(KEY_ERROR_MESSAGE, error.message)
    }

    private fun headers(headers: Map<String, String>) = Bundle().apply {
        headers.forEach { (name, value) -> putString(name, value) }
    }

    private fun headers(bundle: Bundle?): Map<String, String> {
        if (bundle == null) return emptyMap()
        return bundle.keySet().associateWith { bundle.getString(it).orEmpty() }
    }
}
