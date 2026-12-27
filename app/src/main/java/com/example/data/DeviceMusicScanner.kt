package com.example.data

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.example.R
import com.example.audio.AudioQualityDetector
import com.example.model.Track
import com.example.model.TrackSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

class DeviceMusicScanner(private val context: Context) {

    private val defaultAppIconCover = R.drawable.cadence_launcher_fg

    private val audioExtensions = setOf(
        "mp3", "m4a", "aac", "flac", "wav", "wave", "ogg", "opus",
        "wma", "webm", "3gp", "amr", "aiff", "aif", "aifc", "alac", "m4b",
        "wv", "ape", "dsf", "dff", "pcm"
    )

    suspend fun scanDeviceMusic(): List<Track> = withContext(Dispatchers.IO) {
        val tracks = mutableListOf<Track>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projectionList = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DISPLAY_NAME
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            projectionList.add(MediaStore.Audio.Media.BITRATE)
        }
        val projection = projectionList.toTypedArray()

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= 5000"
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

        try {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val mimeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
                val nameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                val bitrateCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.BITRATE)
                } else -1

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val title = cursor.getString(titleCol).orEmpty().ifBlank { "Unknown Track" }
                    val artistRaw = cursor.getString(artistCol).orEmpty()
                    val artist = if (artistRaw.isBlank() || artistRaw == "<unknown>") "Local Artist" else artistRaw
                    val album = cursor.getString(albumCol).orEmpty().ifBlank { "Mobile Library" }
                    val albumId = cursor.getLong(albumIdCol)
                    val durationMs = cursor.getLong(durationCol).coerceAtLeast(0L)
                    val mimeType = if (mimeCol >= 0) cursor.getString(mimeCol) else null
                    val displayName = if (nameCol >= 0) cursor.getString(nameCol) else title
                    val bitrateKbps = if (bitrateCol >= 0) (cursor.getInt(bitrateCol) / 1000).coerceAtLeast(0) else 0

                    val quality = AudioQualityDetector.fromMetadata(
                        mimeType = mimeType,
                        displayNameOrUri = displayName,
                        bitrateKbps = bitrateKbps
                    )

                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id
                    )
                    val albumArtUri = ContentUris.withAppendedId(
                        Uri.parse("content://media/external/audio/albumart"),
                        albumId
                    )

                    tracks.add(
                        Track(
                            id = "device_$id",
                            title = title,
                            artist = artist,
                            album = album,
                            genre = if (quality.isLossless) "Lossless • ${quality.codecLabel}" else "On Device",
                            durationMs = durationMs,
                            uriString = contentUri.toString(),
                            artworkResId = defaultAppIconCover,
                            artworkUri = albumArtUri.toString(),
                            source = TrackSource.DEVICE_LOCAL,
                            moodTag = if (quality.isLossless) "Lossless" else "Mobile",
                            accentHex = if (quality.isLossless) 0xFF2EF29B else 0xFF2EE6D6,
                            audioQuality = quality
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
            return@withContext emptyList()
        } catch (_: Throwable) {
            return@withContext emptyList()
        }

        tracks
    }

    suspend fun scanAudioUrisInFolder(treeUri: Uri): List<String> = withContext(Dispatchers.IO) {
        val discovered = mutableListOf<String>()
        val visitedDirs = mutableSetOf<String>()
        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return@withContext emptyList()

        traverseFolder(
            treeUri = treeUri,
            parentDocId = rootDocId,
            depth = 0,
            maxDepth = 6,
            visitedDirs = visitedDirs,
            outUris = discovered
        )
        discovered.distinct()
    }

    private fun traverseFolder(
        treeUri: Uri,
        parentDocId: String,
        depth: Int,
        maxDepth: Int,
        visitedDirs: MutableSet<String>,
        outUris: MutableList<String>
    ) {
        if (depth > maxDepth || !visitedDirs.add(parentDocId)) return
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )

        try {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)

                while (cursor.moveToNext()) {
                    if (idCol < 0) continue
                    val childId = cursor.getString(idCol) ?: continue
                    val name = if (nameCol >= 0) cursor.getString(nameCol).orEmpty() else ""
                    val mime = if (mimeCol >= 0) cursor.getString(mimeCol).orEmpty() else ""

                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        traverseFolder(treeUri, childId, depth + 1, maxDepth, visitedDirs, outUris)
                    } else if (isAudioFile(name, mime)) {
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                        outUris.add(docUri.toString())
                    }
                }
            }
        } catch (_: SecurityException) {
            return
        } catch (_: Throwable) {
            return
        }
    }

    private fun isAudioFile(displayName: String, mimeType: String): Boolean {
        if (mimeType.startsWith("audio/", ignoreCase = true)) return true
        val ext = displayName.substringAfterLast('.', "").lowercase(Locale.US)
        return ext.isNotEmpty() && ext in audioExtensions
    }

    suspend fun loadImportedTracks(uris: List<String>): List<Track> = withContext(Dispatchers.IO) {
        uris.distinct().mapIndexedNotNull { idx, uriStr ->
            try {
                val uri = Uri.parse(uriStr)
                val retriever = MediaMetadataRetriever()
                var title: String? = null
                var artist: String? = null
                var album: String? = null
                var genre: String? = null
                var mimeType: String? = null
                var sampleRateHz = 0
                var bitDepth = 0
                var bitrateKbps = 0
                var durationMs = 0L

                try {
                    retriever.setDataSource(context, uri)
                    title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                    genre = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)
                    mimeType = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
                    durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull() ?: 0L
                    bitrateKbps = (retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                        ?.toIntOrNull() ?: 0) / 1000
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        sampleRateHz = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)
                            ?.toIntOrNull() ?: 0
                        bitDepth = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE)
                            ?.toIntOrNull() ?: 0
                    }
                } catch (_: Throwable) {
                } finally {
                    try {
                        retriever.release()
                    } catch (_: Throwable) {
                    }
                }

                // Skip tiny notification/sound-effect clips when duration is known.
                if (durationMs in 1L..1500L) return@mapIndexedNotNull null

                val displayName = resolveDisplayName(uri)
                if (title.isNullOrBlank()) {
                    title = displayName ?: "Imported Audio ${idx + 1}"
                }

                val quality = AudioQualityDetector.fromMetadata(
                    mimeType = mimeType,
                    displayNameOrUri = displayName ?: uriStr,
                    sampleRateHz = sampleRateHz,
                    bitDepth = bitDepth,
                    bitrateKbps = bitrateKbps
                )
                val cleanTitle = title.substringBeforeLast('.').trim().ifBlank { "Imported Audio ${idx + 1}" }

                Track(
                    id = "import_${uriStr.hashCode()}",
                    title = cleanTitle,
                    artist = artist?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Mobile File",
                    album = album?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Imported Folder",
                    genre = genre?.takeIf { it.isNotBlank() }
                        ?: if (quality.isLossless) "Lossless • ${quality.codecLabel}" else "On Device",
                    durationMs = durationMs.coerceAtLeast(1000L),
                    uriString = uriStr,
                    artworkResId = defaultAppIconCover,
                    source = TrackSource.DEVICE_LOCAL,
                    moodTag = if (quality.isLossless) "Lossless" else "Imported",
                    accentHex = if (quality.isLossless) 0xFF2EF29B else 0xFFFFB347,
                    audioQuality = quality
                )
            } catch (_: Throwable) {
                null
            }
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        cursor.getString(0)
                    } else {
                        null
                    }
                }
        } catch (_: Throwable) {
            uri.lastPathSegment
        }
    }
}
