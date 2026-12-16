package com.ios26.safari.data.repository

import com.ios26.safari.data.local.HistoryDao
import com.ios26.safari.domain.model.HistoryEntry
import com.ios26.safari.domain.repository.HistoryRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HistoryRepositoryImpl @Inject constructor(
    private val dao: HistoryDao,
) : HistoryRepository {
    override fun all(): Flow<List<HistoryEntry>> = dao.all()

    override suspend fun add(e: HistoryEntry) = dao.insert(e)

    override suspend fun clear() = dao.clear()
}
