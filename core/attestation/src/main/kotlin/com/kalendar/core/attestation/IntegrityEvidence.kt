package com.kalendar.core.attestation

data class IntegrityEvidence(
    val requestHash: String,
    val deviceVerdicts: Set<DeviceVerdict>,
    val appVerdict: AppVerdict,
    val licensingVerdict: LicensingVerdict,
    val evaluatedAtEpochSeconds: Long,
    val sdkVersion: Int? = null,
    val packageName: String = "",
) {
    fun level(): AttestationLevel = when {
        DeviceVerdict.MEETS_STRONG_INTEGRITY in deviceVerdicts -> AttestationLevel.STRONG
        DeviceVerdict.MEETS_DEVICE_INTEGRITY in deviceVerdicts -> AttestationLevel.DEVICE
        DeviceVerdict.MEETS_BASIC_INTEGRITY in deviceVerdicts -> AttestationLevel.BASIC
        else -> AttestationLevel.NONE
    }
}

enum class DeviceVerdict {
    MEETS_BASIC_INTEGRITY,
    MEETS_DEVICE_INTEGRITY,
    MEETS_STRONG_INTEGRITY,
}

enum class AppVerdict {
    PLAY_RECOGNIZED,
    UNRECOGNIZED_VERSION,
    UNEVALUATED,
}

enum class LicensingVerdict {
    LICENSED,
    UNLICENSED,
    UNEVALUATED,
}

enum class AttestationLevel(val rank: Int, val label: String) {
    NONE(0, "No verdict"),
    BASIC(1, "Basic integrity"),
    DEVICE(2, "Device integrity"),
    STRONG(3, "Strong integrity"),
}

enum class DenialReason(val code: String, val headline: String, val explanation: String) {
    EMULATOR(
        code = "device_emulator",
        headline = "Emulators are not supported",
        explanation = "Kalendar runs on certified physical devices only. The attestation gate found an emulated runtime.",
    ),
    BOOTLOADER_UNLOCKED(
        code = "bootloader_unlocked",
        headline = "Bootloader is unlocked",
        explanation = "This device's bootloader is unlocked, so the OS image cannot be trusted. Re-lock it and try again.",
    ),
    VERIFIED_BOOT_TAMPERED(
        code = "verified_boot_tampered",
        headline = "Verified boot is not green",
        explanation = "Android verified boot reported a non-standard boot state. Restore a stock, signed system image.",
    ),
    ROOT_DETECTED(
        code = "root_detected",
        headline = "Root access detected",
        explanation = "Superuser binaries or root manager artifacts are present. Kalendar refuses to run on rooted devices.",
    ),
    HOOKING_FRAMEWORK(
        code = "hooking_framework",
        headline = "Instrumentation detected",
        explanation = "A hooking framework (Xposed/Frida) is attached to the process.",
    ),
    DEBUGGABLE_BUILD(
        code = "debuggable_build",
        headline = "Signature mismatch",
        explanation = "The build is not a production-signed release.",
    ),
    APP_NOT_PLAY_RECOGNIZED(
        code = "app_unrecognized",
        headline = "App was not installed by Google Play",
        explanation = "Play Integrity did not recognise this binary. Install Kalendar from Google Play.",
    ),
    APP_NOT_LICENSED(
        code = "app_unlicensed",
        headline = "No Play license",
        explanation = "The signed-in account does not own this app on Google Play.",
    ),
    INTEGRITY_LEVEL_TOO_LOW(
        code = "integrity_level_low",
        headline = "Device integrity is too low",
        explanation = "Your workspace requires strong integrity verdicts, which this device did not produce.",
    ),
    INTEGRITY_UNAVAILABLE(
        code = "integrity_unavailable",
        headline = "Verification service unreachable",
        explanation = "Play Integrity could not be reached. Check the connection and retry.",
    ),
    VERDICT_STALE(
        code = "verdict_stale",
        headline = "Verification expired",
        explanation = "The last integrity verdict expired. Retry the check.",
    ),
}

data class AttestationDecision(
    val allowed: Boolean,
    val level: AttestationLevel,
    val reason: DenialReason? = null,
    val details: List<String> = emptyList(),
    val evidence: IntegrityEvidence? = null,
) {
    companion object {
        fun allow(level: AttestationLevel, details: List<String> = emptyList(), evidence: IntegrityEvidence? = null) =
            AttestationDecision(allowed = true, level = level, details = details, evidence = evidence)

        fun deny(reason: DenialReason, details: List<String> = emptyList(), evidence: IntegrityEvidence? = null) =
            AttestationDecision(allowed = false, level = AttestationLevel.NONE, reason = reason, details = details, evidence = evidence)
    }
}
