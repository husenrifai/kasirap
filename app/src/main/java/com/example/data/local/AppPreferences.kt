package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.posDataStore by preferencesDataStore(name = "kasir_pos_prefs")

class AppPreferences(private val context: Context) {
    private object Keys {
        val STORE_NAME = stringPreferencesKey("store_name")
        val DEVICE_ID = stringPreferencesKey("device_id")
        val ADMIN_LABEL = stringPreferencesKey("admin_label")
        val APPS_SCRIPT_URL = stringPreferencesKey("apps_script_url")
        val SETTINGS_PIN = stringPreferencesKey("settings_pin")
        val PRINTER_MAC = stringPreferencesKey("printer_mac")
        val PRINTER_NAME = stringPreferencesKey("printer_name")
        val LAST_SYNC_AT = longPreferencesKey("last_sync_at")
        val LAST_ADMIN_SYNC_AT = longPreferencesKey("last_admin_sync_at")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val VIBRATE_ENABLED = booleanPreferencesKey("vibrate_enabled")
    }

    val settingsFlow: Flow<AppSettings> = context.posDataStore.data.map { prefs ->
        AppSettings(
            storeName = prefs[Keys.STORE_NAME].orEmpty().ifBlank { AppSettings.DEFAULT_STORE_NAME },
            deviceId = prefs[Keys.DEVICE_ID].orEmpty(),
            adminLabel = prefs[Keys.ADMIN_LABEL].orEmpty(),
            appsScriptUrl = prefs[Keys.APPS_SCRIPT_URL].orEmpty(),
            settingsPin = prefs[Keys.SETTINGS_PIN] ?: AppSettings.DEFAULT_PIN,
            printerMac = prefs[Keys.PRINTER_MAC].orEmpty(),
            printerName = prefs[Keys.PRINTER_NAME].orEmpty(),
            lastSyncAt = prefs[Keys.LAST_SYNC_AT] ?: 0L,
            lastAdminSyncAt = prefs[Keys.LAST_ADMIN_SYNC_AT] ?: 0L,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            vibrateEnabled = prefs[Keys.VIBRATE_ENABLED] ?: true,
        )
    }

    suspend fun getSnapshot(): AppSettings = settingsFlow.first()

    /**
     * Locks device_id once on initial setup. Subsequent calls are ignored if already set.
     */
    suspend fun lockInitialDeviceId(
        deviceId: String,
        storeName: String?,
        initialAppsScriptUrl: String?,
    ) {
        val normalizedId = deviceId.trim().lowercase()
        if (normalizedId.isEmpty()) return
        context.posDataStore.edit { prefs ->
            if (prefs[Keys.DEVICE_ID].isNullOrBlank()) {
                prefs[Keys.DEVICE_ID] = normalizedId
            }
            if (!storeName.isNullOrBlank()) {
                prefs[Keys.STORE_NAME] = storeName.trim()
            }
            if (!initialAppsScriptUrl.isNullOrBlank()) {
                prefs[Keys.APPS_SCRIPT_URL] = initialAppsScriptUrl.trim()
            }
        }
    }

    suspend fun updateStoreName(storeName: String) {
        val clean = storeName.trim()
        if (clean.isEmpty()) return
        context.posDataStore.edit { prefs ->
            prefs[Keys.STORE_NAME] = clean
        }
    }

    /**
     * Read-only admin label updated strictly from remote Google Apps Script sync.
     */
    suspend fun updateRemoteAdminLabel(label: String, syncedAtMillis: Long) {
        context.posDataStore.edit { prefs ->
            prefs[Keys.ADMIN_LABEL] = label.trim()
            prefs[Keys.LAST_ADMIN_SYNC_AT] = syncedAtMillis
        }
    }

    suspend fun updateLastSyncAt(syncedAtMillis: Long) {
        context.posDataStore.edit { prefs ->
            prefs[Keys.LAST_SYNC_AT] = syncedAtMillis
        }
    }

    suspend fun updateAppsScriptUrl(url: String) {
        context.posDataStore.edit { prefs ->
            prefs[Keys.APPS_SCRIPT_URL] = url.trim()
        }
    }

    suspend fun updateSettingsPin(newPin: String) {
        context.posDataStore.edit { prefs ->
            prefs[Keys.SETTINGS_PIN] = newPin.trim()
        }
    }

    suspend fun savePrinter(name: String, macAddress: String) {
        context.posDataStore.edit { prefs ->
            prefs[Keys.PRINTER_NAME] = name.trim()
            prefs[Keys.PRINTER_MAC] = macAddress.trim()
        }
    }

    suspend fun clearPrinter() {
        context.posDataStore.edit { prefs ->
            prefs.remove(Keys.PRINTER_NAME)
            prefs.remove(Keys.PRINTER_MAC)
        }
    }

    suspend fun updateFeedbackPrefs(soundEnabled: Boolean, vibrateEnabled: Boolean) {
        context.posDataStore.edit { prefs ->
            prefs[Keys.SOUND_ENABLED] = soundEnabled
            prefs[Keys.VIBRATE_ENABLED] = vibrateEnabled
        }
    }
}
