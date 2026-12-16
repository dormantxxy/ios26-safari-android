package com.ios26.safari.plugins

import io.ktor.server.auth.Principal
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

/** 鉴权成功后的主体；tokenId 作为云同步数据的归属分区（同 token 多设备共享） */
data class TokenPrincipal(val tokenId: String) : Principal

/**
 * 静态 Token 管理器（契约 §2）。
 * - 用 SHA-256 摘要 + MessageDigest.isEqual 做恒定时间比较，防时序侧信道。
 * - 摘要前 16 位 hex 作为 tokenId，不保存明文。
 */
class TokenManager(tokens: List<String>) {
    private val acceptedDigests: List<ByteArray> = tokens.map { sha256(it) }

    fun isValid(provided: String): Boolean {
        if (provided.isBlank()) return false
        val incoming = sha256(provided)
        // 不短路：对所有已配置 token 都执行一次比较
        var matched = false
        for (expected in acceptedDigests) {
            if (MessageDigest.isEqual(expected, incoming)) matched = true
        }
        return matched
    }

    fun tokenIdOf(provided: String): String = sha256(provided).toHex().take(16)

    private fun sha256(input: String): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(input.toByteArray(StandardCharsets.UTF_8))

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it.toInt() and 0xFF) }
}
