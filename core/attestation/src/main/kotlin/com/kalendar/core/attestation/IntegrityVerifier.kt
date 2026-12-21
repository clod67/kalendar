package com.kalendar.core.attestation

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Sends the opaque Play Integrity token to the Kalendar backend, which decodes it with the Google
 * Play Integrity server API and answers with the plain verdicts.
 */
interface IntegrityVerifier {
    suspend fun verify(requestHash: String, token: String): IntegrityEvidence
}

class HttpIntegrityVerifier(
    private val baseUrl: String,
    private val connectTimeoutMillis: Int = 6_000,
    private val readTimeoutMillis: Int = 10_000,
    private val json: Json = Json { ignoreUnknownKeys = true },
) : IntegrityVerifier {

    private val endpoint: String = baseUrl.trimEnd('/') + "/v1/integrity/verify"

    override suspend fun verify(requestHash: String, token: String): IntegrityEvidence {
        if (baseUrl.isBlank()) {
            throw IntegrityServiceException(message = "Integrity backend URL is not configured")
        }
        val body = buildJsonObject {
            put("requestHash", requestHash)
            put("token", token)
        }.toString()

        val (status, payload) = post(body)
        if (status !in 200..299) {
            throw IntegrityServiceException(message = "Backend answered HTTP $status")
        }
        return parse(requestHash, payload)
    }

    internal fun parse(requestHash: String, payload: String): IntegrityEvidence {
        val root = json.parseToJsonElement(payload).jsonObject
        val verdicts = root["deviceRecognitionVerdict"]?.jsonArray
            ?.mapNotNull { runCatching { DeviceVerdict.valueOf(it.jsonPrimitive.content) }.getOrNull() }
            ?.toSet()
            .orEmpty()
        val appVerdict = root["appRecognitionVerdict"]?.jsonPrimitive?.content
            ?.let { runCatching { AppVerdict.valueOf(it) }.getOrNull() }
            ?: AppVerdict.UNEVALUATED
        val licensing = root["accountDetails"]?.jsonObject?.get("appLicensingVerdict")?.jsonPrimitive?.content
            ?.let { runCatching { LicensingVerdict.valueOf(it) }.getOrNull() }
            ?: LicensingVerdict.UNEVALUATED

        return IntegrityEvidence(
            requestHash = requestHash,
            deviceVerdicts = verdicts,
            appVerdict = appVerdict,
            licensingVerdict = licensing,
            evaluatedAtEpochSeconds = root["evaluatedAt"]?.jsonPrimitive?.content?.toLongOrNull()
                ?: (System.currentTimeMillis() / 1000),
            sdkVersion = root["sdkVersion"]?.jsonPrimitive?.content?.toIntOrNull(),
            packageName = root["packageName"]?.jsonPrimitive?.content.orEmpty(),
        )
    }

    private fun post(body: String): Pair<Int, String> {
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = connectTimeoutMillis
            readTimeout = readTimeoutMillis
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
        }
        return try {
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val payload = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            status to payload
        } catch (error: IOException) {
            throw IntegrityServiceException(
                reason = DenialReason.INTEGRITY_UNAVAILABLE,
                message = error.message ?: "Integrity backend request failed",
                cause = error,
            )
        } finally {
            connection.disconnect()
        }
    }
}

/**
 * Local development stand-in: trusts the token shape but no verdicts.
 */
class PermissiveVerifier(
    private val nowEpochSeconds: () -> Long = { System.currentTimeMillis() / 1000 },
) : IntegrityVerifier {
    override suspend fun verify(requestHash: String, token: String): IntegrityEvidence = IntegrityEvidence(
        requestHash = requestHash,
        deviceVerdicts = setOf(DeviceVerdict.MEETS_BASIC_INTEGRITY),
        appVerdict = AppVerdict.UNEVALUATED,
        licensingVerdict = LicensingVerdict.UNEVALUATED,
        evaluatedAtEpochSeconds = nowEpochSeconds(),
    )
}
