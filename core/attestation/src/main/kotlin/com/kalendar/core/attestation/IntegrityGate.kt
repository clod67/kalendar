package com.kalendar.core.attestation

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface IntegrityGateState {
    data object Idle : IntegrityGateState

    data object Checking : IntegrityGateState

    data class Allowed(val decision: AttestationDecision) : IntegrityGateState

    data class Blocked(val decision: AttestationDecision) : IntegrityGateState
}

/**
 * Combines the local tamper probe with a Play Integrity attestation. The gate fails closed: any
 * unexpected error becomes [DenialReason.INTEGRITY_UNAVAILABLE] unless the policy opts in to
 * failing open (development builds only).
 */
class IntegrityGate(
    private val policy: AttestationPolicy,
    private val signalsProvider: () -> DeviceSignals,
    private val evidenceProvider: (suspend () -> IntegrityEvidence)? = null,
    private val scope: CoroutineScope,
    private val clock: () -> Long = { System.currentTimeMillis() / 1000 },
) {
    private val _state = MutableStateFlow<IntegrityGateState>(IntegrityGateState.Idle)
    val state: StateFlow<IntegrityGateState> = _state.asStateFlow()

    val currentPolicy: AttestationPolicy get() = policy

    fun verify() {
        if (_state.value == IntegrityGateState.Checking) return
        _state.value = IntegrityGateState.Checking
        scope.launch {
            val signals = withContext(Dispatchers.IO) {
                runCatching { signalsProvider() }.getOrDefault(DeviceSignals())
            }

            var evidence: IntegrityEvidence? = null
            var serviceError: DenialReason? = null
            if (policy.enforcePlayIntegrity) {
                val provider = evidenceProvider
                if (provider == null) {
                    serviceError = DenialReason.INTEGRITY_UNAVAILABLE
                } else {
                    try {
                        evidence = provider()
                    } catch (error: IntegrityServiceException) {
                        serviceError = error.reason
                    } catch (error: Exception) {
                        serviceError = DenialReason.INTEGRITY_UNAVAILABLE
                    }
                }
            }

            val decision = PolicyEvaluator.evaluate(
                signals = signals,
                evidence = evidence,
                policy = policy,
                nowEpochSeconds = clock(),
                serviceError = serviceError,
            )
            _state.value = if (decision.allowed) {
                IntegrityGateState.Allowed(decision)
            } else {
                IntegrityGateState.Blocked(decision)
            }
        }
    }

    fun retry() {
        _state.value = IntegrityGateState.Idle
        verify()
    }
}

/**
 * Requests a token for a fresh nonce and exchanges it for verdicts at the backend.
 */
class PlayIntegrityAttestor(
    private val client: PlayIntegrityClient,
    private val verifier: IntegrityVerifier,
) {
    suspend fun evidence(forcePrepare: Boolean = false): IntegrityEvidence {
        client.warmUp(force = forcePrepare)
        val requestHash = RequestHashes.sha256Base64Url(RequestHashes.nonce())
        val token = client.requestToken(requestHash)
        return verifier.verify(requestHash, token)
    }
}
