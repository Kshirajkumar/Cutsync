package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.CryptoHelper
import com.example.model.KinApiKeyProfile
import com.example.model.KinSettingsState
import com.example.model.OpenRouterModelOption
import com.example.model.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException
import java.util.UUID

private val Context.cutSyncSettingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "cutsync_kin_settings")

interface SettingsStore {
    val settingsFlow: Flow<KinSettingsState>
    suspend fun getCurrentSettings(): KinSettingsState
    suspend fun setThemePreference(preference: ThemePreference)
    suspend fun setUserInKin(inKin: Boolean)
    suspend fun setAutoUseKinOpenRouter(autoUse: Boolean)
    suspend fun addKinOpenRouterKey(
        label: String,
        rawApiKey: String,
        topFiveModels: List<OpenRouterModelOption>,
    ): KinApiKeyProfile
    suspend fun selectActiveKey(keyId: String)
    suspend fun selectModelForKey(keyId: String, modelId: String)
    suspend fun updateTopFiveModelsForKey(keyId: String, topFiveModels: List<OpenRouterModelOption>)
    suspend fun removeKey(keyId: String)
    suspend fun saveCreatorOnboardingProfile(
        displayName: String,
        niche: String,
        enrollInKin: Boolean,
    )
    fun decryptProfileKey(profile: KinApiKeyProfile): String
}

class SettingsRepository(private val context: Context) : SettingsStore {

    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val IS_USER_IN_KIN = booleanPreferencesKey("is_user_in_kin")
        val AUTO_USE_KIN_OPENROUTER = booleanPreferencesKey("auto_use_kin_openrouter")
        val KEY_PROFILES_JSON = stringPreferencesKey("kin_key_profiles_json")
        val ACTIVE_KEY_ID = stringPreferencesKey("kin_active_key_id")
        val CREATOR_DISPLAY_NAME = stringPreferencesKey("creator_display_name")
        val PREFERRED_NICHE = stringPreferencesKey("creator_preferred_niche")
        val HAS_COMPLETED_ONBOARDING = booleanPreferencesKey("has_completed_signup_onboarding")
    }

    override val settingsFlow: Flow<KinSettingsState> = context.cutSyncSettingsDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(androidx.datastore.preferences.core.emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val themeName = prefs[Keys.THEME_MODE] ?: ThemePreference.SYSTEM.name
            val theme = ThemePreference.entries.firstOrNull { it.name == themeName } ?: ThemePreference.SYSTEM
            val profilesRaw = prefs[Keys.KEY_PROFILES_JSON].orEmpty()
            val profiles = if (profilesRaw.isBlank()) {
                emptyList()
            } else {
                try {
                    json.decodeFromString<List<KinApiKeyProfile>>(profilesRaw)
                } catch (_: Exception) {
                    emptyList()
                }
            }
            KinSettingsState(
                themePreference = theme,
                isUserInKin = prefs[Keys.IS_USER_IN_KIN] ?: false,
                autoUseKinOpenRouter = prefs[Keys.AUTO_USE_KIN_OPENROUTER] ?: true,
                keyProfiles = profiles,
                activeKeyId = prefs[Keys.ACTIVE_KEY_ID],
                creatorDisplayName = prefs[Keys.CREATOR_DISPLAY_NAME].orEmpty(),
                preferredNiche = prefs[Keys.PREFERRED_NICHE].orEmpty(),
                hasCompletedSignUpOnboarding = prefs[Keys.HAS_COMPLETED_ONBOARDING] ?: false
            )
        }

    override suspend fun getCurrentSettings(): KinSettingsState = settingsFlow.first()

    override suspend fun setThemePreference(preference: ThemePreference) {
        context.cutSyncSettingsDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = preference.name
        }
    }

    override suspend fun setUserInKin(inKin: Boolean) {
        context.cutSyncSettingsDataStore.edit { prefs ->
            prefs[Keys.IS_USER_IN_KIN] = inKin
        }
    }

    override suspend fun setAutoUseKinOpenRouter(autoUse: Boolean) {
        context.cutSyncSettingsDataStore.edit { prefs ->
            prefs[Keys.AUTO_USE_KIN_OPENROUTER] = autoUse
        }
    }

    override suspend fun addKinOpenRouterKey(
        label: String,
        rawApiKey: String,
        topFiveModels: List<OpenRouterModelOption>,
    ): KinApiKeyProfile {
        val cleanKey = rawApiKey.trim()
        val encrypted = CryptoHelper.encrypt(cleanKey)
        val cappedModels = topFiveModels.take(5)
        val profile = KinApiKeyProfile(
            id = UUID.randomUUID().toString().take(12),
            label = label.trim().ifBlank { "OpenRouter Key" }.take(36),
            maskedKey = CryptoHelper.maskApiKey(cleanKey),
            encryptedKey = encrypted,
            topFiveModels = cappedModels,
            selectedModelId = cappedModels.firstOrNull()?.id ?: "google/gemini-2.5-flash",
        )

        context.cutSyncSettingsDataStore.edit { prefs ->
            val current = decodeProfiles(prefs[Keys.KEY_PROFILES_JSON])
            val updated = listOf(profile) + current
            prefs[Keys.KEY_PROFILES_JSON] = json.encodeToString(updated)
            prefs[Keys.ACTIVE_KEY_ID] = profile.id
            // Automatically enroll user in Kin & activate OpenRouter when they add their own key
            prefs[Keys.IS_USER_IN_KIN] = true
            prefs[Keys.AUTO_USE_KIN_OPENROUTER] = true
        }
        return profile
    }

    override suspend fun selectActiveKey(keyId: String) {
        context.cutSyncSettingsDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_KEY_ID] = keyId
            prefs[Keys.IS_USER_IN_KIN] = true
            prefs[Keys.AUTO_USE_KIN_OPENROUTER] = true
        }
    }

    override suspend fun selectModelForKey(keyId: String, modelId: String) {
        context.cutSyncSettingsDataStore.edit { prefs ->
            val current = decodeProfiles(prefs[Keys.KEY_PROFILES_JSON])
            val updated = current.map { profile ->
                if (profile.id == keyId && profile.topFiveModels.any { it.id == modelId }) {
                    profile.copy(selectedModelId = modelId)
                } else {
                    profile
                }
            }
            prefs[Keys.KEY_PROFILES_JSON] = json.encodeToString(updated)
        }
    }

    override suspend fun updateTopFiveModelsForKey(keyId: String, topFiveModels: List<OpenRouterModelOption>) {
        val capped = topFiveModels.take(5)
        context.cutSyncSettingsDataStore.edit { prefs ->
            val current = decodeProfiles(prefs[Keys.KEY_PROFILES_JSON])
            val updated = current.map { profile ->
                if (profile.id == keyId) {
                    val keepSelected = if (capped.any { it.id == profile.selectedModelId }) {
                        profile.selectedModelId
                    } else {
                        capped.firstOrNull()?.id ?: profile.selectedModelId
                    }
                    profile.copy(topFiveModels = capped, selectedModelId = keepSelected)
                } else {
                    profile
                }
            }
            prefs[Keys.KEY_PROFILES_JSON] = json.encodeToString(updated)
        }
    }

    override suspend fun removeKey(keyId: String) {
        context.cutSyncSettingsDataStore.edit { prefs ->
            val current = decodeProfiles(prefs[Keys.KEY_PROFILES_JSON])
            val updated = current.filterNot { it.id == keyId }
            prefs[Keys.KEY_PROFILES_JSON] = json.encodeToString(updated)
            if (prefs[Keys.ACTIVE_KEY_ID] == keyId) {
                val nextId = updated.firstOrNull()?.id
                if (nextId != null) {
                    prefs[Keys.ACTIVE_KEY_ID] = nextId
                } else {
                    prefs.remove(Keys.ACTIVE_KEY_ID)
                }
            }
        }
    }

    override suspend fun saveCreatorOnboardingProfile(
        displayName: String,
        niche: String,
        enrollInKin: Boolean,
    ) {
        context.cutSyncSettingsDataStore.edit { prefs ->
            val cleanName = displayName.trim().take(48)
            val cleanNiche = niche.trim().take(60)
            if (cleanName.isNotEmpty()) {
                prefs[Keys.CREATOR_DISPLAY_NAME] = cleanName
            }
            if (cleanNiche.isNotEmpty()) {
                prefs[Keys.PREFERRED_NICHE] = cleanNiche
            }
            if (enrollInKin) {
                prefs[Keys.IS_USER_IN_KIN] = true
            }
            prefs[Keys.HAS_COMPLETED_ONBOARDING] = true
        }
    }

    override fun decryptProfileKey(profile: KinApiKeyProfile): String {
        return try {
            CryptoHelper.decrypt(profile.encryptedKey)
        } catch (_: Exception) {
            ""
        }
    }

    private fun decodeProfiles(raw: String?): List<KinApiKeyProfile> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            json.decodeFromString(raw)
        } catch (_: Exception) {
            emptyList()
        }
    }
}
