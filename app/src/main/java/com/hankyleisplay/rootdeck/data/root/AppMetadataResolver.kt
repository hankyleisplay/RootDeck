package com.hankyleisplay.rootdeck.data.root

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import com.hankyleisplay.rootdeck.domain.model.RootBackend

data class ResolvedAppMetadata(
    val packageName: String,
    val appName: String,
)

data class InstalledPackageInfo(
    val packageName: String,
    val uid: Int,
    val appName: String,
    val isSystemApp: Boolean,
)

data class InstalledRootManager(
    val backend: RootBackend,
    val packageName: String,
    val displayName: String,
)

interface AppMetadataResolver {
    fun resolveForUid(uid: Int, fallbackPackage: String? = null): ResolvedAppMetadata
    fun selfPackageName(): String
    fun selfUid(): Int
    fun getInstalledPackages(): List<InstalledPackageInfo>
    fun detectInstalledRootManagers(): List<InstalledRootManager>
}

class AndroidAppMetadataResolver(
    context: Context,
) : AppMetadataResolver {

    private val appContext = context.applicationContext
    private val packageManager: PackageManager = appContext.packageManager

    override fun selfPackageName(): String = appContext.packageName

    override fun selfUid(): Int = Process.myUid()

    override fun resolveForUid(uid: Int, fallbackPackage: String?): ResolvedAppMetadata {
        val packages = runCatching { packageManager.getPackagesForUid(uid) }.getOrNull()
        val pkgName = packages?.firstOrNull()?.takeIf { it.isNotBlank() }
            ?: fallbackPackage?.takeIf { it.isNotBlank() }
            ?: systemUidName(uid)
            ?: "uid.$uid"

        val appLabel = runCatching {
            val info = getApplicationInfoCompat(pkgName)
            packageManager.getApplicationLabel(info).toString()
        }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: fallbackLabel(uid, pkgName)

        return ResolvedAppMetadata(packageName = pkgName, appName = appLabel)
    }

    override fun getInstalledPackages(): List<InstalledPackageInfo> {
        val apps = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getInstalledApplications(0)
            }
        }.getOrDefault(emptyList())

        return apps.mapNotNull { info ->
            val pkg = info.packageName?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val label = runCatching {
                packageManager.getApplicationLabel(info).toString()
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: pkg
            InstalledPackageInfo(
                packageName = pkg,
                uid = info.uid,
                appName = label,
                isSystemApp = isSystem,
            )
        }
    }

    override fun detectInstalledRootManagers(): List<InstalledRootManager> {
        val found = mutableListOf<InstalledRootManager>()
        KSU_MANAGER_PACKAGES.forEach { pkg ->
            resolveInstalledManager(RootBackend.KERNEL_SU, pkg)?.let(found::add)
        }
        APATCH_MANAGER_PACKAGES.forEach { pkg ->
            resolveInstalledManager(RootBackend.APATCH, pkg)?.let(found::add)
        }
        MAGISK_MANAGER_PACKAGES.forEach { pkg ->
            resolveInstalledManager(RootBackend.MAGISK, pkg)?.let(found::add)
        }
        return found
    }

    private fun resolveInstalledManager(
        backend: RootBackend,
        packageName: String,
    ): InstalledRootManager? {
        val info = runCatching { getApplicationInfoCompat(packageName) }.getOrNull() ?: return null
        val label = runCatching {
            packageManager.getApplicationLabel(info).toString()
        }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: defaultManagerLabel(packageName, backend)
        return InstalledRootManager(
            backend = backend,
            packageName = packageName,
            displayName = label,
        )
    }

    private fun defaultManagerLabel(packageName: String, backend: RootBackend): String = when (packageName) {
        "com.rifsxd.ksunext" -> "KernelSU Next"
        "me.weishu.kernelsu" -> "KernelSU"
        "com.sukisu.ultra", "com.shirkneko.sukisu" -> "SukiSU Ultra"
        "me.bmax.apatch" -> "APatch"
        "com.topjohnwu.magisk" -> "Magisk"
        else -> backend.displayName
    }

    private fun getApplicationInfoCompat(pkgName: String): ApplicationInfo {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getApplicationInfo(pkgName, PackageManager.ApplicationInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            packageManager.getApplicationInfo(pkgName, 0)
        }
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

    companion object {
        val KSU_MANAGER_PACKAGES = listOf(
            "com.rifsxd.ksunext",
            "me.weishu.kernelsu",
            "com.sukisu.ultra",
            "com.shirkneko.sukisu",
        )
        val APATCH_MANAGER_PACKAGES = listOf("me.bmax.apatch")
        val MAGISK_MANAGER_PACKAGES = listOf("com.topjohnwu.magisk")
    }
}
