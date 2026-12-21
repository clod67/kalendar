package com.kalendar.core.attestation

import android.content.Context
import com.google.android.play.core.integrity.IntegrityManagerFactory
import com.google.android.play.core.integrity.StandardIntegrityException
import com.google.android.play.core.integrity.StandardIntegrityManager
import com.google.android.play.core.integrity.StandardIntegrityManager.PrepareIntegrityTokenRequest
import com.google.android.play.core.integrity.StandardIntegrityManager.StandardIntegrityTokenProvider
import com.google.android.play.core.integrity.StandardIntegrityManager.StandardIntegrityTokenRequest
import com.google.android.play.core.integrity.model.StandardIntegrityErrorCode
import kotlinx.coroutines.tasks.await

/**
 * Thin coroutine wrapper around the Play Integrity **Standard** API.
 *
 * Flow:
 * 1. `prepareIntegrityToken` warms a token provider on every cold start (providers expire after
 *    roughly one hour and must be re-prepared).
 * 2. `request` returns an opaque, encrypted token bound to the `requestHash` we pass in. The app
 *    never inspects it: the backend calls
 *    `POST https://playintegrity.googleapis.com/v1/{packageName}:decodeIntegrityToken`
 *    with the token and compares the echoed `requestHash` with the nonce it issued.
 */
class PlayIntegrityClient(
    context: Context,
    private val cloudProjectNumber: Long,
    private val providerTtlMillis: Long = 45 * 60 * 1_000L,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    private val manager: StandardIntegrityManager = IntegrityManagerFactory.createStandard(context)

    private var provider: StandardIntegrityTokenProvider? = null
    private var preparedAtMillis: Long = 0L

    val isConfigured: Boolean get() = cloudProjectNumber > 0L

    suspend fun warmUp(force: Boolean = false) {
        if (!isConfigured) throw IntegrityServiceException(
            reason = DenialReason.INTEGRITY_UNAVAILABLE,
            message = "Play Integrity cloud project number is not configured",
        )
        val current = provider
        val fresh = current != null && nowMillis() - preparedAtMillis < providerTtlMillis
        if (fresh && !force) return

        val request = PrepareIntegrityTokenRequest.builder()
            .setCloudProjectNumber(cloudProjectNumber)
            .build()
        provider = try {
            manager.prepareIntegrityToken(request).await()
        } catch (error: StandardIntegrityException) {
            throw mapException(error, "prepareIntegrityToken failed")
        }
        preparedAtMillis = nowMillis()
    }

    /**
     * @param requestHash base64url(sha256(nonce)) — the Standard API rejects raw hex hashes.
     */
    suspend fun requestToken(requestHash: String, retryOnStaleProvider: Boolean = true): String {
        warmUp()
        val activeProvider = provider ?: throw IntegrityServiceException(
            reason = DenialReason.INTEGRITY_UNAVAILABLE,
            message = "Play Integrity provider was not prepared",
        )
        val request = StandardIntegrityTokenRequest.builder()
            .setRequestHash(requestHash)
            .build()
        return try {
            activeProvider.request(request).await().token()
        } catch (error: StandardIntegrityException) {
            if (retryOnStaleProvider) {
                warmUp(force = true)
                requestToken(requestHash, retryOnStaleProvider = false)
            } else {
                throw mapException(error, "requestIntegrityToken failed")
            }
        } catch (error: Exception) {
            throw IntegrityServiceException(
                reason = DenialReason.INTEGRITY_UNAVAILABLE,
                message = error.message ?: "Play Integrity request failed",
                cause = error,
            )
        }
    }

    private fun mapException(error: StandardIntegrityException, context: String): IntegrityServiceException {
        val reason = when (error.errorCode) {
            StandardIntegrityErrorCode.PLAY_STORE_NOT_FOUND,
            StandardIntegrityErrorCode.PLAY_STORE_VERSION_OUTDATED,
            StandardIntegrityErrorCode.PLAY_SERVICES_VERSION_OUTDATED,
            StandardIntegrityErrorCode.PLAY_SERVICES_NOT_FOUND,
            StandardIntegrityErrorCode.NETWORK_ERROR,
            StandardIntegrityErrorCode.GOOGLE_SERVER_UNAVAILABLE,
            StandardIntegrityErrorCode.TOO_MANY_REQUESTS,
            StandardIntegrityErrorCode.INTEGRITY_TOKEN_PROVIDER_INVALID,
            StandardIntegrityErrorCode.CANNOT_BIND_TO_SERVICE,
            -> DenialReason.INTEGRITY_UNAVAILABLE

            else -> DenialReason.INTEGRITY_UNAVAILABLE
        }
        return IntegrityServiceException(
            reason = reason,
            message = "$context (errorCode=${error.errorCode})",
            cause = error,
        )
    }
}
