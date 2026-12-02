package com.smartkid.app.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.smartkid.app.security.PinHasher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "smartkid_settings")

data class AppSettings(
    val childName: String = "",
    val onboardingDone: Boolean = false,
    val dailyStudyTargetMinutes: Int = 120,
    val hasPin: Boolean = false,
    val seeded: Boolean = false,
)

sealed interface PinResult {
    data object Ok : PinResult
    data class Wrong(val attemptsLeft: Int) : PinResult
    data class Locked(val untilMillis: Long) : PinResult
}

class SettingsRepository(private val context: Context) {

    private object Keys {
        val childName = stringPreferencesKey("child_name")
        val onboardingDone = booleanPreferencesKey("onboarding_done")
        val studyTarget = intPreferencesKey("study_target_minutes")
        val pinSalt = stringPreferencesKey("pin_salt")
        val pinHash = stringPreferencesKey("pin_hash")
        val pinIter = intPreferencesKey("pin_iter")
        val pinFails = intPreferencesKey("pin_fails")
        val pinLockUntil = longPreferencesKey("pin_lock_until")
        val seeded = booleanPreferencesKey("seeded")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            childName = p[Keys.childName] ?: "",
            onboardingDone = p[Keys.onboardingDone] ?: false,
            dailyStudyTargetMinutes = p[Keys.studyTarget] ?: 120,
            hasPin = p[Keys.pinHash] != null,
            seeded = p[Keys.seeded] ?: false,
        )
    }

    suspend fun current(): AppSettings = settings.first()

    suspend fun setChildName(name: String) = context.dataStore.edit { it[Keys.childName] = name.trim().take(30) }
    suspend fun setOnboardingDone() = context.dataStore.edit { it[Keys.onboardingDone] = true }
    suspend fun setStudyTarget(minutes: Int) = context.dataStore.edit { it[Keys.studyTarget] = minutes.coerceIn(15, 480) }
    suspend fun setSeeded() = context.dataStore.edit { it[Keys.seeded] = true }

    suspend fun setPin(pin: String) {
        require(PinHasher.isValidFormat(pin))
        val h = PinHasher.hash(pin)
        context.dataStore.edit {
            it[Keys.pinSalt] = h.saltB64
            it[Keys.pinHash] = h.hashB64
            it[Keys.pinIter] = h.iterations
            it[Keys.pinFails] = 0
            it.remove(Keys.pinLockUntil)
        }
    }

    /** Verifikasi PIN dengan batas 5 percobaan, lalu dikunci 60 detik (bertambah bila terus salah). */
    suspend fun verifyPin(pin: String, nowMillis: Long = System.currentTimeMillis()): PinResult {
        val p = context.dataStore.data.first()
        val lockUntil = p[Keys.pinLockUntil] ?: 0L
        if (lockUntil > nowMillis) return PinResult.Locked(lockUntil)
        val salt = p[Keys.pinSalt] ?: return PinResult.Wrong(0)
        val hash = p[Keys.pinHash] ?: return PinResult.Wrong(0)
        val iter = p[Keys.pinIter] ?: 60_000
        val ok = PinHasher.verify(pin, PinHasher.Hashed(salt, hash, iter))
        if (ok) {
            context.dataStore.edit { it[Keys.pinFails] = 0; it.remove(Keys.pinLockUntil) }
            return PinResult.Ok
        }
        val fails = (p[Keys.pinFails] ?: 0) + 1
        return if (fails % MAX_ATTEMPTS == 0) {
            val rounds = fails / MAX_ATTEMPTS
            val until = nowMillis + 60_000L * rounds
            context.dataStore.edit { it[Keys.pinFails] = fails; it[Keys.pinLockUntil] = until }
            PinResult.Locked(until)
        } else {
            context.dataStore.edit { it[Keys.pinFails] = fails }
            PinResult.Wrong(MAX_ATTEMPTS - fails % MAX_ATTEMPTS)
        }
    }

    suspend fun clearAll() = context.dataStore.edit { it.clear() }

    companion object {
        const val MAX_ATTEMPTS = 5
    }
}
