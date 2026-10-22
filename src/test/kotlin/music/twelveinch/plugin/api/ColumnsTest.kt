package music.twelveinch.plugin.api

import org.junit.Assert.assertEquals
import org.junit.Test

class ColumnsTest {
    /** A row as a cursor would give it: values by column, numbers as longs, absent columns null. */
    private class MapReader(private val values: Map<String, Any?>) : ColumnReader {
        override fun string(column: String): String? = values[column]?.toString()
        override fun long(column: String): Long? = (values[column] as Number?)?.toLong()
    }

    private fun row(columns: Array<String>, values: Array<Any?>) = MapReader(columns.zip(values).toMap())

    @Test
    fun albumsGoThroughTheColumnsUnchanged() {
        val album = PluginAlbum("a1", "Album", "b1", "Band", 2024, "Ambient", "https://example.com/a.jpg", 1_700_000_000_000)
        assertEquals(Columns.ALBUMS.size, Columns.values(album).size)
        assertEquals(album, Columns.album(row(Columns.ALBUMS, Columns.values(album))))
    }

    @Test
    fun tracksGoThroughTheColumnsUnchanged() {
        val track = PluginTrack(
            key = "t1", title = "Song", artistKey = "b1", artistName = "Band", albumKey = "a1", albumTitle = "Album",
            trackNumber = 3, discNumber = 2, durationMs = 241_000, genre = "Ambient; Drone", year = 2024,
            addedAt = 1_700_000_000_000, format = "MP3", bitrate = 128_000, sampleRate = 44_100, sizeBytes = 3_900_000,
            cover = "", musicBrainzRecording = "0a1b", downloaded = true,
        )
        assertEquals(Columns.TRACKS.size, Columns.values(track).size)
        assertEquals(track, Columns.track(row(Columns.TRACKS, Columns.values(track))))
    }

    @Test
    fun columnsAPluginLeftOutReadAsDefaults() {
        val track = Columns.track(MapReader(mapOf(Columns.KEY to "t1", Columns.TITLE to "Song")))
        assertEquals(PluginTrack("t1", "Song"), track)
        assertEquals(1, track.discNumber)
    }

    @Test
    fun columnNamesArePinned() {
        // Renaming one breaks every plugin built against the old name.
        assertEquals(
            listOf("key", "title", "artist_key", "artist_name", "year", "genre", "cover", "added_at"),
            Columns.ALBUMS.toList(),
        )
        assertEquals(
            listOf(
                "key", "title", "artist_key", "artist_name", "album_key", "album_title", "track_number", "disc_number",
                "duration_ms", "genre", "year", "added_at", "format", "bitrate", "sample_rate", "size_bytes", "cover",
                "musicbrainz_recording", "downloaded",
            ),
            Columns.TRACKS.toList(),
        )
    }
}
