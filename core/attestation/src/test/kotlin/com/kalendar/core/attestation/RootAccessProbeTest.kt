package com.kalendar.core.attestation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RootAccessProbeTest {

    private class FakeEnvironment(
        val files: Map<String, Boolean> = emptyMap(),
        val properties: Map<String, String> = emptyMap(),
        val suOutput: String? = null,
    ) : RootEnvironment {
        var suInvocations: Int = 0

        override fun exists(path: String): Boolean = files.containsKey(path)

        override fun isExecutable(path: String): Boolean = files[path] == true

        override fun getProperty(name: String): String? = properties[name]

        override fun runSu(command: String): String? {
            suInvocations++
            return suOutput
        }
    }

    @Test
    fun `clean device reports no root`() {
        val report = RootAccessProbe.probe(FakeEnvironment())
        assertFalse(report.hasRootArtifacts)
        assertFalse(report.hasRootAccess)
        assertTrue(report.details.isEmpty())
    }

    @Test
    fun `granted root is detected from the su command`() {
        val env = FakeEnvironment(
            files = mapOf("/system/xbin/su" to true),
            suOutput = "uid=0(root) gid=0(root) groups=0(root)",
        )
        val report = RootAccessProbe.probe(env)
        assertTrue(report.hasRootArtifacts)
        assertTrue(report.hasRootAccess)
        assertEquals(1, env.suInvocations)
        assertTrue(report.details.any { it.contains("uid=0") })
    }

    @Test
    fun `denied su prompt still reports root artifacts`() {
        val env = FakeEnvironment(files = mapOf("/system/bin/su" to true), suOutput = null)
        val report = RootAccessProbe.probe(env)
        assertTrue(report.hasRootArtifacts)
        assertFalse(report.hasRootAccess)
        assertNull(report.suCommandOutput)
    }

    @Test
    fun `magisk artifacts are reported even without su binary`() {
        val env = FakeEnvironment(files = mapOf("/data/adb/modules" to true))
        val report = RootAccessProbe.probe(env)
        assertTrue(report.hasRootArtifacts)
        assertTrue(report.indicators.any { it.contains("magisk") })
    }

    @Test
    fun `su is not executed when probing is passive`() {
        val env = FakeEnvironment(files = mapOf("/system/xbin/su" to true), suOutput = "uid=0")
        val report = RootAccessProbe.probe(env, executeSu = false)
        assertEquals(0, env.suInvocations)
        assertTrue(report.hasRootArtifacts)
        assertFalse(report.hasRootAccess)
    }

    @Test
    fun `forced su execution asks for root even without artifacts`() {
        val env = FakeEnvironment(suOutput = "uid=0(root)")
        val report = RootAccessProbe.probe(env, forceSuExecution = true)
        assertEquals(1, env.suInvocations)
        assertFalse(report.hasRootArtifacts)
        assertTrue(report.hasRootAccess)
    }

    @Test
    fun `debuggable build properties count as root indicators`() {
        val env = FakeEnvironment(properties = mapOf("ro.debuggable" to "1", "ro.secure" to "0"))
        val report = RootAccessProbe.probe(env)
        assertTrue(report.hasRootArtifacts)
        assertEquals(2, report.indicators.size)
    }

    @Test
    fun `non executable su binaries are ignored`() {
        val env = FakeEnvironment(files = mapOf("/system/xbin/su" to false))
        val report = RootAccessProbe.probe(env)
        assertFalse(report.hasRootArtifacts)
    }

    @Test
    fun `request hashes are stable and hex encoded`() {
        val hash = RequestHashes.sha256Hex("kalendar")
        assertEquals(64, hash.length)
        assertEquals(hash, RequestHashes.sha256Hex("kalendar"))
        assertTrue(hash.all { it in "0123456789abcdef" })
        assertEquals(64, RequestHashes.nonce().length)

        val requestHash = RequestHashes.sha256Base64Url("kalendar")
        assertEquals(43, requestHash.length)
        assertTrue(requestHash.all { it.isLetterOrDigit() || it == '-' || it == '_' })
    }

    @Test
    fun `verified boot states parse from system properties`() {
        assertEquals(VerifiedBootState.GREEN, VerifiedBootState.parse("green"))
        assertEquals(VerifiedBootState.ORANGE, VerifiedBootState.parse("ORANGE"))
        assertEquals(VerifiedBootState.UNKNOWN, VerifiedBootState.parse(null))
        assertEquals(VerifiedBootState.UNKNOWN, VerifiedBootState.parse("weird"))
    }
}
