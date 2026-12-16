package com.ios26.safari.data.repository

import com.ios26.safari.data.local.BookmarkDao
import com.ios26.safari.domain.model.Bookmark
import com.ios26.safari.domain.repository.BookmarkRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BookmarkRepositoryImpl @Inject constructor(
    private val dao: BookmarkDao,
) : BookmarkRepository {
    override fun all(): Flow<List<Bookmark>> = dao.all()

    override suspend fun add(b: Bookmark) = dao.insert(b)

    override suspend fun delete(id: Long) = dao.delete(id)
}
