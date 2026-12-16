package com.ios26.safari.data.repository

import com.ios26.safari.data.local.TabDao
import com.ios26.safari.domain.model.TabEntity
import com.ios26.safari.domain.repository.TabRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TabRepositoryImpl @Inject constructor(
    private val dao: TabDao,
) : TabRepository {
    override fun all(): Flow<List<TabEntity>> = dao.all()

    override suspend fun upsert(t: TabEntity) = dao.upsert(t)

    override suspend fun delete(id: String) = dao.delete(id)
}
