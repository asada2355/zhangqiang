package com.example.yingshizhuizong.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.yingshizhuizong.data.entity.Note
import com.example.yingshizhuizong.data.entity.WatchType
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(note: Note): Long

    @Update
    suspend fun update(note: Note)

    @Delete
    suspend fun delete(note: Note)

    @Query("SELECT * FROM notes WHERE watchItemId = :watchItemId ORDER BY createdAt DESC")
    fun observeForItem(watchItemId: Long): Flow<List<Note>>

    @Query("SELECT COUNT(*) FROM notes WHERE watchItemId = :watchItemId")
    fun observeCount(watchItemId: Long): Flow<Int>

    /** 备份导出用：一次性拿到全部笔记 */
    @Query("SELECT * FROM notes")
    suspend fun getAll(): List<Note>

    /** 备份恢复判重：同一部影片下内容相同的笔记是否已存在 */
    @Query("SELECT COUNT(*) FROM notes WHERE watchItemId = :watchItemId AND content = :content AND episode = :episode")
    suspend fun countSameNote(watchItemId: Long, content: String, episode: String): Int

    /**
     * 笔记搜索：按内容、集数或影片标题模糊匹配，联表带出片名。
     * 关键词为空时返回全部笔记。
     */
    @Query(
        """
        SELECT n.id AS noteId, n.watchItemId AS watchItemId, n.content AS content,
               n.episode AS episode, n.createdAt AS createdAt,
               w.title AS itemTitle, w.type AS itemType, w.posterUrl AS posterUrl
        FROM notes n INNER JOIN watch_items w ON w.id = n.watchItemId
        WHERE :query = ''
           OR n.content LIKE '%' || :query || '%'
           OR n.episode LIKE '%' || :query || '%'
           OR w.title LIKE '%' || :query || '%'
        ORDER BY n.createdAt DESC
        LIMIT 200
        """
    )
    fun searchWithTitles(query: String): Flow<List<NoteWithTitle>>
}

/** 笔记列表项：带所属影片信息，避免页面里再查一次 */
data class NoteWithTitle(
    val noteId: Long,
    val watchItemId: Long,
    val content: String,
    val episode: String,
    val createdAt: Long,
    val itemTitle: String,
    val itemType: WatchType,
    val posterUrl: String,
)
