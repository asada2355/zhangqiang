package com.example.yingshizhuizong

import com.example.yingshizhuizong.data.WatchSortOrder
import com.example.yingshizhuizong.data.WatchSorter
import com.example.yingshizhuizong.data.entity.WatchItem
import org.junit.Assert.assertEquals
import org.junit.Test

class WatchSorterTest {

    private fun item(
        id: Long,
        title: String,
        rating: Float = 0f,
        releaseDate: Long? = null,
        updatedAt: Long = id,
    ) = WatchItem(
        id = id,
        title = title,
        rating = rating,
        releaseDate = releaseDate,
        createdAt = updatedAt,
        updatedAt = updatedAt,
    )

    @Test
    fun `recent sorts by updatedAt descending`() {
        val items = listOf(
            item(1, "A", updatedAt = 100),
            item(2, "B", updatedAt = 300),
            item(3, "C", updatedAt = 200),
        )
        val sorted = WatchSorter.sort(items, WatchSortOrder.RECENT)
        assertEquals(listOf(2L, 3L, 1L), sorted.map { it.id })
    }

    @Test
    fun `release date sorts earliest first and puts missing last`() {
        val items = listOf(
            item(1, "无日期", releaseDate = null),
            item(2, "晚", releaseDate = 3_000L),
            item(3, "早", releaseDate = 1_000L),
        )
        val sorted = WatchSorter.sort(items, WatchSortOrder.RELEASE_DATE)
        assertEquals(listOf(3L, 2L, 1L), sorted.map { it.id })
    }

    @Test
    fun `rating sorts highest first and treats zero as missing`() {
        val items = listOf(
            item(1, "未评分", rating = 0f),
            item(2, "8.5", rating = 8.5f),
            item(3, "9.2", rating = 9.2f),
        )
        val sorted = WatchSorter.sort(items, WatchSortOrder.RATING)
        assertEquals(listOf(3L, 2L, 1L), sorted.map { it.id })
    }

    @Test
    fun `title sorts with Chinese pinyin order`() {
        val items = listOf(
            item(1, "三体"),
            item(2, "阿凡达"),
            item(3, "流浪地球"),
        )
        val sorted = WatchSorter.sort(items, WatchSortOrder.TITLE)
        // 阿(a) < 流(l) < 三(s)
        assertEquals(listOf("阿凡达", "流浪地球", "三体"), sorted.map { it.title })
    }

    @Test
    fun `title with empty string goes last`() {
        val items = listOf(
            item(1, "   "),
            item(2, "阿凡达"),
        )
        val sorted = WatchSorter.sort(items, WatchSortOrder.TITLE)
        assertEquals(listOf(2L, 1L), sorted.map { it.id })
    }

    @Test
    fun `equal rating falls back to most recently updated`() {
        val items = listOf(
            item(1, "旧", rating = 8f, updatedAt = 100),
            item(2, "新", rating = 8f, updatedAt = 500),
        )
        val sorted = WatchSorter.sort(items, WatchSortOrder.RATING)
        assertEquals(listOf(2L, 1L), sorted.map { it.id })
    }

    @Test
    fun `empty list stays empty`() {
        assertEquals(emptyList<WatchItem>(), WatchSorter.sort(emptyList(), WatchSortOrder.RATING))
    }
}