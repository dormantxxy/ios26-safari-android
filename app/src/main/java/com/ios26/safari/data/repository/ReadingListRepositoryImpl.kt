package com.ios26.safari.data.repository

import com.ios26.safari.data.local.ReadingListDao
import com.ios26.safari.domain.model.ReadingListItem
import com.ios26.safari.domain.repository.ReadingListRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 阅读列表仓库：纯本地 Room，无网络分支，localOnly 开关不影响其可用性。
 * 输出顺序由 DAO 的 addedAt DESC 保证，UI 可直接 collect 展示。
 */
@Singleton
class ReadingListRepositoryImpl @Inject constructor(
    private val dao: ReadingListDao,
) : ReadingListRepository {
    override fun all(): Flow<List<ReadingListItem>> = dao.all()

    override suspend fun add(item: ReadingListItem) = dao.insert(item)

    override suspend fun delete(id: Long) = dao.delete(id)
}
