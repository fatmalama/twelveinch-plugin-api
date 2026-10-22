package music.twelveinch.plugin.api

import android.content.ContentProviderClient
import android.content.ContentResolver
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.os.DeadObjectException
import android.os.RemoteException

/**
 * The host's side of the protocol: one plugin's provider at [authority],
 * as typed calls. Every call blocks (a plugin's process may have to start,
 * and `resolve` may ask a server), so make them off the main thread.
 * Answers are checked ([Checks]) whether or not the plugin used this
 * library. Failures are [PluginException]s: the plugin's own error codes,
 * `ERROR_REFUSED` for an answer that breaks the contract and `ERROR_GONE`
 * for a plugin that isn't there or died during the call.
 *
 * Each call takes an *unstable* client and closes it: with a stable one,
 * a plugin process that crashes takes the host's process with it.
 */
class PluginClient(private val resolver: ContentResolver, val authority: String) {
    fun info(): PluginInfo = Answers.info(call(PluginContract.METHOD_INFO))

    fun status(): PluginStatus = Answers.status(call(PluginContract.METHOD_STATUS))

    fun refresh() {
        call(PluginContract.METHOD_REFRESH)
    }

    fun albums(): List<PluginAlbum> = query(PluginContract.PATH_ALBUMS) { row ->
        Columns.album(row).also {
            Checks.key(it.key)
            Checks.cover(it.cover, authority)
        }
    }

    fun tracks(): List<PluginTrack> = query(PluginContract.PATH_TRACKS) { row ->
        Columns.track(row).also {
            Checks.key(it.key)
            Checks.cover(it.cover, authority)
        }
    }

    fun resolve(trackKey: String): ResolvedStream =
        Checks.resolved(Answers.resolved(call(PluginContract.METHOD_RESOLVE, Checks.key(trackKey))), authority)

    /** Asks the plugin to download album or track [key]; it answers at once, and its status follows the download. */
    fun download(key: String) {
        call(PluginContract.METHOD_DOWNLOAD, Checks.key(key))
    }

    /** Asks the plugin to delete album or track [key]'s download, or cancel it. */
    fun removeDownload(key: String) {
        call(PluginContract.METHOD_REMOVE_DOWNLOAD, Checks.key(key))
    }

    private fun call(method: String, arg: String? = null): Bundle {
        val answer = withClient { it.call(method, arg, null) }
            ?: throw PluginException(PluginContract.ERROR_REFUSED, "No answer to $method")
        Answers.error(answer)?.let { throw PluginException(it) }
        return answer
    }

    private fun <T> query(path: String, read: (ColumnReader) -> T): List<T> = withClient { client ->
        val uri = Uri.Builder().scheme("content").authority(authority).appendPath(path).build()
        val cursor = client.query(uri, null, null, null, null)
            ?: throw PluginException(PluginContract.ERROR_REFUSED, "No cursor for $path")
        cursor.use {
            val reader = CursorReader(it)
            buildList(it.count) { while (it.moveToNext()) add(read(reader)) }
        }
    }

    private fun <T> withClient(block: (ContentProviderClient) -> T): T {
        val client = resolver.acquireUnstableContentProviderClient(authority)
            ?: throw PluginException(PluginContract.ERROR_GONE, "No provider $authority")
        return try {
            block(client)
        } catch (e: PluginException) {
            throw e
        } catch (e: DeadObjectException) {
            throw PluginException(PluginContract.ERROR_GONE, "The plugin died", e)
        } catch (e: RemoteException) {
            throw PluginException(PluginContract.ERROR_GONE, "The plugin didn't answer", e)
        } catch (e: SecurityException) {
            throw PluginException(PluginContract.ERROR_REFUSED, "No permission: ${e.message}", e)
        } catch (e: RuntimeException) {
            // What a plugin's own exception becomes on the way out of its process.
            throw PluginException(PluginContract.ERROR_OTHER, "${e.javaClass.simpleName}: ${e.message}", e)
        } finally {
            client.close()
        }
    }

    private class CursorReader(private val cursor: Cursor) : ColumnReader {
        private val indices = HashMap<String, Int>()

        private fun index(column: String): Int? =
            indices.getOrPut(column) { cursor.getColumnIndex(column) }.takeIf { it >= 0 && !cursor.isNull(it) }

        override fun string(column: String): String? = index(column)?.let(cursor::getString)

        override fun long(column: String): Long? = index(column)?.let(cursor::getLong)
    }
}
