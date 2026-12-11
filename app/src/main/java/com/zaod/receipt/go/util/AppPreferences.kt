package com.zaod.receipt.go.util

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "receipt_go_prefs")

data class UserPreferencesState(
    val uiLanguage: String = "en", // "en" or "ur"
    val onboardingCompleted: Boolean = false,
    val voiceConsentAccepted: Boolean = false,
    val preferredVoiceLanguage: String = "ur-PK",
    val voiceRequestsToday: Int = 0
)

class AppPreferences(private val context: Context) {

    private object Keys {
        val UI_LANGUAGE = stringPreferencesKey("ui_language")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val VOICE_CONSENT_ACCEPTED = booleanPreferencesKey("voice_consent_accepted")
        val PREFERRED_VOICE_LANGUAGE = stringPreferencesKey("preferred_voice_language")
        val VOICE_USAGE_DATE = stringPreferencesKey("voice_usage_date")
        val VOICE_USAGE_COUNT = intPreferencesKey("voice_usage_count")
    }

    val preferencesFlow: Flow<UserPreferencesState> = context.dataStore.data.map { prefs ->
        val today = todayDateKey()
        val storedDate = prefs[Keys.VOICE_USAGE_DATE] ?: ""
        val countToday = if (storedDate == today) prefs[Keys.VOICE_USAGE_COUNT] ?: 0 else 0
        UserPreferencesState(
            uiLanguage = prefs[Keys.UI_LANGUAGE] ?: "en",
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            voiceConsentAccepted = prefs[Keys.VOICE_CONSENT_ACCEPTED] ?: false,
            preferredVoiceLanguage = prefs[Keys.PREFERRED_VOICE_LANGUAGE] ?: "ur-PK",
            voiceRequestsToday = countToday
        )
    }

    suspend fun getSnapshot(): UserPreferencesState = preferencesFlow.first()

    suspend fun setUiLanguage(langCode: String) {
        val clean = if (langCode == "ur") "ur" else "en"
        context.dataStore.edit { it[Keys.UI_LANGUAGE] = clean }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setVoiceConsentAccepted(accepted: Boolean) {
        context.dataStore.edit { it[Keys.VOICE_CONSENT_ACCEPTED] = accepted }
    }

    suspend fun setPreferredVoiceLanguage(localeTag: String) {
        context.dataStore.edit { it[Keys.PREFERRED_VOICE_LANGUAGE] = localeTag }
    }

    suspend fun canMakeVoiceRequest(): Boolean {
        val snapshot = getSnapshot()
        return snapshot.voiceRequestsToday < FeatureGate.VOICE_DAILY_REQUEST_CAP
    }

    suspend fun recordVoiceRequest() {
        val today = todayDateKey()
        context.dataStore.edit { prefs ->
            val currentDate = prefs[Keys.VOICE_USAGE_DATE] ?: ""
            val currentCount = if (currentDate == today) prefs[Keys.VOICE_USAGE_COUNT] ?: 0 else 0
            prefs[Keys.VOICE_USAGE_DATE] = today
            prefs[Keys.VOICE_USAGE_COUNT] = currentCount + 1
        }
    }

    suspend fun exportSafePreferencesJson(): JSONObject {
        val state = getSnapshot()
        return JSONObject().apply {
            put("uiLanguage", state.uiLanguage)
            put("onboardingCompleted", state.onboardingCompleted)
            put("voiceConsentAccepted", state.voiceConsentAccepted)
            put("preferredVoiceLanguage", state.preferredVoiceLanguage)
        }
    }

    suspend fun importSafePreferencesJson(json: JSONObject?) {
        if (json == null) return
        context.dataStore.edit { prefs ->
            if (json.has("uiLanguage")) {
                val lang = json.optString("uiLanguage", "en")
                prefs[Keys.UI_LANGUAGE] = if (lang == "ur") "ur" else "en"
            }
            if (json.has("onboardingCompleted")) {
                prefs[Keys.ONBOARDING_COMPLETED] = json.optBoolean("onboardingCompleted", true)
            }
            if (json.has("voiceConsentAccepted")) {
                prefs[Keys.VOICE_CONSENT_ACCEPTED] = json.optBoolean("voiceConsentAccepted", false)
            }
            if (json.has("preferredVoiceLanguage")) {
                prefs[Keys.PREFERRED_VOICE_LANGUAGE] = json.optString("preferredVoiceLanguage", "ur-PK")
            }
        }
    }

    suspend fun resetAll() {
        context.dataStore.edit { it.clear() }
    }

    private fun todayDateKey(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }
}
