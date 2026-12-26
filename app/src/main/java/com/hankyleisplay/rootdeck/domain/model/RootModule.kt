package com.hankyleisplay.rootdeck.domain.model

import java.util.Locale

enum class ModuleFilter {
    ALL,
    ENABLED,
    DISABLED,
}

enum class ModuleIconType {
    ZYGISK,
    SECURITY,
    FRAMEWORK,
    KEY,
    NETWORK,
    DNS,
    AUDIO,
    SYSTEM,
}

data class OperationResult(
    val success: Boolean,
    val errorMessage: String? = null,
)

data class ModuleInstallResult(
    val success: Boolean,
    val output: String,
    val errorMessage: String? = null,
)

data class RootModule(
    val id: String,
    val name: String,
    val version: String,
    val versionCode: Int,
    val author: String,
    val descriptionZh: String,
    val descriptionEn: String,
    val tags: List<String>,
    val sizeBytes: Long,
    val isEnabled: Boolean,
    val initiallyEnabled: Boolean = isEnabled,
    val iconType: ModuleIconType,
    val isMarkedForRemoval: Boolean = false,
    val initiallyMarkedForRemoval: Boolean = isMarkedForRemoval,
    val isPendingUpdate: Boolean = false,
) {
    val pendingReboot: Boolean
        get() = (isEnabled != initiallyEnabled) ||
            (isMarkedForRemoval != initiallyMarkedForRemoval) ||
            isMarkedForRemoval ||
            isPendingUpdate
}

fun filterModules(
    modules: List<RootModule>,
    query: String,
    filter: ModuleFilter,
): List<RootModule> {
    val normalizedQuery = query.trim().lowercase(Locale.ROOT)
    return modules.filter { module ->
        val matchesFilter = when (filter) {
            ModuleFilter.ALL -> true
            ModuleFilter.ENABLED -> module.isEnabled
            ModuleFilter.DISABLED -> !module.isEnabled
        }
        val matchesQuery = normalizedQuery.isEmpty() ||
            module.name.lowercase(Locale.ROOT).contains(normalizedQuery) ||
            module.author.lowercase(Locale.ROOT).contains(normalizedQuery) ||
            module.id.lowercase(Locale.ROOT).contains(normalizedQuery) ||
            module.descriptionZh.lowercase(Locale.ROOT).contains(normalizedQuery) ||
            module.descriptionEn.lowercase(Locale.ROOT).contains(normalizedQuery) ||
            module.tags.any { tag -> tag.lowercase(Locale.ROOT).contains(normalizedQuery) }
        matchesFilter && matchesQuery
    }
}

fun formatByteSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    return when {
        bytes < 1024L -> "$bytes B"
        bytes < (1024L * 1024L) -> {
            val value = bytes / kb
            if (value >= 100.0) {
                String.format(Locale.US, "%.0f KB", value)
            } else {
                String.format(Locale.US, "%.1f KB", value)
            }
        }
        bytes < (1024L * 1024L * 1024L) -> String.format(Locale.US, "%.1f MB", bytes / mb)
        else -> String.format(Locale.US, "%.2f GB", bytes / gb)
    }
}
