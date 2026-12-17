package com.snaptext.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class SavedText(val id: Long, val text: String, val time: Long)

/** Keeps saved texts in a small file on the phone (newest first). */
object SavedStore {
    private fun file(ctx: Context) = File(ctx.filesDir, "saved_texts.json")

    fun all(ctx: Context): MutableList<SavedText> {
        val f = file(ctx)
        if (!f.exists()) return mutableListOf()
        return try {
            val arr = JSONArray(f.readText())
            MutableList(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                SavedText(o.getLong("id"), o.getString("text"), o.getLong("time"))
            }
        } catch (e: Exception) {
            mutableListOf()
        }
    }

    private fun write(ctx: Context, items: List<SavedText>) {
        val arr = JSONArray()
        items.forEach {
            arr.put(JSONObject().put("id", it.id).put("text", it.text).put("time", it.time))
        }
        val tmp = File(ctx.filesDir, "saved_texts.tmp")
        tmp.writeText(arr.toString())
        tmp.renameTo(file(ctx))
    }

    /** Returns false if this exact text is already saved. */
    fun add(ctx: Context, text: String): Boolean {
        val items = all(ctx)
        if (items.any { it.text == text }) return false
        val now = System.currentTimeMillis()
        items.add(0, SavedText(now, text, now))
        write(ctx, items)
        return true
    }

    fun update(ctx: Context, id: Long, text: String) {
        write(ctx, all(ctx).map { if (it.id == id) it.copy(text = text) else it })
    }

    /** Puts a deleted item back where it was (used by Undo). */
    fun insert(ctx: Context, item: SavedText, index: Int) {
        val items = all(ctx)
        if (items.any { it.id == item.id }) return
        items.add(index.coerceIn(0, items.size), item)
        write(ctx, items)
    }

    fun delete(ctx: Context, id: Long) {
        write(ctx, all(ctx).filterNot { it.id == id })
    }

    fun clear(ctx: Context) = write(ctx, emptyList())
}
