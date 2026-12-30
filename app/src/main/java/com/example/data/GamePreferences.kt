package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.game.VibrationLevel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.gamePrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "ludo_ladders_prefs")

data class LocalGamePrefs(
    val darkMode: Boolean = false,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val vibrationLevel: VibrationLevel = VibrationLevel.MODERATE,
    val guestEnabled: Boolean = false,
    val guestName: String = "",
    val guestDob: String = "",
    val guestGender: String = "",
    val localLudoWins: Int = 0,
    val localLudoPlayed: Int = 0,
    val localSnakesWins: Int = 0,
    val localSnakesPlayed: Int = 0,
)

class GamePreferences(private val context: Context) {
    private val keyDarkMode = booleanPreferencesKey("amoled_dark_mode")
    private val keySound = booleanPreferencesKey("sound_enabled")
    private val keyHaptics = booleanPreferencesKey("haptics_enabled")
    private val keyVibrationLevel = stringPreferencesKey("vibration_level")
    private val keyGuestEnabled = booleanPreferencesKey("guest_enabled")
    private val keyGuestName = stringPreferencesKey("guest_name")
    private val keyGuestDob = stringPreferencesKey("guest_dob")
    private val keyGuestGender = stringPreferencesKey("guest_gender")
    private val keyLudoWins = intPreferencesKey("local_ludo_wins")
    private val keyLudoPlayed = intPreferencesKey("local_ludo_played")
    private val keySnakesWins = intPreferencesKey("local_snakes_wins")
    private val keySnakesPlayed = intPreferencesKey("local_snakes_played")

    val prefsFlow: Flow<LocalGamePrefs> = context.applicationContext.gamePrefsDataStore.data.map { prefs ->
        val legacyHaptics = prefs[keyHaptics] ?: true
        val levelRaw = prefs[keyVibrationLevel]
        val vibLevel = if (levelRaw != null) {
            VibrationLevel.fromRaw(levelRaw)
        } else if (legacyHaptics) {
            VibrationLevel.MODERATE
        } else {
            VibrationLevel.OFF
        }
        LocalGamePrefs(
            darkMode = prefs[keyDarkMode] ?: false,
            soundEnabled = prefs[keySound] ?: true,
            hapticsEnabled = vibLevel != VibrationLevel.OFF,
            vibrationLevel = vibLevel,
            guestEnabled = prefs[keyGuestEnabled] ?: false,
            guestName = prefs[keyGuestName].orEmpty(),
            guestDob = prefs[keyGuestDob].orEmpty(),
            guestGender = prefs[keyGuestGender].orEmpty(),
            localLudoWins = prefs[keyLudoWins] ?: 0,
            localLudoPlayed = prefs[keyLudoPlayed] ?: 0,
            localSnakesWins = prefs[keySnakesWins] ?: 0,
            localSnakesPlayed = prefs[keySnakesPlayed] ?: 0,
        )
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.applicationContext.gamePrefsDataStore.edit { it[keyDarkMode] = enabled }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.applicationContext.gamePrefsDataStore.edit { it[keySound] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        setVibrationLevel(if (enabled) VibrationLevel.MODERATE else VibrationLevel.OFF)
    }

    suspend fun setVibrationLevel(level: VibrationLevel) {
        context.applicationContext.gamePrefsDataStore.edit { prefs ->
            prefs[keyVibrationLevel] = level.name
            prefs[keyHaptics] = level != VibrationLevel.OFF
        }
    }

    suspend fun saveGuestProfile(name: String, dob: String, gender: String) {
        context.applicationContext.gamePrefsDataStore.edit { prefs ->
            prefs[keyGuestEnabled] = true
            prefs[keyGuestName] = name.trim().take(30)
            prefs[keyGuestDob] = dob.trim().take(20)
            prefs[keyGuestGender] = gender.trim().take(20)
        }
    }

    suspend fun clearGuestProfile() {
        context.applicationContext.gamePrefsDataStore.edit { prefs ->
            prefs[keyGuestEnabled] = false
        }
    }

    suspend fun recordOfflineResult(isLudo: Boolean, won: Boolean) {
        context.applicationContext.gamePrefsDataStore.edit { prefs ->
            if (isLudo) {
                prefs[keyLudoPlayed] = (prefs[keyLudoPlayed] ?: 0) + 1
                if (won) prefs[keyLudoWins] = (prefs[keyLudoWins] ?: 0) + 1
            } else {
                prefs[keySnakesPlayed] = (prefs[keySnakesPlayed] ?: 0) + 1
                if (won) prefs[keySnakesWins] = (prefs[keySnakesWins] ?: 0) + 1
            }
        }
    }
}
