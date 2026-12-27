package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.model.Track
import com.example.model.TrackSource
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "speed_dial")
data class SpeedDialEntity(
    @PrimaryKey val slotIndex: Int,
    val trackId: String,
    val pinnedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "cached_tracks")
data class CachedTrackEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val durationMs: Long,
    val uriString: String,
    val artworkUri: String?,
    val sourceName: String,
    val externalUrl: String?,
    val moodTag: String,
    val accentHex: Long,
    val cachedAt: Long = System.currentTimeMillis()
) {
    fun toTrack(): Track = Track(
        id = id,
        title = title,
        artist = artist,
        album = album,
        genre = genre,
        durationMs = durationMs,
        uriString = uriString,
        artworkUri = artworkUri,
        source = runCatching { TrackSource.valueOf(sourceName) }.getOrDefault(TrackSource.AUDIUS_FULL),
        externalUrl = externalUrl,
        moodTag = moodTag,
        accentHex = accentHex
    )

    companion object {
        fun fromTrack(track: Track): CachedTrackEntity = CachedTrackEntity(
            id = track.id,
            title = track.title,
            artist = track.artist,
            album = track.album,
            genre = track.genre,
            durationMs = track.durationMs,
            uriString = track.uriString,
            artworkUri = track.artworkUri,
            sourceName = track.source.name,
            externalUrl = track.externalUrl,
            moodTag = track.moodTag,
            accentHex = track.accentHex
        )
    }
}

@Entity(tableName = "track_usage")
data class TrackUsageEntity(
    @PrimaryKey val trackId: String,
    val playCount: Int = 0,
    val skipCount: Int = 0,
    val totalListenMs: Long = 0L,
    val lastPlayedAt: Long = 0L,
    val lastHourBucket: Int = 0,
    val lastRouteType: String = "PHONE_SPEAKER",
    val genre: String = "",
    val artist: String = ""
)

@Entity(tableName = "earphone_eq_profiles")
data class EarphoneEqProfileEntity(
    @PrimaryKey val profileKey: String,
    val earphoneType: String,
    val presetId: String,
    val bandLevelsCsv: String,
    val bassBoost: Int,
    val virtualizer: Int,
    val enabled: Boolean,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "imported_uris")
data class ImportedUriEntity(
    @PrimaryKey val uriString: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Dao
interface CadenceDao {
    @Query("SELECT * FROM speed_dial ORDER BY slotIndex ASC")
    fun observeSpeedDial(): Flow<List<SpeedDialEntity>>

    @Query("SELECT * FROM speed_dial ORDER BY slotIndex ASC")
    suspend fun getSpeedDialOnce(): List<SpeedDialEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSpeedDial(slot: SpeedDialEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSpeedDialAll(slots: List<SpeedDialEntity>)

    @Query("DELETE FROM speed_dial WHERE slotIndex = :slotIndex")
    suspend fun deleteSpeedDialSlot(slotIndex: Int)

    @Query("DELETE FROM speed_dial WHERE trackId = :trackId")
    suspend fun deleteSpeedDialByTrackId(trackId: String)

    @Query("SELECT * FROM cached_tracks")
    fun observeCachedTracks(): Flow<List<CachedTrackEntity>>

    @Query("SELECT * FROM cached_tracks WHERE id = :id LIMIT 1")
    suspend fun getCachedTrackById(id: String): CachedTrackEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCachedTrack(track: CachedTrackEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCachedTracks(tracks: List<CachedTrackEntity>)

    @Query("DELETE FROM cached_tracks WHERE sourceName = 'ITUNES_PREVIEW'")
    suspend fun deletePreviewTracks()

    @Query("SELECT * FROM track_usage ORDER BY lastPlayedAt DESC")
    fun observeTrackUsage(): Flow<List<TrackUsageEntity>>

    @Query("SELECT * FROM track_usage WHERE trackId = :trackId LIMIT 1")
    suspend fun getTrackUsage(trackId: String): TrackUsageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrackUsage(usage: TrackUsageEntity)

    @Query("SELECT * FROM earphone_eq_profiles WHERE profileKey = :profileKey LIMIT 1")
    suspend fun getEqProfile(profileKey: String): EarphoneEqProfileEntity?

    @Query("SELECT * FROM earphone_eq_profiles")
    fun observeEqProfiles(): Flow<List<EarphoneEqProfileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEqProfile(profile: EarphoneEqProfileEntity)

    @Query("SELECT * FROM imported_uris ORDER BY addedAt DESC")
    fun observeImportedUris(): Flow<List<ImportedUriEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertImportedUri(uri: ImportedUriEntity)
}

@Database(
    entities = [
        SpeedDialEntity::class,
        CachedTrackEntity::class,
        TrackUsageEntity::class,
        EarphoneEqProfileEntity::class,
        ImportedUriEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class CadenceDatabase : RoomDatabase() {
    abstract fun cadenceDao(): CadenceDao

    companion object {
        @Volatile
        private var INSTANCE: CadenceDatabase? = null

        fun getInstance(context: Context): CadenceDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CadenceDatabase::class.java,
                    "cadence_hifi.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
