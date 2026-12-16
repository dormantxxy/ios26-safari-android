rootProject.name = "safari-backend"

pluginManagement {
    repositories {
        // 插件门户镜像（部分网络环境无法直连 plugins.gradle.org）
        maven { url = uri("https://mirrors.tencent.com/nexus/repository/gradle-plugins/") }
        maven { url = uri("https://maven.aliyun.com/repository/gradle-plugin") }
        gradlePluginPortal()
        mavenCentral()
    }
}
