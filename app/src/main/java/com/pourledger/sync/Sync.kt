package com.pourledger.sync

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.sqlite.db.SupportSQLiteDatabase
import com.pourledger.data.AppDb
import com.pourledger.ui.photoFile
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Syncs through one backup file that the user picks (Google Drive, or any other file provider).
 * The file is a zip of data.json and the photos. Syncing reads it, merges it into the local
 * database (the newer edit of each record wins), then writes the merged result back.
 */
object Sync {
    // Parents come before children, so foreign keys hold while rows are added.
    private val tables = listOf(
        "bean", "bag", "photo", "grinder", "dripper", "paper", "pour_structure", "pour", "brew", "brew_pour",
    )
    private val photoName = Regex("[0-9a-fA-F-]+\\.jpg")
    private val lock = Mutex()

    private fun prefs(context: Context) = context.getSharedPreferences("sync", Context.MODE_PRIVATE)
    fun location(context: Context): Uri? = prefs(context).getString("uri", null)?.let(Uri::parse)
    fun lastSync(context: Context): Long = prefs(context).getLong("last", 0L)

    fun setLocation(context: Context, uri: Uri) {
        // Keeps access to the file after the app restarts. Not every provider allows it.
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }
        prefs(context).edit().putString("uri", uri.toString()).remove("last").apply()
    }

    fun forget(context: Context) = prefs(context).edit().clear().apply()

    suspend fun run(context: Context): Result<Unit> = withContext(NonCancellable + Dispatchers.IO) {
        lock.withLock {
            runCatching {
                val uri = location(context) ?: error("Choose a backup file first.")
                val db = AppDb.get(context)
                val incoming = File(context.cacheDir, "incoming.zip")
                val outgoing = File(context.cacheDir, "outgoing.zip")
                try {
                    val input = context.contentResolver.openInputStream(uri) ?: error("Cannot open the backup file.")
                    input.use { source -> incoming.outputStream().use { source.copyTo(it) } }
                    // An empty file is a new backup. Anything else must be readable, or nothing is overwritten.
                    if (incoming.length() > 0) merge(context, db, incoming)
                    export(context, db, outgoing)
                    val output = context.contentResolver.openOutputStream(uri, "wt") ?: error("Cannot write the backup file.")
                    output.use { target -> outgoing.inputStream().use { it.copyTo(target) } }
                    prefs(context).edit().putLong("last", System.currentTimeMillis()).apply()
                } finally {
                    incoming.delete()
                    outgoing.delete()
                }
            }
        }
    }

    private fun export(context: Context, db: AppDb, target: File) {
        val root = JSONObject().put("format", 1)
        val photos = mutableListOf<String>()
        db.runInTransaction {
            val sql = db.openHelper.writableDatabase
            tables.forEach { table ->
                val rows = JSONArray()
                sql.query("SELECT * FROM $table").use { c ->
                    while (c.moveToNext()) {
                        val row = JSONObject()
                        for (i in 0 until c.columnCount) {
                            val value: Any = when (c.getType(i)) {
                                Cursor.FIELD_TYPE_NULL -> JSONObject.NULL
                                Cursor.FIELD_TYPE_INTEGER -> c.getLong(i)
                                Cursor.FIELD_TYPE_FLOAT -> c.getDouble(i)
                                else -> c.getString(i)
                            }
                            row.put(c.getColumnName(i), value)
                        }
                        rows.put(row)
                        if (table == "photo" && row.getLong("deleted") == 0L) photos.add(row.getString("fileName"))
                    }
                }
                root.put(table, rows)
            }
        }
        ZipOutputStream(target.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("data.json"))
            zip.write(root.toString().toByteArray())
            zip.closeEntry()
            photos.forEach { name ->
                val file = photoFile(context, name)
                if (file.exists()) {
                    zip.putNextEntry(ZipEntry("photos/$name"))
                    file.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        }
    }

    private fun merge(context: Context, db: AppDb, source: File) {
        var data: JSONObject? = null
        ZipInputStream(source.inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.name == "data.json") {
                    data = JSONObject(zip.readBytes().decodeToString())
                } else {
                    // Only plain photo names are accepted, so an entry cannot write elsewhere.
                    val name = entry.name.removePrefix("photos/")
                    if (photoName.matches(name)) {
                        val file = photoFile(context, name)
                        if (!file.exists()) {
                            val part = File(context.cacheDir, "$name.part")
                            part.outputStream().use { zip.copyTo(it) }
                            part.renameTo(file)
                        }
                    }
                }
            }
        }
        val root = data ?: error("That file is not a PourLedger backup.")
        check(root.optInt("format") == 1) { "This backup was made by a different version of the app." }

        db.runInTransaction {
            val sql = db.openHelper.writableDatabase
            tables.forEach { table -> mergeTable(sql, table, root.getJSONArray(table)) }
            // If two devices saved the same recipe, drop the pours that belong to the older save.
            sql.execSQL(
                "UPDATE brew_pour SET deleted = 1 WHERE deleted = 0 AND " +
                    "updatedAt < (SELECT updatedAt FROM brew WHERE brew.id = brew_pour.brewId)"
            )
            sql.execSQL(
                "UPDATE pour SET deleted = 1 WHERE deleted = 0 AND " +
                    "updatedAt < (SELECT updatedAt FROM pour_structure WHERE pour_structure.id = pour.structureId)"
            )
        }
    }

    private fun mergeTable(sql: SupportSQLiteDatabase, table: String, rows: JSONArray) {
        val columns = mutableSetOf<String>()
        sql.query("PRAGMA table_info($table)").use { c -> while (c.moveToNext()) columns.add(c.getString(1)) }
        for (i in 0 until rows.length()) {
            val row = rows.getJSONObject(i)
            val id = row.getString("id")
            val localTime = sql.query("SELECT updatedAt FROM $table WHERE id = ?", arrayOf<Any>(id)).use { c ->
                if (c.moveToFirst()) c.getLong(0) else null
            }
            if (localTime != null && localTime >= row.getLong("updatedAt")) continue

            val values = ContentValues()
            row.keys().forEach { key ->
                if (key in columns) {
                    when (val v = row.get(key)) {
                        JSONObject.NULL -> values.putNull(key)
                        is Int -> values.put(key, v.toLong())
                        is Long -> values.put(key, v)
                        is Number -> values.put(key, v.toDouble())
                        else -> values.put(key, v.toString())
                    }
                }
            }
            if (localTime == null) sql.insert(table, SQLiteDatabase.CONFLICT_ABORT, values)
            else sql.update(table, SQLiteDatabase.CONFLICT_ABORT, values, "id = ?", arrayOf<Any>(id))
        }
    }
}
