package com.example.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.NetworkMonitor
import com.example.data.OpenRouterApiException
import com.example.data.OpenRouterClient
import com.example.data.SettingsStore
import com.example.model.ErrorKind
import com.example.model.KinApiKeyProfile
import com.example.model.KinSettingsState
import com.example.model.OpenRouterModelOption
import com.example.model.RichErrorInfo
import com.example.model.ThemePreference
import com.example.model.UiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val settingsRepository: SettingsStore,
    private val openRouterValidator: suspend (String) -> Result<List<OpenRouterModelOption>> =
        OpenRouterClient::validateAndFetchTopFiveVisionModels,
) : ViewModel() {

    val settingsState: StateFlow<KinSettingsState> = settingsRepository.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = KinSettingsState()
        )

    private val _keyOperationState = MutableStateFlow<UiState<KinApiKeyProfile>>(UiState.Idle)
    val keyOperationState: StateFlow<UiState<KinApiKeyProfile>> = _keyOperationState.asStateFlow()

    private val _refreshingKeyId = MutableStateFlow<String?>(null)
    val refreshingKeyId: StateFlow<String?> = _refreshingKeyId.asStateFlow()

    private val _settingsBanner = MutableStateFlow<String?>(null)
    val settingsBanner: StateFlow<String?> = _settingsBanner.asStateFlow()

    fun setThemePreference(preference: ThemePreference) {
        viewModelScope.launch {
            settingsRepository.setThemePreference(preference)
        }
    }

    fun setUserInKin(inKin: Boolean) {
        viewModelScope.launch {
            settingsRepository.setUserInKin(inKin)
            _settingsBanner.value = if (inKin) {
                "Added to Kin — active OpenRouter key will be used automatically."
            } else {
                "Paused Kin — using built-in Gemini studio."
            }
        }
    }

    fun setAutoUseKinOpenRouter(autoUse: Boolean) {
        viewModelScope.launch {
            settingsRepository.setAutoUseKinOpenRouter(autoUse)
        }
    }

    fun addOpenRouterKey(context: Context, label: String, rawApiKey: String) {
        if (!NetworkMonitor.isOnline(context)) {
            val msg = "No internet connection detected. Connect to validate your OpenRouter key and fetch its top 5 vision models."
            _keyOperationState.value = UiState.Error(
                message = msg,
                richError = RichErrorInfo(message = msg, kind = ErrorKind.NETWORK_OFFLINE)
            )
            return
        }

        viewModelScope.launch {
            _keyOperationState.value = UiState.Streaming("Validating OpenRouter key & curating top 5 vision+text models...")
            try {
                val modelsResult = openRouterValidator(rawApiKey)
                modelsResult.onSuccess { topFive ->
                    val savedProfile = settingsRepository.addKinOpenRouterKey(
                        label = label,
                        rawApiKey = rawApiKey,
                        topFiveModels = topFive
                    )
                    _keyOperationState.value = UiState.Success(savedProfile)
                    _settingsBanner.value = "Kin active with ${savedProfile.topFiveModels.size} curated Vision+Text models."
                }.onFailure { err ->
                    val kind = if (err is OpenRouterApiException && err.statusCode in setOf(401, 402, 403)) {
                        ErrorKind.AUTH_OR_CREDITS
                    } else {
                        ErrorKind.GENERAL
                    }
                    val msg = err.localizedMessage ?: "Failed to validate OpenRouter key."
                    _keyOperationState.value = UiState.Error(
                        message = msg,
                        richError = RichErrorInfo(message = msg, kind = kind)
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Unexpected error validating OpenRouter key."
                _keyOperationState.value = UiState.Error(msg)
            }
        }
    }

    fun selectActiveKey(keyId: String) {
        viewModelScope.launch {
            settingsRepository.selectActiveKey(keyId)
            _settingsBanner.value = "Switched active Kin OpenRouter key."
        }
    }

    fun selectModelForKey(keyId: String, modelId: String) {
        viewModelScope.launch {
            settingsRepository.selectModelForKey(keyId, modelId)
            _settingsBanner.value = "Selected ${modelId.substringAfter('/')} for Analyze & Remix."
        }
    }

    fun refreshTopFiveModels(context: Context, profile: KinApiKeyProfile) {
        if (!NetworkMonitor.isOnline(context)) {
            _settingsBanner.value = "Offline — cannot refresh OpenRouter model list right now."
            return
        }
        val rawKey = settingsRepository.decryptProfileKey(profile)
        if (rawKey.isBlank()) {
            _settingsBanner.value = "Unable to decrypt stored key. Please re-add this OpenRouter key."
            return
        }
        viewModelScope.launch {
            _refreshingKeyId.value = profile.id
            try {
                openRouterValidator(rawKey)
                    .onSuccess { freshTopFive ->
                        settingsRepository.updateTopFiveModelsForKey(profile.id, freshTopFive)
                        _settingsBanner.value = "Refreshed top 5 Vision+Text models for ${profile.label}."
                    }
                    .onFailure { err ->
                        _settingsBanner.value = err.localizedMessage ?: "Could not refresh models."
                    }
            } finally {
                _refreshingKeyId.value = null
            }
        }
    }

    fun removeKey(keyId: String) {
        viewModelScope.launch {
            settingsRepository.removeKey(keyId)
            _settingsBanner.value = "Removed OpenRouter key from local Kin vault."
        }
    }

    fun completeCreatorOnboarding(
        displayName: String,
        niche: String,
        enrollInKin: Boolean,
    ) {
        viewModelScope.launch {
            settingsRepository.saveCreatorOnboardingProfile(
                displayName = displayName,
                niche = niche,
                enrollInKin = enrollInKin
            )
            if (displayName.isNotBlank()) {
                _settingsBanner.value = "Welcome to CutSync, ${displayName.trim()}."
            }
        }
    }

    fun dismissKeyOperationState() {
        _keyOperationState.value = UiState.Idle
    }

    fun dismissSettingsBanner() {
        _settingsBanner.value = null
    }
}
