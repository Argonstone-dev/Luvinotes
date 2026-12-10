package com.rustvideoplayer.model

import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Entity(tableName = "videos")
data class VideoEntity(
    @PrimaryKey val id: Long,
    val uri: String,
    val name: String,
    val duration: Long,
    val width: Int,
    val height: Int,
    val folderPath: String,
    val folderName: String,
    val dateAdded: Long,
    val dateModified: Long,
    val size: Long,
    val mimeType: String,
    val lastPosition: Long = 0,
    val isFavorite: Boolean = false
)

@Dao
interface VideoDao {
    @Query("SELECT * FROM videos ORDER BY dateAdded DESC")
    fun getAllVideos(): androidx.paging.PagingSource<Int, VideoEntity>

    @Query("SELECT * FROM videos WHERE folderPath = :folderPath ORDER BY name")
    fun getVideosByFolder(folderPath: String): androidx.paging.PagingSource<Int, VideoEntity>

    @Query("SELECT DISTINCT folderPath, folderName FROM videos ORDER BY folderName")
    fun getFolders(): List<FolderEntity>

    @Query("SELECT * FROM videos WHERE name LIKE '%' || :query || '%' ORDER BY dateAdded DESC")
    fun searchVideos(query: String): androidx.paging.PagingSource<Int, VideoEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(videos: List<VideoEntity>)

    @Query("UPDATE videos SET lastPosition = :position WHERE id = :id")
    suspend fun updateLastPosition(id: Long, position: Long)

    @Query("DELETE FROM videos WHERE id = :id")
    suspend fun deleteVideo(id: Long)
}

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey val folderPath: String,
    val folderName: String,
    val videoCount: Int,
    val totalDuration: Long
)

@Database(entities = [VideoEntity::class, FolderEntity::class], version = 1, exportSchema = false)
@TypeConverters(Converters::class)
abstract class MediaDatabase : RoomDatabase() {
    abstract fun videoDao(): VideoDao

    companion object {
        @Volatile private var INSTANCE: MediaDatabase? = null

        fun getInstance(context: Context): MediaDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    MediaDatabase::class.java,
                    "media_database"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}

class Converters {
    @androidx.room.TypeConverter
    fun fromTimestamp(value: Long?): java.util.Date? = value?.let { java.util.Date(it) }

    @androidx.room.TypeConverter
    fun toTimestamp(date: java.util.Date?): Long? = date?.time
}

class MediaScanner(private val context: Context) {
    suspend fun scanMedia(): List<VideoEntity> = withContext(Dispatchers.IO) {
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.DATA,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.DATE_MODIFIED,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.MIME_TYPE
        )
        val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }
        val cursor = context.contentResolver.query(uri, projection, null, null, "${MediaStore.Video.Media.DATE_ADDED} DESC")
        val videos = mutableListOf<VideoEntity>()
        cursor?.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(c.getColumnIndexOrThrow(MediaStore.Video.Media._ID))
                val name = c.getString(c.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME))
                val duration = c.getLong(c.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION))
                val width = c.getInt(c.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH))
                val height = c.getInt(c.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT))
                val path = c.getString(c.getColumnIndexOrThrow(MediaStore.Video.Media.DATA)) ?: ""
                val dateAdded = c.getLong(c.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)) * 1000L
                val dateModified = c.getLong(c.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)) * 1000L
                val size = c.getLong(c.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE))
                val mimeType = c.getString(c.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE))
                val folderPath = path.substringBeforeLast("/")
                val folderName = folderPath.substringAfterLast("/")
                videos.add(VideoEntity(
                    id = id,
                    uri = "${MediaStore.Video.Media.EXTERNAL_CONTENT_URI}/$id",
                    name = name,
                    duration = duration,
                    width = width,
                    height = height,
                    folderPath = folderPath,
                    folderName = folderName,
                    dateAdded = dateAdded,
                    dateModified = dateModified,
                    size = size,
                    mimeType = mimeType
                ))
            }
        }
        videos
    }
}