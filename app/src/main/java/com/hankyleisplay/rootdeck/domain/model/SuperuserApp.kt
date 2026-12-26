package com.hankyleisplay.rootdeck.domain.model

import java.util.Locale

enum class SuPolicy {
    ALLOW,
    DENY,
}

enum class AppIconType {
    TERMINAL,
    BACKUP,
    SHIELD,
    FOLDER,
    TUNE,
    SPEED,
    BUG,
    FONT,
    NETWORK,
}

enum class SuperuserNotice {
    NONE,
    KSU_READ_ONLY,
    KSU_UNSUPPORTED,
    APATCH_READ_ONLY,
    BACKEND_INDETERMINATE,
    MAGISK_DB_ERROR,
}

data class SuperuserCapabilities(
    val canModify: Boolean = true,
    val notice: SuperuserNotice = SuperuserNotice.NONE,
    val detailMessage: String? = null,
    val diagnostics: String? = null,
)

data class SuperuserApp(
    val uid: Int,
    val packageName: String,
    val appName: String,
    val policy: SuPolicy,
    val iconType: AppIconType,
    val requestCount: Int,
    val lastActionTimeLabel: String,
    val shellLoggingEnabled: Boolean = true,
)

fun filterSuperuserApps(
    apps: List<SuperuserApp>,
    policyFilter: SuPolicy,
    query: String,
): List<SuperuserApp> {
    val normalizedQuery = query.trim().lowercase(Locale.ROOT)
    return apps.filter { app ->
        val matchesPolicy = app.policy == policyFilter
        val matchesQuery = normalizedQuery.isEmpty() ||
            app.appName.lowercase(Locale.ROOT).contains(normalizedQuery) ||
            app.packageName.lowercase(Locale.ROOT).contains(normalizedQuery) ||
            app.uid.toString().contains(normalizedQuery)
        matchesPolicy && matchesQuery
    }
}
