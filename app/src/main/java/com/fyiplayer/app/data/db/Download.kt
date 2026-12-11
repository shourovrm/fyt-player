package com.fyiplayer.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val pageUrl: String,
    val sourceId: String,
    val title: String,
    val formatId: String,
    val filePath: String?,
    // DownloadState.name -- one enum, not worth a TypeConverter
    val state: String,
    val bytesDownloaded: Long,
    val totalBytes: Long,
    val updatedAt: Long,
    // v6->v7, all additive/nullable (MIGRATION_6_7):
    // canonical (unsigned) thumbnail for the Downloads-screen row -- never the raw signed one.
    val thumbnailUrl: String? = null,
    val startedAt: Long? = null,
    val finishedAt: Long? = null,
    // Unused since the subtitle checkbox was replaced by the standalone "Download subtitles"
    // action (download/SubtitleDownload.kt) -- kept because dropping a column needs a table
    // rebuild, not just an additive migration; always null going forward.
    val subtitleLanguageCode: String? = null,
    // v9->v10, additive (MIGRATION_9_10): what the Downloads row shows for a finished file --
    // the video's length on the thumbnail, the picked quality, and an Audio tag.
    val durationSeconds: Int? = null,
    val qualityLabel: String? = null,
    @ColumnInfo(defaultValue = "0") val audioOnly: Boolean = false,
)

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE pageUrl = :pageUrl")
    suspend fun get(pageUrl: String): DownloadEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(download: DownloadEntity)

    @Query("DELETE FROM downloads WHERE pageUrl = :pageUrl")
    suspend fun delete(pageUrl: String)
}
