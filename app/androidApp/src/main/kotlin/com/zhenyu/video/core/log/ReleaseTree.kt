package com.zhenyu.video.core.log

import android.util.Log
import timber.log.Timber
import java.util.regex.Pattern

/**
 * Release 构建 Timber Tree（脱敏日志）。
 *
 * 在 Release 包中种植本 Tree，仅打印 WARN/ERROR 级别日志，
 * 并对敏感信息（密钥、Token、视频地址、个人隐私）做正则脱敏，
 * 避免日志泄露商用机密或用户隐私。
 *
 * 脱敏规则：
 * - Token（Authorization: xxx）→ 替换为 `Authorization: ***`
 * - 签名（X-Sign: xxx）→ 替换为 `X-Sign: ***`
 * - 视频 URL（mp4 / m3u8 / ts / flv / mpd / m4s / key 后缀）→ 替换为掩码
 * - 16 字节十六进制串（疑似密钥/IV）→ 替换为 `***`
 * - 手机号（1xxxxxxxxxx）→ 替换为 `1***`
 *
 * Debug 构建使用 [Timber.DebugTree]，不脱敏。
 *
 * @see com.zhenyu.video.App App 入口种植 Tree
 */
class ReleaseTree : Timber.Tree() {

    /** 敏感 Token 头（Authorization: xxx）。 */
    private val tokenPattern: Pattern = Pattern.compile(
        "(Authorization|X-Sign|X-Token|token)[\"']?\\s*[:=]\\s*[\"']?[A-Za-z0-9._\\-]+",
        Pattern.CASE_INSENSITIVE
    )

    /** 视频/分片 URL（mp4/m3u8/ts/flv/dash 等）。 */
    private val videoUrlPattern: Pattern = Pattern.compile(
        "https?://[^\\s\"']*\\.(mp4|m3u8|ts|flv|mpd|m4s|key)(\\?[^\\s\"']*)?",
        Pattern.CASE_INSENSITIVE
    )

    /** 16/32/64 位十六进制串（疑似 AES 密钥/IV）。 */
    private val hexKeyPattern: Pattern = Pattern.compile(
        "\\b([0-9a-fA-F]{16}|[0-9a-fA-F]{32}|[0-9a-fA-F]{64})\\b"
    )

    /** 中国手机号（1 开头 11 位）。 */
    private val phonePattern: Pattern = Pattern.compile("\\b1[3-9]\\d{9}\\b")

    /**
     * Release 仅打印 WARN 及以上级别，INFO/DEBUG 静默丢弃。
     *
     * @param priority 日志级别（Log.VERBOSE/DEBUG/INFO/WARN/ERROR）
     * @return true=打印，false=丢弃
     */
    override fun isLoggable(tag: String?, priority: Int): Boolean {
        return priority >= Log.WARN
    }

    /**
     * 实际打印日志（已通过 [isLogable] 过滤）。
     *
     * @param priority 日志级别
     * @param tag Tag
     * @param message 原始消息
     * @param t 异常（可空）
     */
    override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
        val masked = maskSensitive(message)
        if (tag != null) {
            Log.println(priority, tag, masked)
        } else {
            Log.println(priority, DEFAULT_TAG, masked)
        }
        t?.let { Log.println(priority, tag ?: DEFAULT_TAG, Log.getStackTraceString(it)) }
    }

    /**
     * 脱敏处理：对消息中的敏感字段做替换。
     *
     * @param input 原始消息
     * @return 脱敏后消息
     */
    private fun maskSensitive(input: String): String {
        var result = input
        result = tokenPattern.matcher(result).replaceAll("$1: ***")
        result = videoUrlPattern.matcher(result).replaceAll("https://***")
        result = hexKeyPattern.matcher(result).replaceAll("***")
        result = phonePattern.matcher(result).replaceAll("1***")
        return result
    }

    /** 默认 Tag（无 Tag 时使用）。 */
    private companion object {
        const val DEFAULT_TAG = "ZyApp"
    }
}
