package io.github.bill092738.tripcomputer.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.bill092738.tripcomputer.core.Units
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class Average { WITH_STOPS, MOVING }
enum class Night { SYSTEM, ALWAYS }
/** What is heard every twenty miles. */
enum class Mile { VOICE, NOTES, OFF }

/** What the display can show, in the order of the rocker. */
enum class Item(val inMemory: Boolean = true) { TIME, ECONOMY(inMemory = false), RANGE(inMemory = false), DISTANCE, AVERAGE, TOP, SPEED(inMemory = false), COMPASS(inMemory = false), ALTITUDE(inMemory = false), COST }

data class Settings(
    val units: Units = Units.MILES,
    val average: Average = Average.WITH_STOPS,
    val night: Night = Night.ALWAYS,
    val keepScreenOn: Boolean = true,
    /** The brightness goes by the light sensor, instead of being left to the phone. */
    val dimByLight: Boolean = true,
    val sounds: Boolean = true,
    val speedWarnings: Boolean = true,
    /** One reminder above this, and a warning for as long as the car is above the other. */
    val remindMph: Double = 70.0,
    val warnMph: Double = 80.0,
    val mile: Mile = Mile.VOICE,
    val restReminder: Boolean = true,
    /** The best start to 60 mph, and to 100 km/h. */
    val best60Ms: Long? = null,
    val best100Ms: Long? = null,
    /** Trips start and end with the Bluetooth device at [carAddress]. */
    val autoRecord: Boolean = false,
    val carAddress: String? = null,
    /** What the display showed last. */
    val item: Item = Item.SPEED,
    val memory: Int = Memory.JOURNEY,
)

private val Context.store by preferencesDataStore("settings")

class SettingsStore(private val context: Context) {
    private val units = stringPreferencesKey("units")
    private val average = stringPreferencesKey("average")
    private val night = stringPreferencesKey("night")
    private val keepScreenOn = booleanPreferencesKey("keepScreenOn")
    private val sounds = booleanPreferencesKey("sounds")
    private val speedWarnings = booleanPreferencesKey("speedWarnings")
    private val remindMph = doublePreferencesKey("remindMph")
    private val warnMph = doublePreferencesKey("warnMph")
    private val mile = stringPreferencesKey("mile")
    private val autoRecord = booleanPreferencesKey("autoRecord")
    private val carAddress = stringPreferencesKey("carAddress")
    private val restReminder = booleanPreferencesKey("restReminder")
    private val dimByLight = booleanPreferencesKey("dimByLight")
    private val best60Ms = longPreferencesKey("best60Ms")
    private val best100Ms = longPreferencesKey("best100Ms")
    private val item = stringPreferencesKey("item")
    private val memory = intPreferencesKey("memory")

    val settings: Flow<Settings> = context.store.data.map { p ->
        val d = Settings()
        Settings(
            units = Units.entries.find { it.name == p[units] } ?: d.units,
            average = Average.entries.find { it.name == p[average] } ?: d.average,
            night = Night.entries.find { it.name == p[night] } ?: d.night,
            keepScreenOn = p[keepScreenOn] ?: d.keepScreenOn,
            sounds = p[sounds] ?: d.sounds,
            speedWarnings = p[speedWarnings] ?: d.speedWarnings,
            remindMph = p[remindMph] ?: d.remindMph,
            warnMph = p[warnMph] ?: d.warnMph,
            mile = Mile.entries.find { it.name == p[mile] } ?: d.mile,
            autoRecord = p[autoRecord] ?: d.autoRecord,
            carAddress = p[carAddress],
            restReminder = p[restReminder] ?: d.restReminder,
            dimByLight = p[dimByLight] ?: d.dimByLight,
            best60Ms = p[best60Ms],
            best100Ms = p[best100Ms],
            item = Item.entries.find { it.name == p[item] } ?: d.item,
            memory = p[memory] ?: d.memory,
        )
    }

    suspend fun save(s: Settings) {
        context.store.edit { p ->
            p[units] = s.units.name
            p[average] = s.average.name
            p[night] = s.night.name
            p[keepScreenOn] = s.keepScreenOn
            p[sounds] = s.sounds
            p[speedWarnings] = s.speedWarnings
            p[remindMph] = s.remindMph
            p[warnMph] = s.warnMph
            p[mile] = s.mile.name
            p[autoRecord] = s.autoRecord
            s.carAddress?.let { p[carAddress] = it }
            p[restReminder] = s.restReminder
            p[dimByLight] = s.dimByLight
            s.best60Ms.let { if (it == null) p.remove(best60Ms) else p[best60Ms] = it }
            s.best100Ms.let { if (it == null) p.remove(best100Ms) else p[best100Ms] = it }
            p[item] = s.item.name
            p[memory] = s.memory
        }
    }
}
