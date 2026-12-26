package com.hankyleisplay.rootdeck.data.root

import android.os.Build
import android.system.Os
import com.hankyleisplay.rootdeck.domain.model.DeviceInfo

interface DeviceInfoProvider {
    fun readDeviceInfo(selinuxMode: String = "Unknown"): DeviceInfo
}

class AndroidDeviceInfoProvider : DeviceInfoProvider {
    override fun readDeviceInfo(selinuxMode: String): DeviceInfo {
        val rawModel = Build.MODEL?.takeIf { it.isNotBlank() } ?: "Android Device"
        val manufacturer = Build.MANUFACTURER?.takeIf { it.isNotBlank() }
        val model = if (manufacturer != null && !rawModel.startsWith(manufacturer, ignoreCase = true)) {
            "$manufacturer $rawModel"
        } else {
            rawModel
        }
        val codename = Build.DEVICE?.takeIf { it.isNotBlank() } ?: "unknown"
        val androidVersion = Build.VERSION.RELEASE?.takeIf { it.isNotBlank() } ?: Build.VERSION.SDK_INT.toString()
        val securityPatch = Build.VERSION.SECURITY_PATCH?.takeIf { it.isNotBlank() } ?: "Unknown"
        val abi = Build.SUPPORTED_ABIS?.firstOrNull()?.takeIf { it.isNotBlank() } ?: "arm64-v8a"
        val kernel = readKernelVersion()

        return DeviceInfo(
            model = model,
            codename = codename,
            androidVersion = androidVersion,
            apiLevel = Build.VERSION.SDK_INT,
            kernelVersion = kernel,
            securityPatch = securityPatch,
            abi = abi,
            selinuxMode = selinuxMode,
        )
    }

    private fun readKernelVersion(): String {
        return runCatching { Os.uname()?.release?.takeIf { it.isNotBlank() } }
            .getOrNull()
            ?: System.getProperty("os.version")?.takeIf { it.isNotBlank() }
            ?: "Unknown"
    }
}
