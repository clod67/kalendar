package com.kalendar.core.attestation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PolicyEvaluatorTest {

    private val now = 1_700_000_000L

    private fun strongEvidence(at: Long = now) = IntegrityEvidence(
        requestHash = RequestHashes.sha256Hex("nonce"),
        deviceVerdicts = setOf(
            DeviceVerdict.MEETS_BASIC_INTEGRITY,
            DeviceVerdict.MEETS_DEVICE_INTEGRITY,
            DeviceVerdict.MEETS_STRONG_INTEGRITY,
        ),
        appVerdict = AppVerdict.PLAY_RECOGNIZED,
        licensingVerdict = LicensingVerdict.LICENSED,
        evaluatedAtEpochSeconds = at,
    )

    private val cleanDevice = DeviceSignals(
        bootloaderUnlocked = false,
        verifiedBootState = VerifiedBootState.GREEN,
        secureBuild = true,
        packageName = "com.kalendar",
        installerPackage = "com.android.vending",
    )

    @Test
    fun `clean device with strong verdict is allowed`() {
        val decision = PolicyEvaluator.evaluate(cleanDevice, strongEvidence(), AttestationPolicy(), now)
        assertTrue(decision.allowed)
        assertEquals(AttestationLevel.STRONG, decision.level)
    }

    @Test
    fun `unlocked bootloader is blocked`() {
        val decision = PolicyEvaluator.evaluate(
            cleanDevice.copy(bootloaderUnlocked = true),
            strongEvidence(),
            AttestationPolicy(),
            now,
        )
        assertFalse(decision.allowed)
        assertEquals(DenialReason.BOOTLOADER_UNLOCKED, decision.reason)
    }

    @Test
    fun `orange verified boot state is blocked`() {
        val decision = PolicyEvaluator.evaluate(
            cleanDevice.copy(verifiedBootState = VerifiedBootState.ORANGE),
            strongEvidence(),
            AttestationPolicy(),
            now,
        )
        assertEquals(DenialReason.VERIFIED_BOOT_TAMPERED, decision.reason)
    }

    @Test
    fun `root artifacts are blocked`() {
        val decision = PolicyEvaluator.evaluate(
            cleanDevice.copy(suBinaryPaths = listOf("/system/xbin/su"), rootIndicators = listOf("magisk artifact")),
            strongEvidence(),
            AttestationPolicy(),
            now,
        )
        assertEquals(DenialReason.ROOT_DETECTED, decision.reason)
    }

    @Test
    fun `emulator is blocked in strict policy only`() {
        val emulator = cleanDevice.copy(emulator = true)
        assertEquals(
            DenialReason.EMULATOR,
            PolicyEvaluator.evaluate(emulator, strongEvidence(), AttestationPolicy(), now).reason,
        )
        assertTrue(
            PolicyEvaluator.evaluate(emulator, strongEvidence(), AttestationPolicy.forBuild(strict = false), now).allowed,
        )
    }

    @Test
    fun `debuggable builds are blocked only by strict policy`() {
        val debug = cleanDevice.copy(debuggable = true, buildTagsTestKeys = true)
        assertEquals(
            DenialReason.DEBUGGABLE_BUILD,
            PolicyEvaluator.evaluate(debug, strongEvidence(), AttestationPolicy(), now).reason,
        )
        assertTrue(PolicyEvaluator.evaluate(debug, null, AttestationPolicy.forBuild(strict = false), now).allowed)
    }

    @Test
    fun `missing evidence fails closed in strict builds and open in debug builds`() {
        assertEquals(
            DenialReason.INTEGRITY_UNAVAILABLE,
            PolicyEvaluator.evaluate(cleanDevice, null, AttestationPolicy(), now).reason,
        )
        val debug = PolicyEvaluator.evaluate(cleanDevice, null, AttestationPolicy.forBuild(strict = false), now)
        assertTrue(debug.allowed)
        assertEquals(AttestationLevel.BASIC, debug.level)
    }

    @Test
    fun `service error is surfaced as a denial reason`() {
        val decision = PolicyEvaluator.evaluate(
            cleanDevice,
            null,
            AttestationPolicy(),
            now,
            serviceError = DenialReason.INTEGRITY_UNAVAILABLE,
        )
        assertEquals(DenialReason.INTEGRITY_UNAVAILABLE, decision.reason)
    }

    @Test
    fun `app must be play recognized and licensed`() {
        val unrecognized = strongEvidence().copy(appVerdict = AppVerdict.UNRECOGNIZED_VERSION)
        assertEquals(
            DenialReason.APP_NOT_PLAY_RECOGNIZED,
            PolicyEvaluator.evaluate(cleanDevice, unrecognized, AttestationPolicy(), now).reason,
        )
        val unlicensed = strongEvidence().copy(licensingVerdict = LicensingVerdict.UNLICENSED)
        assertEquals(
            DenialReason.APP_NOT_LICENSED,
            PolicyEvaluator.evaluate(cleanDevice, unlicensed, AttestationPolicy(), now).reason,
        )
    }

    @Test
    fun `weak device verdict cannot satisfy a strong policy`() {
        val basicOnly = strongEvidence().copy(deviceVerdicts = setOf(DeviceVerdict.MEETS_BASIC_INTEGRITY))
        val decision = PolicyEvaluator.evaluate(cleanDevice, basicOnly, AttestationPolicy(), now)
        assertEquals(DenialReason.INTEGRITY_LEVEL_TOO_LOW, decision.reason)
        assertTrue(decision.details.any { it.contains("required=strong") })

        val relaxed = PolicyEvaluator.evaluate(
            cleanDevice,
            basicOnly,
            AttestationPolicy(requiredLevel = AttestationLevel.BASIC),
            now,
        )
        assertTrue(relaxed.allowed)
        assertEquals(AttestationLevel.BASIC, relaxed.level)
    }

    @Test
    fun `stale verdicts are rejected`() {
        val old = strongEvidence(at = now - 100_000)
        val decision = PolicyEvaluator.evaluate(cleanDevice, old, AttestationPolicy(), now)
        assertEquals(DenialReason.VERDICT_STALE, decision.reason)
    }

    @Test
    fun `policy for release requires strong integrity`() {
        val release = AttestationPolicy.forBuild(strict = true)
        assertEquals(AttestationLevel.STRONG, release.requiredLevel)
        assertTrue(release.enforcePlayIntegrity)
        assertFalse(release.failOpenOnServiceError)
        assertTrue(release.blockUnlockedBootloader)

        val debug = AttestationPolicy.forBuild(strict = false)
        assertTrue(debug.blockUnlockedBootloader)
        assertFalse(debug.enforcePlayIntegrity)
    }

    @Test
    fun `denial reasons carry user facing copy`() {
        DenialReason.entries.forEach { reason ->
            assertTrue(reason.code.isNotBlank())
            assertTrue(reason.headline.isNotBlank())
            assertTrue(reason.explanation.isNotBlank())
        }
    }
}
