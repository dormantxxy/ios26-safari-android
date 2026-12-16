package com.ios26.safari.data.remote

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Bearer API Token 存储（API_CONTRACT.md §2.3）。
 *
 * 安全约束：
 * - 令牌只存于 DataStore，绝不硬编码进 APK、绝不写日志；
 * - 与 AppSettings 共用同一个 DataStore 文件，但使用独立 key "api_token"；
 * - 内存缓存 + 已加载标志，避免拦截器每次请求都读磁盘（拦截器为同步上下文）。
 *
 * UI 层导入/更新令牌后调用 [set]；AuthInterceptor 通过 [blockingGet] 读取。
 */
@Singleton
class TokenStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    private val cached = AtomicReference<String?>(null)
    @Volatile private var loaded = false

    /** 读取令牌；首次访问时从 DataStore 加载到内存缓存。 */
    suspend fun get(): String? {
        if (loaded) return cached.get()
        val stored = dataStore.data.map { it[TOKEN_KEY]?.takeIf { t -> t.isNotBlank() } }.first()
        cached.set(stored)
        loaded = true
        return stored
    }

    /**
     * 同步读取，供 OkHttp Interceptor 在阻塞上下文使用。
     * 注意：get() 内部首次会触盘，此处用 runBlocking 等待；令牌已缓存时立即返回。
     * 自用单用户场景，网络请求本身运行在 IO 线程，额外阻塞可忽略。
     */
    fun blockingGet(): String? {
        if (!loaded) {
            kotlinx.coroutines.runBlocking { get() }
        }
        return cached.get()
    }

    /** 写入或清除令牌（null / 空白表示清除，用于 401 场景）。 */
    suspend fun set(token: String?) {
        val normalized = token?.takeIf { it.isNotBlank() }?.trim()
        dataStore.edit { prefs ->
            if (normalized == null) prefs.remove(TOKEN_KEY) else prefs[TOKEN_KEY] = normalized
        }
        cached.set(normalized)
        loaded = true
    }

    companion object {
        private val TOKEN_KEY = stringPreferencesKey("api_token")
    }
}
