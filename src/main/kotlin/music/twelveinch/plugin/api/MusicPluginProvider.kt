package music.twelveinch.plugin.api

import android.content.ContentProvider
import android.content.ContentValues
import android.content.pm.PackageManager
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle

/**
 * A plugin's side of the protocol: subclass it, implement the catalog and
 * the calls, and declare it in the manifest:
 *
 * ```xml
 * <provider
 *     android:name=".MyPlugin"
 *     android:authorities="com.example.myplugin"
 *     android:exported="true"
 *     android:readPermission="music.twelveinch.permission.READ_MUSIC_PROVIDERS">
 *     <intent-filter>
 *         <action android:name="music.twelveinch.action.MUSIC_PROVIDER" />
 *     </intent-filter>
 *     <meta-data
 *         android:name="music.twelveinch.plugin.SETTINGS_ACTIVITY"
 *         android:value="com.example.myplugin.SignInActivity" />
 * </provider>
 * ```
 *
 * The authority names the plugin to the host for good (its ids are made
 * from it), so it must never change. Calls arrive on Binder threads, several
 * at once, and may block (a [resolve] that asks a server); [onCreate] runs
 * on the main thread and must be quick. Call [notifyChanged] whenever
 * [status] or the catalog changes. Answers are checked ([Checks]) before
 * they leave, and a [PluginException] thrown from any of these becomes an
 * error answer. Served streams ([ResolvedStream.Served]) are opened through
 * `openFile`, which a plugin overrides.
 */
abstract class MusicPluginProvider : ContentProvider() {
    /** The provider's authority (the first, if the manifest lists several). */
    protected lateinit var authority: String
        private set

    abstract fun info(): PluginInfo

    abstract fun status(): PluginStatus

    /** Starts a sync, or queues one after the running one; returns at once. */
    abstract fun refresh()

    abstract fun albums(): List<PluginAlbum>

    abstract fun tracks(): List<PluginTrack>

    /** A stream to play track [trackKey] from now; throw [PluginException] with `ERROR_NOT_FOUND` for an unknown key. */
    abstract fun resolve(trackKey: String): ResolvedStream

    /**
     * Starts downloading album or track [key] to the plugin's storage, or
     * queues it, and returns at once; only with
     * [PluginContract.CAPABILITY_DOWNLOAD]. Report progress in [status]
     * and each track done as `downloaded`, and call [notifyChanged] as
     * they change.
     */
    open fun download(key: String): Unit =
        throw PluginException(PluginContract.ERROR_UNSUPPORTED, "No downloads")

    /** Deletes album or track [key]'s download, or cancels it, and returns at once. */
    open fun removeDownload(key: String): Unit =
        throw PluginException(PluginContract.ERROR_UNSUPPORTED, "No downloads")

    /** Tells the host the status or the catalog changed. */
    protected fun notifyChanged() {
        context?.contentResolver?.notifyChange(rootUri(authority), null)
    }

    override fun onCreate(): Boolean = true

    override fun attachInfo(context: android.content.Context, info: ProviderInfo) {
        // Mistakes in the manifest show at once in the plugin, not as a plugin the host can't see.
        check(info.exported) { "A music plugin's provider must be exported" }
        check(info.readPermission == PluginContract.PERMISSION_READ) {
            "A music plugin's provider must have readPermission ${PluginContract.PERMISSION_READ}"
        }
        authority = info.authority.substringBefore(';')
        super.attachInfo(context, info)
    }

    final override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        // The platform checks readPermission for queries and files, not for call.
        val context = context ?: throw SecurityException("Not attached")
        if (context.checkCallingOrSelfPermission(PluginContract.PERMISSION_READ) != PackageManager.PERMISSION_GRANTED) {
            throw SecurityException("Needs ${PluginContract.PERMISSION_READ}")
        }
        return try {
            when (method) {
                PluginContract.METHOD_INFO -> Answers.info(info())
                PluginContract.METHOD_STATUS -> Answers.status(status())
                PluginContract.METHOD_REFRESH -> Bundle().also { refresh() }
                PluginContract.METHOD_RESOLVE -> Answers.resolved(Checks.resolved(resolve(Checks.key(arg.orEmpty())), authority))
                PluginContract.METHOD_DOWNLOAD -> Bundle().also { download(Checks.key(arg.orEmpty())) }
                PluginContract.METHOD_REMOVE_DOWNLOAD -> Bundle().also { removeDownload(Checks.key(arg.orEmpty())) }
                else -> throw PluginException(PluginContract.ERROR_UNSUPPORTED, "No method $method")
            }
        } catch (e: PluginException) {
            Answers.error(e.error)
        } catch (e: Exception) {
            // Most exceptions can't cross Binder; this one goes as an answer.
            Answers.error(PluginError(PluginContract.ERROR_OTHER, e.javaClass.simpleName))
        }
    }

    final override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = try {
        when (uri.pathSegments.singleOrNull()) {
            PluginContract.PATH_ALBUMS -> MatrixCursor(Columns.ALBUMS).apply {
                for (album in albums()) {
                    Checks.key(album.key)
                    Checks.cover(album.cover, authority)
                    addRow(Columns.values(album))
                }
            }
            PluginContract.PATH_TRACKS -> MatrixCursor(Columns.TRACKS).apply {
                for (track in tracks()) {
                    Checks.key(track.key)
                    Checks.cover(track.cover, authority)
                    addRow(Columns.values(track))
                }
            }
            else -> null
        }?.also { it.setNotificationUri(context!!.contentResolver, rootUri(authority)) }
    } catch (e: PluginException) {
        // One of the few exceptions Binder carries back to the caller.
        throw IllegalStateException(e.message, e)
    }

    override fun getType(uri: Uri): String? = null

    final override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException()

    final override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException()

    final override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException()

    companion object {
        /** `content://<authority>/`, which change notifications are sent to. */
        fun rootUri(authority: String): Uri = Uri.Builder().scheme("content").authority(authority).path("/").build()
    }
}
