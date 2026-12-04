package com.alinawaz.pixeldoc.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.readingStore by preferencesDataStore(name = "reading_state")

data class ReadingState(
    val page: Int = 0,
    val scrollY: Int = 0,
    val zoom: Float = 1f
)

/** Per-document resume: page, scroll offset and zoom, keyed by URI hash. */
class ReadingStateStore(private val context: Context) {

    suspend fun load(key: String): ReadingState {
        val prefs = context.readingStore.data.first()
        return ReadingState(
            page = prefs[intPreferencesKey("page_$key")] ?: 0,
            scrollY = prefs[intPreferencesKey("scroll_$key")] ?: 0,
            zoom = prefs[floatPreferencesKey("zoom_$key")] ?: 1f
        )
    }

    suspend fun save(key: String, state: ReadingState) {
        context.readingStore.edit { prefs ->
            prefs[intPreferencesKey("page_$key")] = state.page
            prefs[intPreferencesKey("scroll_$key")] = state.scrollY
            prefs[floatPreferencesKey("zoom_$key")] = state.zoom
        }
    }

    suspend fun savePage(key: String, page: Int, zoom: Float) {
        context.readingStore.edit { prefs ->
            prefs[intPreferencesKey("page_$key")] = page
            prefs[floatPreferencesKey("zoom_$key")] = zoom
        }
    }

    suspend fun saveScroll(key: String, scrollY: Int) {
        context.readingStore.edit { prefs ->
            prefs[intPreferencesKey("scroll_$key")] = scrollY
        }
    }
}
