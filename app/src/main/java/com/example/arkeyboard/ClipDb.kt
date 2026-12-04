package com.example.arkeyboard

import android.content.Context
import androidx.room.*

@Entity(tableName = "clips")
data class Clip(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    val pinned: Boolean = false,
    val time: Long = System.currentTimeMillis()
)

@Dao
interface ClipDao {
    @Insert
    fun insert(c: Clip): Long

    // لو النص موجود بالفعل بنحدّث وقته بدل ما نكرره
    @Query("UPDATE clips SET time = :t WHERE text = :text")
    fun touch(text: String, t: Long): Int

    @Query("SELECT * FROM clips WHERE text LIKE '%' || :q || '%' ORDER BY pinned DESC, time DESC LIMIT 500")
    fun search(q: String): List<Clip>

    @Query("UPDATE clips SET pinned = :p WHERE id = :id")
    fun setPinned(id: Long, p: Boolean)

    @Query("DELETE FROM clips WHERE id = :id")
    fun delete(id: Long)

    @Query("DELETE FROM clips WHERE pinned = 0")
    fun clearUnpinned()

    // الاحتفاظ بآخر N عنصر غير مثبّت فقط
    @Query("DELETE FROM clips WHERE pinned = 0 AND id NOT IN (SELECT id FROM clips WHERE pinned = 0 ORDER BY time DESC LIMIT :keep)")
    fun trim(keep: Int)
}

@Database(entities = [Clip::class], version = 1, exportSchema = false)
abstract class ClipDb : RoomDatabase() {
    abstract fun dao(): ClipDao

    companion object {
        @Volatile private var inst: ClipDb? = null
        fun get(c: Context): ClipDb = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(c.applicationContext, ClipDb::class.java, "clips.db")
                .build().also { inst = it }
        }
    }
}
