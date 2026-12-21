package com.kalendar.core.attestation

data class AttestationPolicy(
    val requiredLevel: AttestationLevel = AttestationLevel.STRONG,
    val blockUnlockedBootloader: Boolean = true,
    val blockRoot: Boolean = true,
    val blockEmulator: Boolean = true,
    val blockHookingFrameworks: Boolean = true,
    val blockDebuggableBuild: Boolean = true,
    val requirePlayRecognizedApp: Boolean = true,
    val requireLicensedApp: Boolean = true,
    val enforcePlayIntegrity: Boolean = true,
    val failOpenOnServiceError: Boolean = false,
    val verdictTtlSeconds: Long = 6 * 60 * 60,
) {
    companion object {
        /**
         * Strict builds (release) demand a Google-signed strong integrity verdict and fail closed.
         * Local development builds relax the Play-side requirements but keep the bootloader gate.
         */
        fun forBuild(strict: Boolean): AttestationPolicy =
            if (strict) {
                AttestationPolicy()
            } else {
                AttestationPolicy(
                    requiredLevel = AttestationLevel.BASIC,
                    blockEmulator = false,
                    blockRoot = false,
                    blockDebuggableBuild = false,
                    blockHookingFrameworks = false,
                    requirePlayRecognizedApp = false,
                    requireLicensedApp = false,
                    enforcePlayIntegrity = false,
                    failOpenOnServiceError = true,
                )
            }
    }
}

object PolicyEvaluator {

    fun evaluate(
        signals: DeviceSignals,
        evidence: IntegrityEvidence?,
        policy: AttestationPolicy,
        nowEpochSeconds: Long,
        serviceError: DenialReason? = null,
    ): AttestationDecision {
        localDenial(signals, policy)?.let { return it }

        if (!policy.enforcePlayIntegrity) {
            return AttestationDecision.allow(
                level = AttestationLevel.BASIC,
                details = signals.summary().ifEmpty { listOf("no local tamper signals") },
            )
        }

        if (evidence == null) {
            val reason = serviceError ?: DenialReason.INTEGRITY_UNAVAILABLE
            return if (policy.failOpenOnServiceError) {
                AttestationDecision.allow(
                    level = AttestationLevel.BASIC,
                    details = listOf("integrity service unavailable: ${reason.code}"),
                )
            } else {
                AttestationDecision.deny(reason, details = signals.summary())
            }
        }

        val ageSeconds = nowEpochSeconds - evidence.evaluatedAtEpochSeconds
        if (ageSeconds > policy.verdictTtlSeconds) {
            return AttestationDecision.deny(
                reason = DenialReason.VERDICT_STALE,
                details = listOf("verdict age ${ageSeconds}s exceeds ${policy.verdictTtlSeconds}s"),
                evidence = evidence,
            )
        }

        if (policy.requirePlayRecognizedApp && evidence.appVerdict != AppVerdict.PLAY_RECOGNIZED) {
            return AttestationDecision.deny(
                reason = DenialReason.APP_NOT_PLAY_RECOGNIZED,
                details = listOf("appIntegrity=${evidence.appVerdict.name}"),
                evidence = evidence,
            )
        }

        if (policy.requireLicensedApp && evidence.licensingVerdict == LicensingVerdict.UNLICENSED) {
            return AttestationDecision.deny(
                reason = DenialReason.APP_NOT_LICENSED,
                details = listOf("appLicensingVerdict=UNLICENSED"),
                evidence = evidence,
            )
        }

        val level = evidence.level()
        if (level.rank < policy.requiredLevel.rank) {
            return AttestationDecision.deny(
                reason = DenialReason.INTEGRITY_LEVEL_TOO_LOW,
                details = listOf(
                    "required=${policy.requiredLevel.name.lowercase()}",
                    "received=${level.name.lowercase()}",
                    "deviceVerdicts=${evidence.deviceVerdicts.joinToString { it.name }}",
                ),
                evidence = evidence,
            )
        }

        return AttestationDecision.allow(
            level = level,
            details = signals.summary() + "verdict=${evidence.deviceVerdicts.joinToString { it.name }}",
            evidence = evidence,
        )
    }

    private fun localDenial(signals: DeviceSignals, policy: AttestationPolicy): AttestationDecision? {
        if (policy.blockEmulator && signals.emulator) {
            return AttestationDecision.deny(DenialReason.EMULATOR, details = signals.summary())
        }
        if (policy.blockUnlockedBootloader) {
            if (signals.bootloaderUnlocked) {
                return AttestationDecision.deny(DenialReason.BOOTLOADER_UNLOCKED, details = signals.summary())
            }
            if (signals.verifiedBootTampered) {
                return AttestationDecision.deny(DenialReason.VERIFIED_BOOT_TAMPERED, details = signals.summary())
            }
        }
        if (policy.blockRoot && signals.hasRootArtifacts) {
            return AttestationDecision.deny(DenialReason.ROOT_DETECTED, details = signals.summary())
        }
        if (policy.blockHookingFrameworks && signals.hasHookingFramework) {
            return AttestationDecision.deny(DenialReason.HOOKING_FRAMEWORK, details = signals.summary())
        }
        if (policy.blockDebuggableBuild && (signals.debuggable || signals.buildTagsTestKeys)) {
            return AttestationDecision.deny(DenialReason.DEBUGGABLE_BUILD, details = signals.summary())
        }
        return null
    }
}
