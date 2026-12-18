package com.example.yingshizhuizong

import com.example.yingshizhuizong.data.entity.WatchItem
import com.example.yingshizhuizong.data.entity.WatchStatus
import com.example.yingshizhuizong.data.stats.WatchStatsCalculator
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/** 统计页「本月 vs 上月」对比 */
class MonthlyCompareTest {

    private val zone = ZoneId.of("Asia/Shanghai")

    private fun millis(year: Int, month: Int, day: Int): Long =
        LocalDate.of(year, month, day).atStartOfDay(zone).toInstant().toEpochMilli()

    private fun watched(id: Long, year: Int, month: Int, day: Int) = WatchItem(
        id = id,
        title = "片$id",
        status = WatchStatus.WATCHED,
        watchedAt = millis(year, month, day),
        updatedAt = millis(year, month, day),
    )

    private val now = millis(2026, 3, 15)

    @Test
    fun `counts this month and last month separately`() {
        val items = listOf(
            watched(1, 2026, 3, 2),
            watched(2, 2026, 3, 10),
            watched(3, 2026, 2, 5),
            watched(4, 2026, 1, 20),   // 上上个月，不计入
        )
        val stats = WatchStatsCalculator.overview(items, now = now, zone = zone)
        assertEquals(2, stats.thisMonthCount)
        assertEquals(1, stats.lastMonthCount)
    }

    @Test
    fun `january compares against december of previous year`() {
        val januaryNow = millis(2026, 1, 10)
        val items = listOf(
            watched(1, 2026, 1, 3),
            watched(2, 2025, 12, 25),
            watched(3, 2025, 12, 1),
            watched(4, 2025, 11, 30),  // 更早，不计入上月
        )
        val stats = WatchStatsCalculator.overview(items, now = januaryNow, zone = zone)
        assertEquals(1, stats.thisMonthCount)
        assertEquals(2, stats.lastMonthCount)
    }

    @Test
    fun `empty month gives zero counts`() {
        val items = listOf(watched(1, 2026, 1, 5))
        val stats = WatchStatsCalculator.overview(items, now = now, zone = zone)
        assertEquals(0, stats.thisMonthCount)
        assertEquals(0, stats.lastMonthCount)
    }

    @Test
    fun `unwatched items never count toward monthly totals`() {
        val items = listOf(
            WatchItem(
                id = 1,
                title = "还没看",
                status = WatchStatus.WANT,
                updatedAt = millis(2026, 3, 5),
            )
        )
        val stats = WatchStatsCalculator.overview(items, now = now, zone = zone)
        assertEquals(0, stats.thisMonthCount)
        assertEquals(0, stats.lastMonthCount)
    }
}