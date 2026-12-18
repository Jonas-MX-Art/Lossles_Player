package com.audiopuro.app.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.audiopuro.app.ui.theme.OledPalette
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.prefsDataStore by preferencesDataStore("audiopuro_settings")

class PreferencesStore(private val context: Context) {

    private object Keys {
        val PALETTE = stringPreferencesKey("palette_id")
        val LAST_URI = stringPreferencesKey("last_track_uri")
        val EXTERNAL_PKG = stringPreferencesKey("external_pkg")
        val EXTERNAL_URL = stringPreferencesKey("external_url")
    }

    val paletteFlow: Flow<OledPalette> = context.prefsDataStore.data.map {
        OledPalette.fromId(it[Keys.PALETTE])
    }

    val lastTrackUriFlow: Flow<String?> = context.prefsDataStore.data.map {
        it[Keys.LAST_URI]
    }

    val externalPackageFlow: Flow<String?> = context.prefsDataStore.data.map {
        it[Keys.EXTERNAL_PKG]
    }

    val externalUrlFlow: Flow<String> = context.prefsDataStore.data.map {
        it[Keys.EXTERNAL_URL] ?: "https://bandcamp.com"
    }

    suspend fun savePalette(palette: OledPalette) {
        context.prefsDataStore.edit { it[Keys.PALETTE] = palette.id }
    }

    suspend fun saveLastTrackUri(uri: String) {
        context.prefsDataStore.edit { it[Keys.LAST_URI] = uri }
    }

    suspend fun saveExternalTarget(packageName: String?, url: String) {
        context.prefsDataStore.edit { prefs ->
            if (packageName.isNullOrBlank()) prefs.remove(Keys.EXTERNAL_PKG)
            else prefs[Keys.EXTERNAL_PKG] = packageName
            prefs[Keys.EXTERNAL_URL] = url.trim()
        }
    }
}
