package music.twelveinch.plugin.api

/**
 * The catalog's cursor columns, and rows to and from them without Android
 * (so both sides test them on the JVM): [values] gives a row's values in
 * [ALBUMS]' or [TRACKS]' order, and [album]/[track] read one back through a
 * [ColumnReader]. A reader answers a column a plugin left out as null,
 * which reads as the field's default, so columns can be added within one
 * [PluginContract.API_VERSION].
 */
object Columns {
    const val KEY = "key"
    const val TITLE = "title"
    const val ARTIST_KEY = "artist_key"
    const val ARTIST_NAME = "artist_name"
    const val ALBUM_KEY = "album_key"
    const val ALBUM_TITLE = "album_title"
    const val YEAR = "year"
    const val GENRE = "genre"
    const val COVER = "cover"
    const val ADDED_AT = "added_at"
    const val TRACK_NUMBER = "track_number"
    const val DISC_NUMBER = "disc_number"
    const val DURATION_MS = "duration_ms"
    const val FORMAT = "format"
    const val BITRATE = "bitrate"
    const val SAMPLE_RATE = "sample_rate"
    const val SIZE_BYTES = "size_bytes"
    const val MUSICBRAINZ_RECORDING = "musicbrainz_recording"
    /** 1 if downloaded, else 0. */
    const val DOWNLOADED = "downloaded"

    val ALBUMS: Array<String> = arrayOf(KEY, TITLE, ARTIST_KEY, ARTIST_NAME, YEAR, GENRE, COVER, ADDED_AT)

    val TRACKS: Array<String> = arrayOf(
        KEY, TITLE, ARTIST_KEY, ARTIST_NAME, ALBUM_KEY, ALBUM_TITLE, TRACK_NUMBER, DISC_NUMBER, DURATION_MS,
        GENRE, YEAR, ADDED_AT, FORMAT, BITRATE, SAMPLE_RATE, SIZE_BYTES, COVER, MUSICBRAINZ_RECORDING, DOWNLOADED,
    )

    fun values(album: PluginAlbum): Array<Any?> = with(album) {
        arrayOf(key, title, artistKey, artistName, year, genre, cover, addedAt)
    }

    fun values(track: PluginTrack): Array<Any?> = with(track) {
        arrayOf(
            key, title, artistKey, artistName, albumKey, albumTitle, trackNumber, discNumber, durationMs,
            genre, year, addedAt, format, bitrate, sampleRate, sizeBytes, cover, musicBrainzRecording,
            if (downloaded) 1L else 0L,
        )
    }

    fun album(row: ColumnReader) = PluginAlbum(
        key = row.string(KEY).orEmpty(),
        title = row.string(TITLE).orEmpty(),
        artistKey = row.string(ARTIST_KEY).orEmpty(),
        artistName = row.string(ARTIST_NAME).orEmpty(),
        year = row.long(YEAR)?.toInt() ?: 0,
        genre = row.string(GENRE).orEmpty(),
        cover = row.string(COVER).orEmpty(),
        addedAt = row.long(ADDED_AT) ?: 0,
    )

    fun track(row: ColumnReader) = PluginTrack(
        key = row.string(KEY).orEmpty(),
        title = row.string(TITLE).orEmpty(),
        artistKey = row.string(ARTIST_KEY).orEmpty(),
        artistName = row.string(ARTIST_NAME).orEmpty(),
        albumKey = row.string(ALBUM_KEY).orEmpty(),
        albumTitle = row.string(ALBUM_TITLE).orEmpty(),
        trackNumber = row.long(TRACK_NUMBER)?.toInt() ?: 0,
        discNumber = row.long(DISC_NUMBER)?.toInt() ?: 1,
        durationMs = row.long(DURATION_MS) ?: 0,
        genre = row.string(GENRE).orEmpty(),
        year = row.long(YEAR)?.toInt() ?: 0,
        addedAt = row.long(ADDED_AT) ?: 0,
        format = row.string(FORMAT).orEmpty(),
        bitrate = row.long(BITRATE)?.toInt() ?: 0,
        sampleRate = row.long(SAMPLE_RATE)?.toInt() ?: 0,
        sizeBytes = row.long(SIZE_BYTES) ?: 0,
        cover = row.string(COVER).orEmpty(),
        musicBrainzRecording = row.string(MUSICBRAINZ_RECORDING).orEmpty(),
        downloaded = (row.long(DOWNLOADED) ?: 0) != 0L,
    )
}

/** One row's values by column name; null for a column the row doesn't have or a null value. */
interface ColumnReader {
    fun string(column: String): String?
    fun long(column: String): Long?
}
