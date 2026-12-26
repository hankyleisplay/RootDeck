package com.hankyleisplay.rootdeck.domain.model

/**
 * Pure-Kotlin display helpers for the Dashboard status ring and compact backend/mode labels
 * so long versions (e.g. `31.1:MAGISK:R` or `28.1:MAGISK (28100)`) never crowd or clip on
 * narrow phones or wide desktop/WSA windows.
 */
object RootDisplayFormatter {

    private val BACKEND_SUFFIX_REGEX = Regex(":(MAGISKSU|MAGISK(:[A-Za-z0-9._-]+)?|KernelSU|APatch)$", RegexOption.IGNORE_CASE)

    fun targetSweepAngle(accessState: RootAccessState, backend: RootBackend): Float {
        return when (accessState) {
            RootAccessState.GRANTED -> if (backend == RootBackend.INDETERMINATE) 220f else 360f
            RootAccessState.MOCK -> 360f
            RootAccessState.DENIED,
            RootAccessState.TIMED_OUT,
            RootAccessState.MANAGER_GRANT_REQUIRED,
            -> 130f
            RootAccessState.CHECKING,
            RootAccessState.NEEDS_REQUEST,
            RootAccessState.REQUESTING,
            -> 90f
            RootAccessState.NO_ROOT -> 56f
        }
    }

    fun formatCompactVersion(raw: String, maxLength: Int = 14): String {
        val cleaned = raw.trim()
            .substringBefore(" (")
            .substringBefore(" ")
            .replace(BACKEND_SUFFIX_REGEX, "")
            .trim()
        if (cleaned.isEmpty() || cleaned == "—") return ""
        return if (cleaned.length > maxLength) {
            cleaned.take((maxLength - 1).coerceAtLeast(1)) + "…"
        } else {
            cleaned
        }
    }

    fun formatRingSubtitle(
        backend: RootBackend,
        backendVersion: String,
        indeterminateLabel: String,
    ): String {
        if (backend == RootBackend.INDETERMINATE) return indeterminateLabel
        val compact = formatCompactVersion(backendVersion)
        return if (compact.isEmpty()) {
            backend.displayName
        } else {
            "${backend.displayName} · $compact"
        }
    }

    fun formatModeSummary(
        workingModePrefix: String,
        workingMode: String,
        suVersion: String,
        isIndeterminate: Boolean,
        indeterminateLabel: String,
    ): String {
        val compactSu = formatCompactVersion(suVersion)
        return if (isIndeterminate) {
            if (compactSu.isEmpty()) indeterminateLabel else "$indeterminateLabel · su $compactSu"
        } else {
            if (compactSu.isEmpty()) {
                "$workingModePrefix: $workingMode"
            } else {
                "$workingModePrefix: $workingMode · su $compactSu"
            }
        }
    }
}
