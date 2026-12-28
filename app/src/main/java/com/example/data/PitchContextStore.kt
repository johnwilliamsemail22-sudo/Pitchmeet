package com.example.data

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private const val TAG = "PitchContextStore"

private val Context.pitchContextDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "pitch_context_prefs"
)

class PitchContextStore(private val context: Context) {

    private object Keys {
        val GOAL = stringPreferencesKey("ai_goal")
        val BEHAVIOR = stringPreferencesKey("ai_behavior")
        val OFFER_SUMMARY = stringPreferencesKey("offer_summary")
        val FOCUS_NOTES = stringPreferencesKey("focus_notes")
        val INVITE_BASE_DOMAIN = stringPreferencesKey("invite_base_domain")
    }

    val pitchContextFlow: Flow<PitchContext> = context.pitchContextDataStore.data
        .catch { e ->
            if (e is IOException) {
                Log.w(TAG, "Error reading AI instructions preferences", e)
                emit(emptyPreferences())
            } else {
                Log.e(TAG, "Unexpected error reading AI instructions preferences", e)
                emit(emptyPreferences())
            }
        }
        .map { prefs ->
            PitchContext(
                goal = prefs[Keys.GOAL].orEmpty(),
                behavior = prefs[Keys.BEHAVIOR].orEmpty(),
                offerSummary = prefs[Keys.OFFER_SUMMARY].orEmpty(),
                focusNotes = prefs[Keys.FOCUS_NOTES].orEmpty(),
                inviteBaseDomain = prefs[Keys.INVITE_BASE_DOMAIN].orEmpty(),
            )
        }

    suspend fun saveContext(pitchContext: PitchContext) {
        try {
            context.pitchContextDataStore.edit { prefs ->
                prefs[Keys.GOAL] = pitchContext.goal.trim()
                prefs[Keys.BEHAVIOR] = pitchContext.behavior.trim()
                prefs[Keys.OFFER_SUMMARY] = pitchContext.offerSummary.trim()
                prefs[Keys.FOCUS_NOTES] = pitchContext.focusNotes.trim()
                prefs[Keys.INVITE_BASE_DOMAIN] = pitchContext.inviteBaseDomain.trim()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save AI instructions preferences", e)
        }
    }
}
