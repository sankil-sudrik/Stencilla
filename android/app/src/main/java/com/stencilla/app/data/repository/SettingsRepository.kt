package com.stencilla.app.data.repository

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsStore by preferencesDataStore(name = "stencilla_settings")

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val KEY_THEME = stringPreferencesKey("theme")
    private val KEY_FIGURE = stringPreferencesKey("figure")

    /** "system", "light" or "dark". Belongs to this phone, so it is not synced. */
    val themeFlow: Flow<String> = context.settingsStore.data.map { it[KEY_THEME] ?: "system" }

    suspend fun setTheme(theme: String) {
        context.settingsStore.edit { it[KEY_THEME] = theme }
    }

    /** Who wears the clothes in new pictures: "mannequin", "male" or "female". */
    val figureFlow: Flow<String> = context.settingsStore.data.map { it[KEY_FIGURE] ?: "mannequin" }

    suspend fun setFigure(figure: String) {
        context.settingsStore.edit { it[KEY_FIGURE] = figure }
    }
}
