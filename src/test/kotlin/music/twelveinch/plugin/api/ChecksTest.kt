package music.twelveinch.plugin.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ChecksTest {
    private val authority = "com.example.plugin"

    private fun refused(block: () -> Unit): PluginException {
        try {
            block()
        } catch (e: PluginException) {
            assertEquals(PluginContract.ERROR_REFUSED, e.error.code)
            return e
        }
        fail("Not refused")
        throw AssertionError()
    }

    @Test
    fun remoteStreamsWithTheirOwnHeadersPass() {
        val stream = ResolvedStream.Remote(
            "https://cdn.example.com/stream/1.mp3?token=abc",
            headers = mapOf("Cookie" to "identity=secret", "Authorization" to "Bearer x", "User-Agent" to "plugin/1"),
            expiresAt = 1_000L,
        )
        assertSame(stream, Checks.resolved(stream, authority))
        Checks.resolved(ResolvedStream.Remote("http://10.0.2.2:8000/a"), authority)
    }

    @Test
    fun thePlayersOwnHeadersAreRefusedInAnyCase() {
        for (name in listOf("Range", "range", "HOST", "Icy-MetaData", "Transfer-Encoding", "Accept-Encoding")) {
            refused { Checks.resolved(ResolvedStream.Remote("https://example.com/a", mapOf(name to "x")), authority) }
        }
    }

    @Test
    fun headersCantSmuggleAnotherHeader() {
        refused { Checks.resolved(ResolvedStream.Remote("https://example.com/a", mapOf("X-A" to "1\r\nRange: bytes=0-")), authority) }
        refused { Checks.resolved(ResolvedStream.Remote("https://example.com/a", mapOf("X A" to "1")), authority) }
        refused { Checks.resolved(ResolvedStream.Remote("https://example.com/a", mapOf("" to "1")), authority) }
    }

    @Test
    fun remoteStreamsMustBeHttp() {
        for (uri in listOf("file:///sdcard/a.mp3", "content://com.example.plugin/a", "ftp://example.com/a", "https:///a", "not a uri")) {
            refused { Checks.resolved(ResolvedStream.Remote(uri), authority) }
        }
    }

    @Test
    fun servedStreamsMustBeThePluginsOwn() {
        Checks.resolved(ResolvedStream.Served("content://com.example.plugin/stream/1"), authority)
        refused { Checks.resolved(ResolvedStream.Served("content://com.android.externalstorage.documents/x"), authority) }
        refused { Checks.resolved(ResolvedStream.Served("https://example.com/a"), authority) }
        refused { Checks.resolved(ResolvedStream.Served("file:///data/data/music.twelveinch/files/x"), authority) }
    }

    @Test
    fun refusalsDontQuoteSecrets() {
        val e = refused {
            Checks.resolved(ResolvedStream.Remote("ftp://user:secret@example.com/a", mapOf("Cookie" to "secret")), authority)
        }
        assertFalse("secret" in e.message.orEmpty())
    }

    @Test
    fun downloadsAreHttpOfAKnownKindWithAPlainName() {
        Checks.download(PluginDownload("https://example.com/a.zip", PluginContract.DOWNLOAD_ZIP, fileName = "Artist - Album"))
        Checks.download(PluginDownload("https://example.com/a.flac", PluginContract.DOWNLOAD_FILE))
        refused { Checks.download(PluginDownload("https://example.com/a", "tarball")) }
        refused { Checks.download(PluginDownload("https://example.com/a", PluginContract.DOWNLOAD_FILE, fileName = "../x")) }
        refused { Checks.download(PluginDownload("https://example.com/a", PluginContract.DOWNLOAD_FILE, fileName = "..")) }
        refused { Checks.download(PluginDownload("content://com.example.plugin/a", PluginContract.DOWNLOAD_FILE)) }
    }

    @Test
    fun keysAndCovers() {
        assertEquals("a1", Checks.key("a1"))
        refused { Checks.key(" ") }
        refused { Checks.key("x".repeat(1025)) }
        assertTrue(Checks.cover("", authority).isEmpty())
        Checks.cover("https://f4.example.com/img/a1_10.jpg", authority)
        Checks.cover("content://com.example.plugin/cover/1", authority)
        refused { Checks.cover("content://other/cover/1", authority) }
        refused { Checks.cover("file:///a.jpg", authority) }
    }
}
