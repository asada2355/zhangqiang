@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.yingshizhuizong.ui.screens.watchlist

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.automirrored.filled.Note
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.yingshizhuizong.data.WatchSortOrder
import com.example.yingshizhuizong.data.entity.WatchCategory
import com.example.yingshizhuizong.data.entity.WatchItem
import com.example.yingshizhuizong.data.entity.WatchStatus
import com.example.yingshizhuizong.data.entity.WatchType
import com.example.yingshizhuizong.ui.components.PosterImage
import com.example.yingshizhuizong.ui.components.color
import com.example.yingshizhuizong.ui.components.label
import com.example.yingshizhuizong.util.formatDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WatchlistScreen(
    onItemClick: (Long) -> Unit,
    onAddClick: () -> Unit,
    onSearchClick: () -> Unit,
    onNotesClick: () -> Unit = {},
) {
    val vm: WatchlistViewModel = viewModel()
    val items by vm.items.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val selectedCategory by vm.selectedCategory.collectAsStateWithLifecycle()
    val selectionMode by vm.selectionMode.collectAsStateWithLifecycle()
    val selectedIds by vm.selectedIds.collectAsStateWithLifecycle()
    val sortOrder by vm.sortOrder.collectAsStateWithLifecycle()
    val isLoading by vm.isLoading.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val searched by vm.visibleItems.collectAsStateWithLifecycle()

    var statusFilter by remember { mutableStateOf<WatchStatus?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showCategoryPicker by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val haptic = LocalHapticFeedback.current
    // 新条目出现在列表顶部时（例如刚添加完返回），自动滚回顶部
    LaunchedEffect(items) {
        if (vm.shouldScrollToTop(items)) {
            listState.scrollToItem(0)
        }
    }

    // 先应用搜索关键词（已在 VM 里算好），再叠加状态筛选
    val filtered =
        if (statusFilter == null) searched else searched.filter { it.status == statusFilter }
    val allSelected = filtered.isNotEmpty() && filtered.all { it.id in selectedIds }

    // 批量模式下按返回键先退出选择（而不是直接退出页面）
    BackHandler(enabled = selectionMode) { vm.exitSelectionMode() }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            if (selectionMode) {
                TopAppBar(
                    title = { Text("已选 ${selectedIds.size} 项") },
                    navigationIcon = {
                        IconButton(onClick = { vm.exitSelectionMode() }) {
                            Icon(Icons.Filled.Close, contentDescription = "退出批量管理")
                        }
                    },
                    actions = {
                        TextButton(onClick = { vm.toggleSelectAll(filtered.map { it.id }) }) {
                            Text(if (allSelected) "取消全选" else "全选")
                        }
                    }
                )
            } else {
                TopAppBar(
                    title = { Text("看单") },
                    actions = {
                        IconButton(onClick = onSearchClick) {
                            Icon(Icons.Filled.Search, contentDescription = "搜索影片")
                        }
                        IconButton(onClick = onNotesClick) {
                            Icon(Icons.AutoMirrored.Filled.Note, contentDescription = "观影笔记")
                        }
                        IconButton(onClick = { vm.refreshPosters() }) {
                            Icon(Icons.Filled.Refresh, contentDescription = "刷新海报")
                        }
                        if (items.isNotEmpty()) {
                            IconButton(onClick = { vm.enterSelectionMode() }) {
                                Icon(Icons.Filled.Checklist, contentDescription = "批量管理")
                            }
                        }
                    }
                )
            }
        },
        bottomBar = {
            if (selectionMode) {
                BatchActionBar(
                    selectedCount = selectedIds.size,
                    onMarkWatched = { vm.setStatusForSelected(WatchStatus.WATCHED) },
                    onMarkWant = { vm.setStatusForSelected(WatchStatus.WANT) },
                    onChangeCategory = { showCategoryPicker = true },
                    onDelete = { showDeleteConfirm = true },
                )
            }
        },
        floatingActionButton = {
            if (!selectionMode) {
                FloatingActionButton(onClick = onAddClick) {
                    Icon(Icons.Filled.Add, contentDescription = "添加")
                }
            }
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            WatchlistSearchBar(
                query = query,
                onQueryChange = vm::setQuery,
                onClear = vm::clearQuery,
            )
            CategoryFilterRow(categories, selectedCategory, vm::selectCategory)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    StatusFilterRow(statusFilter) { statusFilter = it }
                }
                SortMenu(current = sortOrder, onSelect = vm::setSortOrder)
                Spacer(Modifier.width(4.dp))
            }
            if (isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (filtered.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        when {
                            query.isNotBlank() -> "看单里没有找到「${query.trim()}」"
                            statusFilter != null || selectedCategory != null -> "没有符合筛选条件的影片"
                            else -> "暂无影片，点击右下角添加"
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        WatchItemCard(
                            item = item,
                            selectionMode = selectionMode,
                            selected = item.id in selectedIds,
                            onClick = {
                                if (selectionMode) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    vm.toggleSelection(item.id)
                                } else {
                                    onItemClick(item.id)
                                }
                            },
                            onChangeStatus = { vm.setStatus(item, it) },
                            onDelete = { vm.delete(item) }
                        )
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("删除 ${selectedIds.size} 部影片？") },
            text = { Text("这些影片的观影笔记也会一起删除，且无法恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    vm.deleteSelected()
                }) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("取消") }
            },
        )
    }

    if (showCategoryPicker) {
        AlertDialog(
            onDismissRequest = { showCategoryPicker = false },
            title = { Text("移入分类") },
            text = {
                LazyColumn {
                    items(WatchCategory.entries, key = { it.name }) { category ->
                        DropdownMenuItem(
                            text = { Text(category.label) },
                            onClick = {
                                showCategoryPicker = false
                                vm.setCategoryForSelected(category)
                            }
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showCategoryPicker = false }) { Text("取消") }
            },
        )
    }
}

/** 批量模式底部的操作栏 */
@Composable
private fun BatchActionBar(
    selectedCount: Int,
    onMarkWatched: () -> Unit,
    onMarkWant: () -> Unit,
    onChangeCategory: () -> Unit,
    onDelete: () -> Unit,
) {
    val enabled = selectedCount > 0
    Surface(tonalElevation = 3.dp) {
        Row(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BatchAction("标为已看", enabled, onMarkWatched)
            BatchAction("标为想看", enabled, onMarkWant)
            BatchAction("移入分类", enabled, onChangeCategory)
            BatchAction("删除", enabled, onDelete, isDestructive = true)
        }
    }
}

@Composable
private fun BatchAction(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    isDestructive: Boolean = false,
) {
    TextButton(onClick = onClick, enabled = enabled) {
        Text(
            label,
            color = when {
                !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                isDestructive -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.primary
            }
        )
    }
}

/** 看单内搜索框（只过滤当前看单，不查网络） */
@Composable
private fun WatchlistSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        placeholder = { Text("在看单里搜索片名、原名或备注") },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = onClear) {
                    Icon(Icons.Filled.Clear, contentDescription = "清空搜索")
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
    )
}

@Composable
private fun SortMenu(current: WatchSortOrder, onSelect: (WatchSortOrder) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "排序：${current.label}")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            WatchSortOrder.entries.forEach { order ->
                DropdownMenuItem(
                    text = { Text(order.label) },
                    leadingIcon = {
                        if (order == current) {
                            Icon(Icons.Filled.Check, contentDescription = null)
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelect(order)
                    }
                )
            }
        }
    }
}

@Composable
private fun CategoryFilterRow(
    categories: List<WatchCategory>,
    selected: WatchCategory?,
    onSelect: (WatchCategory?) -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 12.dp)
    ) {
        item {
            FilterChip(
                selected = selected == null,
                onClick = { onSelect(null) },
                label = { Text("全部分类") }
            )
        }
        items(categories, key = { it.name }) { category ->
            FilterChip(
                selected = selected == category,
                onClick = { onSelect(category) },
                label = { Text(category.label) }
            )
        }
    }
}

@Composable
private fun StatusFilterRow(
    current: WatchStatus?,
    onSelect: (WatchStatus?) -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
    ) {
        item {
            FilterChip(
                selected = current == null,
                onClick = { onSelect(null) },
                label = { Text("全部状态") }
            )
        }
        items(WatchStatus.entries) { status ->
            FilterChip(
                selected = current == status,
                onClick = { onSelect(status) },
                label = { Text(status.label()) }
            )
        }
    }
}

@Composable
private fun WatchItemCard(
    item: WatchItem,
    selectionMode: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onChangeStatus: (WatchStatus) -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = if (selected) {
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            )
        } else {
            CardDefaults.cardColors()
        }
    ) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectionMode) {
                // 批量模式下用复选图标代替海报，选中状态一目了然
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    Checkbox(checked = selected, onCheckedChange = null)
                }
                Spacer(Modifier.width(4.dp))
            } else {
                PosterImage(
                    item.posterUrl,
                    Modifier.size(width = 48.dp, height = 68.dp)
                )
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    item.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                val meta = buildList {
                    add(item.type.label())
                    add(item.category.label)
                    if (item.type == WatchType.TV_SERIES && item.seasonNumber > 0) {
                        add("S${item.seasonNumber} E${item.episodeNumber}")
                    }
                    item.releaseDate?.let { add(formatDate(it)) }
                    if (item.rating > 0f) add("★ ${item.rating}")
                }.joinToString(" · ")
                if (meta.isNotEmpty()) {
                    Text(
                        meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            StatusBadge(item.status)
            if (!selectionMode) {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "更多")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    WatchStatus.entries.forEach { status ->
                        DropdownMenuItem(
                            text = { Text("设为${status.label()}") },
                            onClick = {
                                menuOpen = false
                                onChangeStatus(status)
                            }
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("删除", color = MaterialTheme.colorScheme.error) },
                        onClick = {
                            menuOpen = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusBadge(status: WatchStatus) {
    Surface(
        shape = RoundedCornerShape(50),
        color = status.color().copy(alpha = 0.15f)
    ) {
        Text(
            status.label(),
            Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            color = status.color(),
            style = MaterialTheme.typography.labelSmall
        )
    }
}
