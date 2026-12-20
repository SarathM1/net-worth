package io.github.sarathm1.networth.security

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

/** The defaults are the protective ones, and also what applies if the file can't be read. */
data class SecuritySettings(val appLock: Boolean = true, val autoLock: AutoLock = AutoLock.OneMinute, val allowScreenshots: Boolean = false)

private val Context.store by preferencesDataStore("security", ReplaceFileCorruptionHandler { emptyPreferences() })

/** Security choices kept on this phone; they are never written to the Sheet. */
class SecurityStore(private val context: Context) {
    val settings: Flow<SecuritySettings> = context.store.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { saved ->
            val defaults = SecuritySettings()
            SecuritySettings(
                appLock = saved[APP_LOCK] ?: defaults.appLock,
                autoLock = AutoLock.entries.firstOrNull { it.name == saved[AUTO_LOCK] } ?: defaults.autoLock,
                allowScreenshots = saved[ALLOW_SCREENSHOTS] ?: defaults.allowScreenshots,
            )
        }

    suspend fun save(settings: SecuritySettings) {
        context.store.edit {
            it[APP_LOCK] = settings.appLock
            it[AUTO_LOCK] = settings.autoLock.name
            it[ALLOW_SCREENSHOTS] = settings.allowScreenshots
        }
    }

    private companion object {
        val APP_LOCK = booleanPreferencesKey("app_lock")
        val AUTO_LOCK = stringPreferencesKey("auto_lock")
        val ALLOW_SCREENSHOTS = booleanPreferencesKey("allow_screenshots")
    }
}
