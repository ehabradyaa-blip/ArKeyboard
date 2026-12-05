package com.ehab.arkeyboard

import android.content.ContentValues
import android.content.Context
import android.database.DatabaseUtils
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.io.File

class ClipItem(val id: Long, val type: Int, val text: String?, val path: String?) {
    val isImage: Boolean get() = type == ClipStore.TYPE_IMAGE
}

class ClipStore(context: Context) : SQLiteOpenHelper(context, "clips.db", null, 1) {

    companion object {
        const val TYPE_TEXT = 0
        const val TYPE_IMAGE = 1
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE clips (id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "type INTEGER NOT NULL, text TEXT, path TEXT)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}

    fun addText(t: String) {
        val db = writableDatabase
        db.delete("clips", "type = 0 AND text = ?", arrayOf(t))
        val v = ContentValues()
        v.put("type", TYPE_TEXT)
        v.put("text", t)
        db.insert("clips", null, v)
    }

    // For images the "text" column holds the mime type.
    fun addImage(mime: String, path: String) {
        val v = ContentValues()
        v.put("type", TYPE_IMAGE)
        v.put("text", mime)
        v.put("path", path)
        writableDatabase.insert("clips", null, v)
    }

    fun latest(limit: Int, offset: Int = 0): List<ClipItem> {
        val out = ArrayList<ClipItem>()
        val c = readableDatabase.rawQuery(
            "SELECT id, type, substr(text, 1, 200), path FROM clips ORDER BY id DESC LIMIT ? OFFSET ?",
            arrayOf(limit.toString(), offset.toString())
        )
        c.use {
            while (it.moveToNext()) {
                out.add(ClipItem(it.getLong(0), it.getInt(1), it.getString(2), it.getString(3)))
            }
        }
        return out
    }

    fun fullText(id: Long): String? {
        val c = readableDatabase.rawQuery("SELECT text FROM clips WHERE id = ?", arrayOf(id.toString()))
        c.use {
            return if (it.moveToFirst()) it.getString(0) else null
        }
    }

    fun delete(item: ClipItem) {
        item.path?.let { File(it).delete() }
        writableDatabase.delete("clips", "id = ?", arrayOf(item.id.toString()))
    }

    fun trim(max: Int) {
        val db = writableDatabase
        if (DatabaseUtils.queryNumEntries(db, "clips") <= max) return
        val c = db.rawQuery(
            "SELECT path FROM clips WHERE type = 1 AND id NOT IN " +
                "(SELECT id FROM clips ORDER BY id DESC LIMIT ?)",
            arrayOf(max.toString())
        )
        c.use {
            while (it.moveToNext()) {
                it.getString(0)?.let { p -> File(p).delete() }
            }
        }
        db.execSQL("DELETE FROM clips WHERE id NOT IN (SELECT id FROM clips ORDER BY id DESC LIMIT $max)")
    }
}
