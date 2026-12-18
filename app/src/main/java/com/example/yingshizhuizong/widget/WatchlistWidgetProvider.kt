package com.example.yingshizhuizong.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import com.example.yingshizhuizong.MainActivity
import com.example.yingshizhuizong.R
import com.example.yingshizhuizong.data.AppDatabase
import com.example.yingshizhuizong.data.entity.WatchItem
import com.example.yingshizhuizong.data.entity.WatchStatus
import com.example.yingshizhuizong.util.shareLinkFor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

private const val ACTION_MARK_WATCHED = "com.example.yingshizhuizong.widget.ACTION_MARK_WATCHED"
private const val EXTRA_ITEM_ID = "com.example.yingshizhuizong.widget.EXTRA_ITEM_ID"
private const val EXTRA_ITEM_TITLE = "com.example.yingshizhuizong.widget.EXTRA_ITEM_TITLE"

/** 一次显示的条数（候选多于这个数时才会轮换出不同组合） */
private const val WIDGET_LIMIT = 5

/** 轮换用的候选池上限（从这里按批次取） */
private const val WIDGET_POOL_SIZE = 30

/** 桌面小组件：轮换显示即将上映的影片，并支持在桌面标记「看过」 */
class WatchlistWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_MARK_WATCHED -> {
                val itemId = intent.getLongExtra(EXTRA_ITEM_ID, -1L)
                if (itemId <= 0L) return
                val title = intent.getStringExtra(EXTRA_ITEM_TITLE).orEmpty()
                // 先给一个即时的视觉反馈（小组件不支持点击动画，靠标题变化 + 震动告知）
                showImmediateFeedback(context, title)
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val db = AppDatabase.getInstance(context)
                        val item = db.watchItemDao().getById(itemId)
                        if (item != null && item.status != WatchStatus.WATCHED) {
                            val now = System.currentTimeMillis()
                            db.watchItemDao().update(
                                item.copy(
                                    status = WatchStatus.WATCHED,
                                    reminderEnabled = false,
                                    watchedAt = now,
                                    updatedAt = now,
                                )
                            )
                        }
                        refreshAll(context)
                    } catch (_: Throwable) {
                        // 忽略，避免影响桌面
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            AppWidgetManager.ACTION_APPWIDGET_UPDATE -> {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(
                    ComponentName(context, WatchlistWidgetProvider::class.java)
                )
                onUpdate(context, manager, ids)
            }

            else -> super.onReceive(context, intent)
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                render(context, appWidgetManager, appWidgetIds)
            } catch (_: Throwable) {
                // 忽略，避免影响主流程
            } finally {
                pendingResult.finish()
            }
        }
    }

    /**
     * 点击后的即时反馈：把小组件顶部标题临时换成「已标记《片名》」，并震动一下。
     * RemoteViews 不支持 touch feedback 动画，所以靠内容变化让用户知道点中了。
     */
    private fun showImmediateFeedback(context: Context, itemTitle: String) {
        runCatching {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, WatchlistWidgetProvider::class.java)
            )
            val text =
                if (itemTitle.isNotBlank()) "✓ 已标记《$itemTitle》为看过" else "✓ 已标记为看过"
            ids.forEach { id ->
                val views = RemoteViews(context.packageName, R.layout.watchlist_widget)
                views.setTextViewText(R.id.widget_header_title, text)
                manager.updateAppWidget(id, views)
            }
            val vibrator = context.getSystemService(android.os.Vibrator::class.java)
            vibrator?.vibrate(android.os.VibrationEffect.createOneShot(30, 80))
        }
    }

    companion object {

        /** 供 Worker / 其他组件调用：刷新所有小组件实例 */
        fun refreshNow(context: Context) {
            CoroutineScope(Dispatchers.IO).launch {
                runCatching { refreshAll(context) }
            }
        }

        private suspend fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, WatchlistWidgetProvider::class.java)
            )
            if (ids.isEmpty()) return
            render(context, manager, ids)
        }

        /** 读取即将上映的影片，按轮换偏移量取一批并刷新所有实例 */
        private suspend fun render(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val db = AppDatabase.getInstance(context)
            val todayStart = LocalDate.now()
                .atStartOfDay(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
            // 多取一些候选，再按轮换偏移量取一批，实现「多部影片轮换显示」
            val all = db.watchItemDao().getUpcoming(todayStart, WIDGET_POOL_SIZE)
            val batch = WidgetRotation.pickBatch(
                all,
                WidgetRotation.currentOffset(context),
                WIDGET_LIMIT
            )
            for (id in appWidgetIds) {
                appWidgetManager.updateAppWidget(id, buildViews(context, batch))
            }
        }

        private fun buildViews(context: Context, upcoming: List<WatchItem>): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.watchlist_widget)

            val openIntent = PendingIntent.getActivity(
                context, 0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openIntent)
            views.setOnClickPendingIntent(R.id.widget_header, openIntent)

            val container = R.id.widget_items
            views.removeAllViews(container)

            if (upcoming.isEmpty()) {
                val empty = RemoteViews(context.packageName, R.layout.watchlist_widget_item)
                empty.setTextViewText(R.id.widget_item_title, "暂无即将上映的影片")
                empty.setViewVisibility(R.id.widget_item_date, View.GONE)
                empty.setViewVisibility(R.id.widget_item_icon, View.GONE)
                empty.setViewVisibility(R.id.widget_item_action, View.GONE)
                views.addView(container, empty)
            } else {
                val today = LocalDate.now()
                upcoming.forEachIndexed { index, item ->
                    val row = RemoteViews(context.packageName, R.layout.watchlist_widget_item)
                    row.setTextViewText(R.id.widget_item_title, item.title)

                    // 只显示「还有 N 天」这类相对时间
                    val dateText = item.releaseDate?.let { millis ->
                        val date = Instant.ofEpochMilli(millis)
                            .atZone(ZoneId.systemDefault())
                            .toLocalDate()
                        val days = ChronoUnit.DAYS.between(today, date)
                        when {
                            days <= 0L -> "今天上映"
                            days == 1L -> "明天上映"
                            else -> "还有 $days 天"
                        }
                    }.orEmpty()
                    if (dateText.isBlank()) {
                        row.setViewVisibility(R.id.widget_item_date, View.GONE)
                    } else {
                        row.setTextViewText(R.id.widget_item_date, dateText)
                    }

                    // 点这一行 → 直接打开这部影片的详情页
                    val itemIntent = Intent(Intent.ACTION_VIEW).apply {
                        data = Uri.parse(shareLinkFor(item.tmdbId, item.type.name))
                        setClass(context, MainActivity::class.java)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    }
                    val pending = if (item.tmdbId > 0) {
                        PendingIntent.getActivity(
                            context, index + 1, itemIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                    } else {
                        // 没有 TMDB id 就退回打开 App 首页
                        PendingIntent.getActivity(
                            context, index + 1, Intent(context, MainActivity::class.java),
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                    }
                    row.setOnClickPendingIntent(R.id.widget_item_row, pending)

                    // 桌面直接写主 App 数据：标记看过，并关闭该片的上映提醒
                    val markIntent = Intent(context, WatchlistWidgetProvider::class.java).apply {
                        action = ACTION_MARK_WATCHED
                        putExtra(EXTRA_ITEM_ID, item.id)
                        putExtra(EXTRA_ITEM_TITLE, item.title)
                    }
                    val markPending = PendingIntent.getBroadcast(
                        context, 2000 + index, markIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    row.setOnClickPendingIntent(R.id.widget_item_action, markPending)
                    views.addView(container, row)
                }
            }
            return views
        }
    }
}