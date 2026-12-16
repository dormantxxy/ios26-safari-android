package com.ios26.safari

import com.ios26.safari.config.loadConfig
import com.ios26.safari.plugins.configurePlugins
import com.ios26.safari.routes.configureRouting
import com.ios26.safari.service.Services
import io.ktor.server.application.Application
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty

/**
 * 独立入口：embeddedServer + Netty，端口/ host 来自 application.conf 或 PORT/HOST 环境变量。
 * 也可用 Ktor Gradle 插件的 `run` task（mainClass 见 build.gradle.kts）。
 */
fun main() {
    val config = loadConfig()
    embeddedServer(Netty, port = config.port, host = config.host) {
        module()
    }.start(wait = true)
}

/** Ktor application module：构造服务容器 → 安装插件 → 装配路由 */
fun Application.module() {
    val config = loadConfig()
    val services = Services(config)
    configurePlugins(config, services)
    configureRouting(config, services)
}
