package com.hankyleisplay.rootdeck.domain.model

enum class QuickActionType {
    REBOOT,
    SOFT_REBOOT,
    RECOVERY,
    BOOTLOADER,
}

data class QuickActionResult(
    val action: QuickActionType,
    val executedInMockMode: Boolean,
    val timestampEpochMs: Long,
    val success: Boolean = true,
    val errorMessage: String? = null,
)
