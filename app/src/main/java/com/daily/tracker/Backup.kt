package com.daily.tracker

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.time.LocalDateTime

private val TABLES = listOf("Month", "Day", "DayLog", "Task", "Item") // parents first
private fun sha(s: String) = MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

fun export(db: Db, settings: JSONObject): String {
    val data = JSONObject().put("settings", settings)
    db.runInTransaction {
        TABLES.forEach { table ->
            val rows = JSONArray()
            db.openHelper.writableDatabase.query("SELECT * FROM `$table`").use { c ->
                while (c.moveToNext()) {
                    val row = JSONObject()
                    for (i in 0 until c.columnCount) {
                        val value: Any = when (c.getType(i)) { 0 -> JSONObject.NULL; 1 -> c.getLong(i); else -> c.getString(i) }
                        row.put(c.getColumnName(i), value)
                    }
                    rows.put(row)
                }
            }
            data.put(table, rows)
        }
    }
    return JSONObject().put("schema_version", 3).put("app_version", "4.0").put("exported_at", LocalDateTime.now().toString())
        .put("checksum", sha(data.toString())).put("data", data).toString()
}

/** Validates first. The replace is one transaction, so a failure leaves current data untouched. */
fun restore(db: Db, text: String): JSONObject {
    val data = parse(text)
    val settings = data.getJSONObject("settings").also { it.getLong("start") }
    db.runInTransaction {
        val sql = db.openHelper.writableDatabase
        TABLES.reversed().forEach { sql.execSQL("DELETE FROM `$it`") }
        TABLES.forEach { table ->
            val rows = data.getJSONArray(table)
            for (i in 0 until rows.length()) {
                sql.insert(table, SQLiteDatabase.CONFLICT_ABORT, rows.getJSONObject(i).values())
            }
        }
    }
    return settings
}

private fun parse(text: String): JSONObject {
    val file = JSONObject(text)
    require(file.getInt("schema_version") in 2..3) { "إصدار الملف غير مدعوم" }
    val data = file.getJSONObject("data")
    require(sha(data.toString()) == file.getString("checksum")) { "الملف تالف" }
    return data
}
private fun JSONObject.rows(table: String) = getJSONArray(table).let { a -> List(a.length()) { a.getJSONObject(it) } }
private fun JSONObject.values() = ContentValues().also { v ->
    keys().forEach { k ->
        val x = get(k)
        if (x == JSONObject.NULL) v.putNull(k) else if (x is Number) v.put(k, x.toLong()) else v.put(k, x.toString())
    }
}

/** Adds what is missing. A day holding data on both sides keeps the current copy unless [replace]. */
fun merge(db: Db, text: String, start: Long, replace: Boolean): String {
    val data = parse(text)
    require(data.getJSONObject("settings").getLong("start") == start) { "تاريخ البداية مختلف، استخدم الاستبدال الكامل" }
    val extra = listOf("DayLog", "Task", "Item").associateWith { t -> data.rows(t).groupBy { it.getLong("dayId") } }
    var copied = 0; var conflicts = 0
    db.runInTransaction {
        val sql = db.openHelper.writableDatabase
        fun one(q: String): Long? = sql.query(q).use { if (it.moveToFirst()) it.getLong(0) else null }
        data.rows("Month").forEach { sql.insert("Month", SQLiteDatabase.CONFLICT_IGNORE, it.values()) }
        data.rows("Day").forEach { day ->
            val id = day.getLong("id"); val date = day.getLong("epochDay")
            require((one("SELECT id FROM Day WHERE epochDay = $date") ?: id) == id && (one("SELECT epochDay FROM Day WHERE id = $id") ?: date) == date) { "الأيام غير متطابقة، لا يمكن الدمج" }
            val flag = one("SELECT flag FROM Day WHERE id = $id")
            if (flag == null) sql.insert("Day", SQLiteDatabase.CONFLICT_ABORT, day.values())
            else {
                if (day.getInt("hasData") == 0) return@forEach
                if (flag == 2L || one("SELECT hasData FROM Day WHERE id = $id") == 1L) { conflicts++; if (!replace) return@forEach }
                sql.execSQL("UPDATE Day SET hasData = 1, tasksDone = ${day.getInt("tasksDone")}, tasksTotal = ${day.getInt("tasksTotal")}, flag = CASE flag WHEN 2 THEN ${day.optInt("flag")} ELSE flag END WHERE id = $id")
            }
            extra.forEach { (table, rows) ->
                sql.execSQL("DELETE FROM `$table` WHERE dayId = $id")
                rows[id].orEmpty().forEach { sql.insert(table, SQLiteDatabase.CONFLICT_ABORT, it.values().apply { remove("id") }) }
            }
            copied++
        }
    }
    return "تم الدمج: نُقل $copied يوم، وعدد الأيام المتعارضة $conflicts " + if (replace) "(استُبدلت)" else "(بقيت الحالية)"
}
