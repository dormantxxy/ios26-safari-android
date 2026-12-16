package com.ios26.safari.service

import com.ios26.safari.plugins.validation
import okhttp3.Dns
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URI
import java.net.URISyntaxException

/** SafeDns 命中禁止 IP 时抛出，ReaderService 统一转成 400 VALIDATION_ERROR */
class SsrfBlockedException(reason: String) : RuntimeException(reason)

/**
 * SSRF 防护（契约 §8.1）：
 * 1) 仅 http/https；2) DNS 解析后拒绝私有/回环/链路本地/保留地址；
 * 3) 逐跳校验 + SafeDns 锁定同一批 IP（防 DNS rebinding）；
 * 4) 超时/体积/并发由 ReaderService 控制；5) 统一返回 400 且不暴露内部细节。
 */
object SsrfGuard {

    /** 校验 URL 合法性并预解析 IP；非法时抛 ApiException(400) */
    fun validateUrl(rawUrl: String): URI {
        val uri = try {
            URI(rawUrl.trim())
        } catch (_: URISyntaxException) {
            throw validation("url 格式非法", mapOf("reason" to "malformed_url"))
        }

        val scheme = uri.scheme?.lowercase()
            ?: throw validation("url 必须包含协议", mapOf("reason" to "missing_scheme"))
        if (scheme != "http" && scheme != "https") {
            throw validation("仅允许 http/https 协议", mapOf("reason" to "invalid_scheme"))
        }

        val rawHost = uri.host ?: throw validation("url 缺少主机名", mapOf("reason" to "missing_host"))
        val host = rawHost.removePrefix("[").removeSuffix("]")
        if (host.isBlank()) throw validation("url 主机名为空", mapOf("reason" to "missing_host"))
        if (uri.userInfo != null) {
            throw validation("url 不允许包含 userinfo", mapOf("reason" to "userinfo_not_allowed"))
        }

        val port = if (uri.port == -1) if (scheme == "https") 443 else 80 else uri.port
        if (port !in 1..65535) throw validation("url 端口非法", mapOf("reason" to "invalid_port"))

        val addresses = try {
            InetAddress.getAllByName(host).toList()
        } catch (_: Exception) {
            throw validation("域名解析失败", mapOf("reason" to "dns_resolve_failed"))
        }
        if (addresses.isEmpty() || addresses.any { isForbidden(it) }) {
            throw validation("目标地址不被允许", mapOf("reason" to "forbidden_ip"))
        }
        return uri
    }

    /** 拒绝回环/私有/链路本地/保留/多播地址，含 IPv4-mapped IPv6 与常见隧道前缀 */
    fun isForbidden(address: InetAddress): Boolean {
        if (address.isLoopbackAddress || address.isLinkLocalAddress ||
            address.isMulticastAddress || address.isAnyLocalAddress
        ) return true

        when (address) {
            is Inet4Address -> {
                val b = address.address.map { it.toInt() and 0xFF }
                if (b.size != 4) return true
                if (b[0] == 0) return true                                        // 0.0.0.0/8
                if (b[0] == 10) return true                                       // 10/8
                if (b[0] == 100 && b[1] in 64..127) return true                   // 100.64/10 CGNAT
                if (b[0] == 127) return true                                      // 127/8
                if (b[0] == 169 && b[1] == 254) return true                       // 169.254/16
                if (b[0] == 172 && b[1] in 16..31) return true                    // 172.16/12
                if (b[0] == 192 && b[1] == 0 && b[2] in 0..2) return true         // 192.0.0/24, TEST-NET-1
                if (b[0] == 192 && b[1] == 88 && b[2] == 99) return true          // 192.88.99/24
                if (b[0] == 192 && b[1] == 168) return true                       // 192.168/16
                if (b[0] == 198 && (b[1] == 18 || b[1] == 19)) return true        // 198.18/15
                if (b[0] == 198 && b[1] == 51 && b[2] == 100) return true         // TEST-NET-2
                if (b[0] == 203 && b[1] == 0 && b[2] == 113) return true          // TEST-NET-3
                if (b[0] >= 240) return true                                      // 240.0.0.0/4 保留
            }
            is Inet6Address -> {
                val b = address.address.map { it.toInt() and 0xFF }
                if (b.size != 16) return true
                if ((b[0] and 0xFE) == 0xFC) return true                          // fc00::/7 ULA
                if (b[0] == 0x20 && b[1] == 0x01 && b[2] == 0x0D && b[3] == 0xB8) return true // 2001:db8/32
                if (b[0] == 0x20 && b[1] == 0x02) return true                     // 2002::/16 6to4
                if (b[0] == 0x20 && b[1] == 0x01 && b[2] == 0x00 && b[3] == 0x00) return true // Teredo
                // IPv4-mapped ::ffff:a.b.c.d → 递归按 IPv4 规则判断
                if (b.take(10).all { it == 0 } && b[10] == 0xFF && b[11] == 0xFF) {
                    val v4Bytes = ByteArray(4) { index -> b[12 + index].toByte() }
                    val v4 = InetAddress.getByAddress(v4Bytes)
                    return isForbidden(v4)
                }
            }
        }
        return false
    }
}

/**
 * 自定义 DNS：OkHttp 连接阶段使用这里返回的 IP，与预校验解析结果一致，
 * 从而阻止"校验一个 IP、连接另一个 IP"的 DNS rebinding。
 */
class SafeDns : Dns {
    override fun lookup(hostname: String): List<InetAddress> {
        val addresses = InetAddress.getAllByName(hostname).toList()
        if (addresses.isEmpty()) throw SsrfBlockedException("DNS 无解析结果")
        if (addresses.any { SsrfGuard.isForbidden(it) }) {
            throw SsrfBlockedException("目标 IP 不在允许范围")
        }
        return addresses
    }
}
