package com.hankyleisplay.rootdeck.data.root

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

data class ResolvedAppMetadata(
    val packageName: String,
    val appName: String,
)

interface AppMetadataResolver {
    fun resolveForUid(uid: Int, fallbackPackage: String? = null): ResolvedAppMetadata
}

class AndroidAppMetadataResolver(
    context: Context,
) : AppMetadataResolver {

    private val packageManager: PackageManager = context.applicationContext.packageManager

    override fun resolveForUid(uid: Int, fallbackPackage: String?): ResolvedAppMetadata {
        val packages = runCatching { packageManager.getPackagesForUid(uid) }.getOrNull()
        val pkgName = packages?.firstOrNull()?.takeIf { it.isNotBlank() }
            ?: fallbackPackage?.takeIf { it.isNotBlank() }
            ?: systemUidName(uid)
            ?: "uid.$uid"

        val appLabel = runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getApplicationInfo(pkgName, PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getApplicationInfo(pkgName, 0)
            }
            packageManager.getApplicationLabel(info).toString()
        }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: fallbackLabel(uid, pkgName)

        return ResolvedAppMetadata(packageName = pkgName, appName = appLabel)
    }

    private fun systemUidName(uid: Int): String? = when (uid) {
        0 -> "root"
        2000 -> "com.android.shell"
        1000 -> "android.uid.system"
        else -> null
    }

    private fun fallbackLabel(uid: Int, pkgName: String): String = when (uid) {
        0 -> "Root (UID 0)"
        2000 -> "ADB Shell"
        1000 -> "Android System"
        else -> pkgName
    }
}
