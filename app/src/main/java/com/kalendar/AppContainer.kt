package com.kalendar

import android.content.Context
import com.kalendar.core.attestation.AndroidRootEnvironment
import com.kalendar.core.attestation.AttestationPolicy
import com.kalendar.core.attestation.HttpIntegrityVerifier
import com.kalendar.core.attestation.IntegrityGate
import com.kalendar.core.attestation.LocalIntegrityProbe
import com.kalendar.core.attestation.PlayIntegrityAttestor
import com.kalendar.core.attestation.PlayIntegrityClient
import com.kalendar.core.attestation.RootEnvironment
import com.kalendar.data.KalendarRepository
import com.kalendar.data.RootPromoService
import com.kalendar.data.SeedData
import com.kalendar.data.SnapshotStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File

class AppContainer(context: Context) {

    val applicationContext: Context = context.applicationContext

    val clock: () -> Long = { System.currentTimeMillis() / 1000 }

    val policy: AttestationPolicy = AttestationPolicy.forBuild(BuildConfig.STRICT_INTEGRITY)

    val isStrictBuild: Boolean = BuildConfig.STRICT_INTEGRITY

    val promoEnabled: Boolean = !BuildConfig.STRICT_INTEGRITY

    val rootEnvironment: RootEnvironment = AndroidRootEnvironment()

    val repository: KalendarRepository = KalendarRepository(
        store = SnapshotStore(File(applicationContext.filesDir, "kalendar-state.json")) { SeedData.snapshot() },
        zone = java.time.ZoneId.systemDefault(),
        nowSeconds = clock,
    )

    val rootPromoService: RootPromoService = RootPromoService(rootEnvironment)

    private val gateScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val integrityGate: IntegrityGate = IntegrityGate(
        policy = policy,
        signalsProvider = { LocalIntegrityProbe.collect(applicationContext, rootEnvironment) },
        evidenceProvider = evidenceProvider(),
        scope = gateScope,
        clock = clock,
    )

    private fun evidenceProvider(): (suspend () -> com.kalendar.core.attestation.IntegrityEvidence)? {
        if (BuildConfig.INTEGRITY_BACKEND_URL.isBlank() || BuildConfig.INTEGRITY_CLOUD_PROJECT_NUMBER <= 0L) {
            return null
        }
        val client = PlayIntegrityClient(applicationContext, BuildConfig.INTEGRITY_CLOUD_PROJECT_NUMBER)
        val attestor = PlayIntegrityAttestor(client, HttpIntegrityVerifier(BuildConfig.INTEGRITY_BACKEND_URL))
        return { attestor.evidence() }
    }
}
