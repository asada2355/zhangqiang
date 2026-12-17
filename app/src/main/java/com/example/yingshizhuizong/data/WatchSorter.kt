package com.example.yingshizhuizong.data

import com.example.yingshizhuizong.data.entity.WatchItem
import java.text.Collator
import java.util.Locale

/** 看单排序方式 */
enum class WatchSortOrder(val label: String) {
    /** 最近添加（按 updatedAt 倒序，默认） */
    RECENT("最近添加"),

    /** 上映日期（近的在前） */
    RELEASE_DATE("上映日期"),

    /** 评分（高的在前） */
    RATING("评分"),

    /** 片名（按拼音） */
    TITLE("片名"),
}

/**
 * 按排序方式给看单排序。
 *
 * 统一的兜底规则：
 * - 排序字段为空（如没上映日期 / 没评分）的条目一律排在最后，不混在有效数据里；
 * - 排序字段相同时，按「最近更新」倒序，保证顺序稳定、不会每次刷新跳动。
 */
object WatchSorter {

    fun sort(items: List<WatchItem>, order: WatchSortOrder): List<WatchItem> = when (order) {
        WatchSortOrder.RECENT -> items.sortedByDescending { it.updatedAt }

        WatchSortOrder.RELEASE_DATE -> sortedWithMissingLast(
            items = items,
            value = { it.releaseDate },
            compareAvailable = compareBy { it },
        )

        WatchSortOrder.RATING -> sortedWithMissingLast(
            items = items,
            value = { if (it.rating > 0f) it.rating else null },
            compareAvailable = compareByDescending { it },
        )

        WatchSortOrder.TITLE -> sortedWithMissingLast(
            items = items,
            value = { it.title.trim().ifEmpty { null } },
            // 中文按拼音排序，避免按 Unicode 码位排的结果看起来随机
            compareAvailable = java.util.Comparator { a, b -> collator.compare(a, b) },
        )
    }

    /** 中文按拼音升序比较 */
    private val collator: Collator = Collator.getInstance(Locale.CHINA).apply {
        strength = Collator.PRIMARY
    }

    /**
     * 通用排序：有值的按 [compareAvailable] 排序，没值的排在最后；
     * 同值时按「最近更新」倒序稳定输出。
     */
    private fun <T : Comparable<T>> sortedWithMissingLast(
        items: List<WatchItem>,
        value: (WatchItem) -> T?,
        compareAvailable: java.util.Comparator<T>,
        comparator: java.util.Comparator<WatchItem> = compareByDescending { it.updatedAt },
    ): List<WatchItem> {
        val (withValue, withoutValue) = items.partition { value(it) != null }
        val sortedValid = withValue.sortedWith { a, b ->
            val result = compareAvailable.compare(value(a)!!, value(b)!!)
            if (result != 0) result else comparator.compare(a, b)
        }
        // 缺失值内部也按最近更新倒序，避免顺序随机
        return sortedValid + withoutValue.sortedByDescending { it.updatedAt }
    }
}