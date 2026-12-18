package com.example.yingshizhuizong.ui.screens.watchlist

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.yingshizhuizong.YingshiApp
import com.example.yingshizhuizong.data.WatchSortOrder
import com.example.yingshizhuizong.data.WatchSorter
import com.example.yingshizhuizong.data.watchedAtFor
import com.example.yingshizhuizong.data.entity.WatchCategory
import com.example.yingshizhuizong.data.entity.WatchItem
import com.example.yingshizhuizong.data.entity.WatchStatus
import com.example.yingshizhuizong.settings.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class WatchlistViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = (application as YingshiApp).repository
    private val settings = SettingsRepository(application)

    private val allItems: StateFlow<List<WatchItem>> = repo.observeWatchItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * 数据库首次读取完成前为 true。
     * 用于区分「还在读」和「真的没有数据」，避免冷启动时先闪一下空列表。
     */
    val isLoading: StateFlow<Boolean> = repo.observeWatchItems()
        .map { false }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    private val selectedCategoryId = MutableStateFlow<WatchCategory?>(null)

    /** 看单内搜索关键词（为空表示不搜索） */
    private val searchQuery = MutableStateFlow("")

    val query: StateFlow<String> = searchQuery.asStateFlow()

    /** 列表里实际出现过的分类，筛选项只展示这些，避免一排空分类 */
    val categories: StateFlow<List<WatchCategory>> = allItems
        .map { items ->
            WatchCategory.entries.filter { category -> items.any { it.category == category } }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val selectedCategory: StateFlow<WatchCategory?> = selectedCategoryId.asStateFlow()

    /** 当前排序方式（持久化到 DataStore） */
    val sortOrder: StateFlow<WatchSortOrder> = settings.watchSortOrderFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WatchSortOrder.RECENT)

    fun setSortOrder(order: WatchSortOrder) {
        viewModelScope.launch { settings.setWatchSortOrder(order) }
    }

    val items: StateFlow<List<WatchItem>> =
        combine(allItems, selectedCategoryId, sortOrder) { items, category, order ->
            val filtered = if (category == null) items else items.filter { it.category == category }
            WatchSorter.sort(filtered, order)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * 应用搜索关键词后的列表（只看单内筛选，不查库）。
     * 匹配片名、原名和备注，大小写不敏感。
     */
    val visibleItems: StateFlow<List<WatchItem>> =
        combine(items, searchQuery) { list, query ->
            val q = query.trim()
            if (q.isEmpty()) {
                list
            } else {
                list.filter { item ->
                    item.title.contains(q, ignoreCase = true) ||
                        item.originalTitle.contains(q, ignoreCase = true) ||
                        item.comment.contains(q, ignoreCase = true)
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setQuery(value: String) {
        searchQuery.value = value
    }

    fun clearQuery() {
        searchQuery.value = ""
    }

    fun selectCategory(category: WatchCategory?) {
        selectedCategoryId.value = category
    }

    private var lastTopItemId: Long? = null

    /**
     * 列表顶部出现新条目时返回 true，用于自动滚回顶部。
     * 这样新添加的影片不会因为 LazyColumn 的滚动锚定而藏在屏幕上方。
     */
    fun shouldScrollToTop(items: List<WatchItem>): Boolean {
        val topId = items.firstOrNull()?.id ?: return false
        val changed = lastTopItemId != null && lastTopItemId != topId
        lastTopItemId = topId
        return changed
    }

    fun setStatus(item: WatchItem, status: WatchStatus) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            repo.saveWatchItem(
                item.copy(
                    status = status,
                    watchedAt = watchedAtFor(status, item.status, item.watchedAt, now),
                    updatedAt = now
                )
            )
        }
    }

    // —— 批量管理 ——

    private val _selectionMode = MutableStateFlow(false)
    val selectionMode: StateFlow<Boolean> = _selectionMode.asStateFlow()

    private val _selectedIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedIds: StateFlow<Set<Long>> = _selectedIds.asStateFlow()

    fun enterSelectionMode() {
        _selectionMode.value = true
        _selectedIds.value = emptySet()
    }

    fun exitSelectionMode() {
        _selectionMode.value = false
        _selectedIds.value = emptySet()
    }

    fun toggleSelection(id: Long) {
        _selectedIds.value = _selectedIds.value.let { ids ->
            if (id in ids) ids - id else ids + id
        }
    }

    /** 全选/取消全选当前列表里的条目 */
    fun toggleSelectAll(ids: List<Long>) {
        val current = _selectedIds.value
        _selectedIds.value = if (current.containsAll(ids)) emptySet() else ids.toSet()
    }

    fun setStatusForSelected(status: WatchStatus) {
        val ids = _selectedIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repo.setStatusForAll(ids, status)
            exitSelectionMode()
        }
    }

    fun setCategoryForSelected(category: WatchCategory) {
        val ids = _selectedIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repo.setCategoryForAll(ids, category)
            exitSelectionMode()
        }
    }

    fun deleteSelected() {
        val ids = _selectedIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repo.deleteAll(ids)
            exitSelectionMode()
        }
    }

    fun delete(item: WatchItem) {
        viewModelScope.launch { repo.deleteWatchItem(item) }
    }

    /** 手动触发：为缺失海报的条目补抓（结果自动刷新到列表） */
    fun refreshPosters() {
        getApplication<YingshiApp>().appScope.launch { repo.enrichAllMissingPosters() }
    }
}