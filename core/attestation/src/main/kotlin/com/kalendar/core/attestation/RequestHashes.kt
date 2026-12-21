package com.kalendar.core.attestation

import java.security.MessageDigest
import java.security.SecureRandom

object RequestHashes {

    private val random = SecureRandom()

    fun nonce(bytes: Int = 32): String {
        val buffer = ByteArray(bytes)
        random.nextBytes(buffer)
        return buffer.joinToString("") { "%02x".format(it) }
    }

    fun sha256Hex(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    /**
     * Play Integrity Standard API expects the request hash as base64url(sha256(nonce)) without
     * padding; the backend compares it with `requestDetails.requestHash` from the decoded token.
     */
    fun sha256Base64Url(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }
}

class IntegrityServiceException(
    val reason: DenialReason = DenialReason.INTEGRITY_UNAVAILABLE,
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)
