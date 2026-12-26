package com.hankyleisplay.rootdeck.domain.model

enum class RootBackend(val displayName: String) {
    KERNEL_SU("KernelSU"),
    MAGISK("Magisk"),
    APATCH("APatch"),
    OTHER("su"),
    NONE("None"),
}

enum class RootAccessState {
    CHECKING,
    GRANTED,
    DENIED,
    NO_ROOT,
    MOCK,
}

enum class IntegrityStatus {
    PASSED,
    WARNING,
    FAILED,
}

data class SystemIntegrity(
    val basicIntegrity: Boolean,
    val deviceIntegrity: Boolean,
    val strongIntegrity: Boolean,
    val zygiskActive: Boolean,
    val selinuxEnforcing: Boolean,
    val denyListActive: Boolean,
    val playIntegrityChecked: Boolean = true,
) {
    val passedPlayIntegrityCount: Int
        get() = listOf(basicIntegrity, deviceIntegrity, strongIntegrity).count { it }
}

data class RootStatus(
    val isRooted: Boolean,
    val backend: RootBackend,
    val backendVersion: String,
    val suVersion: String,
    val workingMode: String,
    val lastCheckedEpochMs: Long,
    val accessState: RootAccessState = if (isRooted) RootAccessState.GRANTED else RootAccessState.NO_ROOT,
    val errorMessage: String? = null,
)
