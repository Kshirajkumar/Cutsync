package com.example.model

import kotlinx.serialization.Serializable

@Serializable
enum class ThemePreference(val label: String) {
    SYSTEM("System"),
    LIGHT("Daylight"),
    DARK("Studio Dark"),
}

@Serializable
data class OpenRouterModelOption(
    val id: String,
    val displayName: String,
    val provider: String,
    val contextLength: Int = 128_000,
    val supportsVision: Boolean = true,
    val supportsText: Boolean = true,
    val suitabilityNote: String = "Vision + Text",
)

@Serializable
data class KinApiKeyProfile(
    val id: String,
    val label: String,
    val maskedKey: String,
    val encryptedKey: String,
    val topFiveModels: List<OpenRouterModelOption>,
    val selectedModelId: String,
    val addedAtEpochMs: Long = System.currentTimeMillis(),
) {
    val selectedModel: OpenRouterModelOption?
        get() = topFiveModels.firstOrNull { it.id == selectedModelId } ?: topFiveModels.firstOrNull()
}

data class KinSettingsState(
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val isUserInKin: Boolean = false,
    val autoUseKinOpenRouter: Boolean = true,
    val keyProfiles: List<KinApiKeyProfile> = emptyList(),
    val activeKeyId: String? = null,
    val creatorDisplayName: String = "",
    val preferredNiche: String = "",
    val hasCompletedSignUpOnboarding: Boolean = false,
) {
    val activeProfile: KinApiKeyProfile?
        get() = keyProfiles.firstOrNull { it.id == activeKeyId } ?: keyProfiles.firstOrNull()

    val isUsingOpenRouter: Boolean
        get() = isUserInKin && autoUseKinOpenRouter && activeProfile != null
}
