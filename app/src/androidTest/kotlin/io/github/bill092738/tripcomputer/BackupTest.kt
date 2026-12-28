package io.github.bill092738.tripcomputer

import android.content.Context
import android.content.ContextWrapper
import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.bill092738.tripcomputer.core.CarInfo
import io.github.bill092738.tripcomputer.data.Backup
import io.github.bill092738.tripcomputer.data.Db
import io.github.bill092738.tripcomputer.data.FuelRecord
import io.github.bill092738.tripcomputer.data.TrackPoint
import io.github.bill092738.tripcomputer.data.Trip
import java.io.File
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** In a folder of its own: the app's real data is not touched. */
@RunWith(AndroidJUnit4::class)
class BackupTest {
    private val root = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "backuptest")
    private val context = object : ContextWrapper(InstrumentationRegistry.getInstrumentation().targetContext) {
        override fun getDatabasePath(name: String) = if (name.startsWith("/")) File(name) else File(root, "databases/$name")
        override fun getNoBackupFilesDir() = File(root, "files").apply { mkdirs() }
        override fun getApplicationContext(): Context = this
    }
    private val file = File(root, "copy.db")
    private lateinit var db: Db

    @Before fun open() { root.deleteRecursively(); File(root, "databases").mkdirs(); db = Backup.open(context) }
    @After fun close() { db.close(); root.deleteRecursively() }

    private fun restart() { db.close(); db = Backup.open(context) }
    private suspend fun fill(miles: Double) = db.fuel().save(FuelRecord(timestamp = miles.toLong(), gallons = 9.0, totalCost = 30.0, odometerMi = miles))
    private suspend fun miles() = db.fuel().all().first().map { it.odometerMi }

    @Test fun thereAndBack() = runBlocking {
        fill(100.0)
        db.trips().insert(Trip(startTime = 1, endTime = 2))
        Backup.write(context, db, file)
        fill(200.0)
        assertEquals(Backup.Contents(1, 1), Backup.read(context, file))
        Backup.stage(context, db, file)
        assertEquals(listOf(100.0, 200.0), miles())
        restart()
        assertEquals(listOf(100.0), miles())
        assertTrue(Backup.canUndo(context))
        Backup.stageUndo(context, db)
        restart()
        assertEquals(listOf(100.0, 200.0), miles())
    }

    @Test fun eraseKeepsTheTankAndCanBeUndone() = runBlocking {
        fill(100.0)
        db.fuel().setTank(20.0)
        db.fuel().setCar(CarInfo(make = "Mercury"))
        Backup.stageEmpty(context, db)
        restart()
        assertEquals(emptyList<Double>(), miles())
        assertEquals(20.0, db.fuel().vehicle(1).first()!!.tankCapacityGal, 0.0)
        assertEquals("Mercury", db.fuel().vehicle(1).first()!!.make)
        fill(300.0)
        Backup.stageUndo(context, db)
        restart()
        assertEquals(listOf(100.0), miles())
    }

    @Test fun nothingIsLostWhileWriting() = runBlocking {
        val writer = async(kotlinx.coroutines.Dispatchers.IO) { for (i in 1..300) fill(i.toDouble()) }
        repeat(10) {
            Backup.write(context, db, file)
            val n = Backup.read(context, file)!!.fills
            assertTrue("$n", n in 0..300)
        }
        writer.await()
        Backup.write(context, db, file)
        assertEquals(300, Backup.read(context, file)!!.fills)
    }

    @Test fun otherFilesAreRefused() = runBlocking {
        file.writeText("")
        assertNull(Backup.read(context, file))
        file.writeText("not a database, but long enough to have a header")
        assertNull(Backup.read(context, file))
        file.delete()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { it.execSQL("CREATE TABLE Other (id INTEGER)") }
        assertNull(Backup.read(context, file))

        for (i in 1..200) fill(i.toDouble())
        Backup.write(context, db, file)
        val whole = file.readBytes()
        file.writeBytes(whole.copyOf(whole.size / 2))
        assertNull(Backup.read(context, file))
        file.writeBytes(whole)
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { it.version = 99 }
        assertNull(Backup.read(context, file))
        assertFalse(Backup.canUndo(context))
    }

    /** 1 mile per minute; filled up in the middle of the trip. */
    @Test fun aFillUpDuringATripSplitsItsMiles() = runBlocking {
        fill(1.0)
        val id = db.trips().insert(Trip(startTime = 1_000, distanceMi = 0.0))
        val perPoint = 1609.344 / 60 / 111_132.95
        for (i in 0..600) db.trips().insert(TrackPoint(tripId = id, segment = 0, timestamp = 1_000L + i * 1000, lat = 45 + i * perPoint, lon = -83.0, speedMph = 60.0, bearing = 0f, accuracyM = 4f))
        db.trips().update(Trip(id, startTime = 1_000, distanceMi = 10.0))
        assertEquals(10.0, db.fuel().milesSince(0).first(), 1e-6)
        assertEquals(6.0, db.fuel().milesSince(241_000).first(), 0.02)
        db.trips().update(Trip(id, startTime = 1_000, endTime = 601_000, distanceMi = 10.0))
        assertEquals(6.0, db.fuel().milesSince(241_000).first(), 0.02)
        assertEquals(0.0, db.fuel().milesSince(700_000).first(), 1e-6)
    }
}
