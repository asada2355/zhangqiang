package com.example.yingshizhuizong

import com.example.yingshizhuizong.data.entity.WatchStatus
import com.example.yingshizhuizong.data.watchedAtFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 批量改状态时会复用单个条目的 watchedAtFor 规则，
 * 这里验证批量场景下各种状态组合的结果是否一致。
 */
class BatchStatusTest {

    private val now = 1_700_000_000_000L

    @Test
    fun `batch marking wanted items as watched sets watchedAt`() {
        val result = watchedAtFor(WatchStatus.WATCHED, WatchStatus.WANT, null, now)
        assertEquals(now, result)
    }

    @Test
    fun `batch marking already watched items keeps original watchedAt`() {
        val original = 1_600_000_000_000L
        val result = watchedAtFor(WatchStatus.WATCHED, WatchStatus.WATCHED, original, now)
        assertEquals(original, result)
    }

    @Test
    fun `batch marking watched items back to want clears watchedAt`() {
        val result = watchedAtFor(WatchStatus.WANT, WatchStatus.WATCHED, 1_600_000_000_000L, now)
        assertNull(result)
    }

    @Test
    fun `batch marking watching items as watched records time`() {
        val result = watchedAtFor(WatchStatus.WATCHED, WatchStatus.WATCHING, null, now)
        assertNotNull(result)
        assertEquals(now, result)
    }

    @Test
    fun `batch marking dropped items as watched records time`() {
        val result = watchedAtFor(WatchStatus.WATCHED, WatchStatus.DROPPED, null, now)
        assertEquals(now, result)
    }

    @Test
    fun `batch status change to looking keeps watchedAt null`() {
        val result = watchedAtFor(WatchStatus.WATCHING, WatchStatus.WANT, null, now)
        assertNull(result)
    }
}