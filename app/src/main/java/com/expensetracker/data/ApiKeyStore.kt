package com.expensetracker.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The user-provided Gemini API key, kept in app-private SharedPreferences.
 * Held as snapshot state so the settings screen and the drawer track edits.
 */
class ApiKeyStore(context: Context) {

    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var key by mutableStateOf(prefs.getString(PREF_KEY, "").orEmpty())
        private set

    val isSet: Boolean get() = key.isNotBlank()

    fun save(value: String) {
        key = value.trim()
        prefs.edit().putString(PREF_KEY, key).apply()
    }

    private companion object {
        const val PREF_KEY = "gemini_api_key"
    }
}
