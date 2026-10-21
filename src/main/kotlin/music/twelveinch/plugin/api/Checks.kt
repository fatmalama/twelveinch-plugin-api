package music.twelveinch.plugin.api

import java.net.URI

/**
 * What a plugin's answers must be. The plugin side runs these on its own
 * answers before they leave ([MusicPluginProvider]), so a mistake shows in
 * the plugin; the host runs them again ([PluginClient]), since it can't
 * know a plugin used this library. Each throws [PluginException] with
 * [PluginContract.ERROR_REFUSED].
 */
object Checks {
    /**
     * Headers a plugin can't set: the player's own (byte ranges, the
     * stream-title request, the connection and its encoding).
     * Lower case; names are compared ignoring case.
     */
    val REFUSED_HEADERS: Set<String> = setOf(
        "range", "host", "icy-metadata", "accept-encoding", "content-length",
        "connection", "keep-alive", "proxy-connection", "transfer-encoding", "te", "trailer", "upgrade",
    )

    /** [stream], if a plugin at [authority] may answer it. */
    fun resolved(stream: ResolvedStream, authority: String): ResolvedStream {
        when (stream) {
            is ResolvedStream.Remote -> {
                httpUrl(stream.uri)
                headers(stream.headers)
            }
            is ResolvedStream.Served -> served(stream.uri, authority)
        }
        return stream
    }

    /** [download], if it's an http(s) URL of a known kind with headers it may send. */
    fun download(download: PluginDownload): PluginDownload {
        httpUrl(download.url)
        headers(download.headers)
        if (download.kind != PluginContract.DOWNLOAD_ZIP && download.kind != PluginContract.DOWNLOAD_FILE) {
            refuse("Unknown download kind ${download.kind}")
        }
        if ('/' in download.fileName || '\\' in download.fileName || download.fileName == "." || download.fileName == "..") {
            refuse("A file name can't be a path")
        }
        return download
    }

    /** [key], if it can be a catalog key: not blank, and short enough to be one. */
    fun key(key: String): String {
        if (key.isBlank()) refuse("Blank key")
        if (key.length > MAX_KEY_LENGTH) refuse("Key longer than $MAX_KEY_LENGTH characters")
        return key
    }

    /** [cover], if it's empty, an https URL or a `content://` URI of the plugin's own. */
    fun cover(cover: String, authority: String): String {
        if (cover.isEmpty()) return cover
        val uri = parse(cover)
        when (uri.scheme?.lowercase()) {
            "https", "http" -> if (uri.host.isNullOrEmpty()) refuse("No host in a cover URL")
            "content" -> if (uri.authority != authority) refuse("A cover under another authority")
            else -> refuse("A cover must be http(s) or content://")
        }
        return cover
    }

    private const val MAX_KEY_LENGTH = 1024

    private fun httpUrl(text: String) {
        val uri = parse(text)
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") refuse("Not an http(s) URL")
        if (uri.host.isNullOrEmpty()) refuse("No host in the URL")
    }

    private fun served(text: String, authority: String) {
        val uri = parse(text)
        if (uri.scheme?.lowercase() != "content") refuse("A served stream must be content://")
        if (uri.authority != authority) refuse("A served stream under another authority")
    }

    private fun headers(headers: Map<String, String>) {
        for ((name, value) in headers) {
            if (name.isEmpty() || name.any { !isTokenChar(it) }) refuse("Not a header name")
            if (name.lowercase() in REFUSED_HEADERS) refuse("The player sets $name itself")
            // A line break would start another header.
            if (value.any { it == '\r' || it == '\n' || it == '\u0000' }) refuse("A header value with a line break")
        }
    }

    /** RFC 9110's token characters, which header names are made of. */
    private fun isTokenChar(c: Char): Boolean =
        c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' || c in "!#$%&'*+-.^_`|~"

    private fun parse(text: String): URI = try {
        URI(text)
    } catch (e: Exception) {
        refuse("Not a URI")
    }

    // Messages never quote the URL or a header's value: either can hold a credential.
    private fun refuse(message: String): Nothing = throw PluginException(PluginContract.ERROR_REFUSED, message)
}
