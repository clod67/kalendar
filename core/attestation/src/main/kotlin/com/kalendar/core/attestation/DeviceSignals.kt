package com.kalendar.core.attestation

/**
 * Local, offline tamper signals. These are cheap to collect and fail fast, but they are advisory:
 * a determined attacker can spoof them. Play Integrity verdicts remain authoritative.
 */
data class DeviceSignals(
    val bootloaderUnlocked: Boolean = false,
    val verifiedBootState: VerifiedBootState = VerifiedBootState.UNKNOWN,
    val buildTagsTestKeys: Boolean = false,
    val debuggable: Boolean = false,
    val secureBuild: Boolean = true,
    val emulator: Boolean = false,
    val rootIndicators: List<String> = emptyList(),
    val suBinaryPaths: List<String> = emptyList(),
    val hookingFrameworks: List<String> = emptyList(),
    val packageName: String = "",
    val installerPackage: String? = null,
) {
    val hasRootArtifacts: Boolean get() = rootIndicators.isNotEmpty() || suBinaryPaths.isNotEmpty()

    val hasHookingFramework: Boolean get() = hookingFrameworks.isNotEmpty()

    val verifiedBootTampered: Boolean
        get() = verifiedBootState == VerifiedBootState.ORANGE || verifiedBootState == VerifiedBootState.RED

    fun summary(): List<String> = buildList {
        if (bootloaderUnlocked) add("bootloader: unlocked")
        if (verifiedBootState != VerifiedBootState.UNKNOWN) add("verified boot: ${verifiedBootState.name.lowercase()}")
        if (buildTagsTestKeys) add("build tags: test-keys")
        if (debuggable) add("debuggable: true")
        if (!secureBuild) add("ro.secure: 0")
        if (emulator) add("emulator detected")
        rootIndicators.forEach { add("root: $it") }
        suBinaryPaths.forEach { add("su binary: $it") }
        hookingFrameworks.forEach { add("hook: $it") }
    }
}

enum class VerifiedBootState {
    GREEN,
    YELLOW,
    ORANGE,
    RED,
    UNKNOWN,
    ;

    companion object {
        fun parse(raw: String?): VerifiedBootState = when (raw?.lowercase()?.trim()) {
            "green" -> GREEN
            "yellow" -> YELLOW
            "orange" -> ORANGE
            "red" -> RED
            else -> UNKNOWN
        }
    }
}
