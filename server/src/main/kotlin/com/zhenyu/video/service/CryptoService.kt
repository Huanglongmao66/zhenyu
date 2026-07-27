package com.zhenyu.video.service

import com.zhenyu.video.model.KeyResponse
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.abs

class CryptoService {

    private val secureRandom = SecureRandom()

    private val defaultKey: ByteArray = "zhenyu_video_256".toByteArray().copyOf(16)
    private val defaultIv: ByteArray = "zhenyu_video_iv_".toByteArray().copyOf(16)

    private val signSecret: String = "zhenyu_video_sign_secret_2026"

    private var currentKeyVersion: Int = 1
    private var currentKey: ByteArray = defaultKey
    private var currentIv: ByteArray = defaultIv
    private var lastKeyRefreshTime: Long = System.currentTimeMillis()

    private val keyExpireMs: Long = 24 * 60 * 60 * 1000L

    fun generateKeyResponse(): KeyResponse {
        refreshKeyIfNeeded()
        return KeyResponse(
            key = Base64.getEncoder().encodeToString(currentKey),
            iv = Base64.getEncoder().encodeToString(currentIv),
            expireAt = lastKeyRefreshTime + keyExpireMs,
            version = currentKeyVersion
        )
    }

    fun verifySign(
        method: String,
        path: String,
        timestamp: String,
        body: String?,
        sign: String
    ): Boolean {
        val computedSign = computeSign(method, path, timestamp, body)
        return computedSign.equals(sign, ignoreCase = true)
    }

    fun computeSign(
        method: String,
        path: String,
        timestamp: String,
        body: String?
    ): String {
        val bodyHash = body?.let { sha256(it) } ?: ""
        val rawString = "${method.uppercase()}\n${path}\n${timestamp}\n${bodyHash}"
        return hmacSha256(signSecret, rawString)
    }

    private fun refreshKeyIfNeeded() {
        val now = System.currentTimeMillis()
        if (now - lastKeyRefreshTime > keyExpireMs) {
            currentKey = generateRandomBytes(16)
            currentIv = generateRandomBytes(16)
            currentKeyVersion++
            lastKeyRefreshTime = now
        }
    }

    private fun generateRandomBytes(size: Int): ByteArray {
        val bytes = ByteArray(size)
        secureRandom.nextBytes(bytes)
        return bytes
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(input.toByteArray(Charsets.UTF_8))
        return hash.joinToString("") { "%02x".format(it) }
    }

    private fun hmacSha256(secret: String, data: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        val secretKeySpec = SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256")
        mac.init(secretKeySpec)
        val hash = mac.doFinal(data.toByteArray(Charsets.UTF_8))
        return hash.joinToString("") { "%02x".format(it) }
    }

    fun isTimestampValid(timestamp: String, maxDiffSeconds: Long = 300): Boolean {
        return try {
            val ts = timestamp.toLong()
            val now = System.currentTimeMillis() / 1000
            abs(now - ts) <= maxDiffSeconds
        } catch (e: NumberFormatException) {
            false
        }
    }

    companion object {
        val instance = CryptoService()
    }
}
