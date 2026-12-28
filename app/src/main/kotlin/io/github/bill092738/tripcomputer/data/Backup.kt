package io.github.bill092738.tripcomputer.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * All trips and fill-ups in one file, and back (docs/SPEC.md 5). A restored file only takes the place
 * of the database when the process starts next, before anything has opened it.
 */
object Backup {
    private const val NAME = "trips.db"
    private val HEADER = "SQLite format 3\u0000".toByteArray()

    data class Contents(val trips: Int, val fills: Int)

    fun open(context: Context): Db {
        finishRestore(context)
        return Room.databaseBuilder(context, Db::class.java, NAME).build()
    }

    /** Works while a trip is being recorded: writers wait for the copy. */
    suspend fun write(context: Context, db: Db, to: File) = withContext(Dispatchers.IO) {
        val from = context.getDatabasePath(NAME)
        val log = File(from.path + "-wal")
        val sql = db.openHelper.writableDatabase
        repeat(50) {
            sql.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }
            sql.beginTransactionNonExclusive()
            try {
                // Nothing left in the log: the file alone is everything.
                if (log.length() == 0L) {
                    from.copyTo(to, overwrite = true)
                    return@withContext
                }
            } finally {
                sql.endTransaction()
            }
            delay(50)
        }
        throw IOException("The database is busy")
    }

    /**
     * What is in [file], which is brought up to this version. Null if it is no backup of this app, is
     * damaged, or comes from a newer version.
     */
    suspend fun read(context: Context, file: File): Contents? = withContext(Dispatchers.IO) {
        try {
            if (!looksRight(file)) return@withContext null
            // Room itself has the last word, so that the app is sure to start with it.
            val db = Room.databaseBuilder(context, Db::class.java, file.absolutePath).build()
            try {
                val contents = Contents(db.trips().finished().first().size, db.fuel().all().first().size)
                db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }
                contents
            } finally {
                db.close()
            }
        } catch (e: Exception) {
            if (e is kotlin.coroutines.cancellation.CancellationException) throw e
            null
        }
    }

    private fun looksRight(file: File): Boolean {
        val start = ByteArray(HEADER.size)
        if (file.inputStream().use { it.read(start) } != start.size || !start.contentEquals(HEADER)) return false
        // Without this handler Android deletes a damaged file.
        return SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE, {}).use { sql ->
            val whole = sql.rawQuery("PRAGMA integrity_check", null).use { it.moveToFirst() && it.getString(0) == "ok" }
            val ours = sql.rawQuery("SELECT 1 FROM sqlite_master WHERE type = 'table' AND name IN ('Trip', 'FuelRecord')", null).use { it.count == 2 }
            whole && ours
        }
    }

    private fun staged(context: Context) = File(context.noBackupFilesDir, "restore.db")
    private fun undo(context: Context) = File(context.noBackupFilesDir, "undo.db")
    fun canUndo(context: Context) = undo(context).exists()

    /** Lets [file], checked by [read], take over at the next start. What there is now is kept for [stageUndo]. */
    suspend fun stage(context: Context, db: Db, file: File) = withContext(Dispatchers.IO) {
        val next = File(context.noBackupFilesDir, "restore.tmp")
        file.copyTo(next, overwrite = true)
        write(context, db, undo(context))
        if (!next.renameTo(staged(context))) throw IOException("Could not keep the file")
    }

    /** Like a new app from the next start on, only the size of the tank stays. [stageUndo] brings everything back. */
    suspend fun stageEmpty(context: Context, db: Db) = withContext(Dispatchers.IO) {
        val empty = File(context.noBackupFilesDir, "empty.db")
        SQLiteDatabase.deleteDatabase(empty)
        try {
            val new = Room.databaseBuilder(context, Db::class.java, empty.absolutePath).build()
            try {
                new.fuel().setTank((db.fuel().vehicle(DEFAULT_VEHICLE).first() ?: DEFAULT_CAR).tankCapacityGal)
                new.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }
            } finally {
                new.close()
            }
            stage(context, db, empty)
        } finally {
            SQLiteDatabase.deleteDatabase(empty)
        }
    }

    suspend fun stageUndo(context: Context, db: Db) = stage(context, db, undo(context))

    private fun finishRestore(context: Context) {
        val file = staged(context)
        if (!file.exists()) return
        val db = context.getDatabasePath(NAME)
        db.parentFile?.mkdirs()
        // The old log must not be applied to the new file. Cut off here, the next start does it again.
        for (end in listOf("-wal", "-shm")) File(db.path + end).delete()
        if (!file.renameTo(db)) throw IOException("Could not restore")
    }
}
