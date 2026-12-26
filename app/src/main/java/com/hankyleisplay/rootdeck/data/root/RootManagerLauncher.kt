package com.hankyleisplay.rootdeck.data.root

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.hankyleisplay.rootdeck.domain.model.RootBackend

data class ManagerLaunchResult(
    val launched: Boolean,
    val usedDeepLink: Boolean = false,
    val errorMessage: String? = null,
)

interface RootManagerLauncher {
    fun launchManager(packageName: String, backend: RootBackend): ManagerLaunchResult
}

data class ManagerDeepLinkTarget(
    val action: String,
    val className: String,
)

/**
 * Verified upstream deep-link targets for Root managers.
 * - KernelSU-Next (`KernelSU-Next/KernelSU-Next` `manager/app/src/main/res/xml/shortcuts.xml`
 *   & `ui/MainActivity.kt`): handles `ACTION_SUPERUSER` directly on `com.rifsxd.ksunext.ui.MainActivity`.
 * - Other managers fall back cleanly to their standard launcher intent.
 */
object RootManagerIntentSpec {
    fun deepLinkTarget(packageName: String): ManagerDeepLinkTarget? = when (packageName) {
        "com.rifsxd.ksunext" -> ManagerDeepLinkTarget(
            action = "ACTION_SUPERUSER",
            className = "com.rifsxd.ksunext.ui.MainActivity",
        )
        else -> null
    }
}

class AndroidRootManagerLauncher(
    context: Context,
) : RootManagerLauncher {

    private val appContext = context.applicationContext
    private val packageManager = appContext.packageManager

    override fun launchManager(packageName: String, backend: RootBackend): ManagerLaunchResult {
        val deepLink = RootManagerIntentSpec.deepLinkTarget(packageName)
        if (deepLink != null) {
            val deepLinkIntent = Intent(deepLink.action).apply {
                component = ComponentName(packageName, deepLink.className)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (packageManager.resolveActivity(deepLinkIntent, 0) != null) {
                val started = runCatching {
                    appContext.startActivity(deepLinkIntent)
                }
                if (started.isSuccess) {
                    return ManagerLaunchResult(launched = true, usedDeepLink = true)
                }
            }
        }

        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
            ?: return ManagerLaunchResult(
                launched = false,
                errorMessage = "無法開啟 ${backend.displayName} 管理器（$packageName）",
            )
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        return try {
            appContext.startActivity(launchIntent)
            ManagerLaunchResult(launched = true, usedDeepLink = false)
        } catch (e: ActivityNotFoundException) {
            ManagerLaunchResult(
                launched = false,
                errorMessage = e.message ?: "找不到可啟動的管理器畫面",
            )
        } catch (e: SecurityException) {
            ManagerLaunchResult(
                launched = false,
                errorMessage = e.message ?: "系統拒絕啟動管理器",
            )
        }
    }
}
