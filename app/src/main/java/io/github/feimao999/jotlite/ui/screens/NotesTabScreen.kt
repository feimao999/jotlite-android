@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package io.github.feimao999.jotlite.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MergeType
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.feimao999.jotlite.model.FolderSummary
import io.github.feimao999.jotlite.model.NoteListDensity
import io.github.feimao999.jotlite.model.NoteSortOption
import io.github.feimao999.jotlite.model.NoteSummary
import io.github.feimao999.jotlite.model.SearchHit
import io.github.feimao999.jotlite.model.TagSummary
import io.github.feimao999.jotlite.model.TemplateItem
import io.github.feimao999.jotlite.ui.MainUiState
import io.github.feimao999.jotlite.ui.MainViewModel
import io.github.feimao999.jotlite.ui.theme.LocalJotColors
import io.github.feimao999.jotlite.util.TimeFormatters

@Composable
fun NotesTabScreen(
    state: MainUiState,
    viewModel: MainViewModel,
    onSearchChange: (String) -> Unit,
    onAppendFilter: (String) -> Unit,
    onSelectSort: (NoteSortOption) -> Unit,
    onSyncNow: () -> Unit,
    onOpenNote: (String) -> Unit,
    onToggleTodo: (String) -> Unit,
    onCreateNote: (Boolean) -> Unit,
) {
    var showSortMenu by remember { mutableStateOf(false) }
    var showFilterChips by remember { mutableStateOf(false) }
    var showNotebookFilterPicker by remember { mutableStateOf(false) }
    var showTagFilterPicker by remember { mutableStateOf(false) }
    var showSaveSearchDialog by remember { mutableStateOf(false) }
    var showTemplateSheet by remember { mutableStateOf(false) }
    var fabExpanded by remember { mutableStateOf(false) }

    // Batch operation dialogs
    var showBatchMoveSheet by remember { mutableStateOf(false) }
    var showBatchTagDialog by remember { mutableStateOf<Boolean?>(null) } // false = add, true = remove
    var showBatchMergeDialog by remember { mutableStateOf(false) }
    var showBatchTrashConfirm by remember { mutableStateOf(false) }

    val inMultiSelect = state.selectedNoteIds.isNotEmpty()
    val displayedNotes = if (state.showConflictsOnly) state.conflictNotes else state.allNotes
    val inSearch = state.searchQuery.isNotBlank() && !state.showConflictsOnly
    val isCustomOrder = state.mobilePrefs.noteSort == NoteSortOption.CUSTOM_ORDER

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (inMultiSelect) {
                // Multi-select Batch Action TopAppBar (Desktop Batch Pane Parity)
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = { viewModel.clearNoteSelection() }) {
                            Icon(Icons.Default.Close, contentDescription = "退出多选")
                        }
                    },
                    title = {
                        Text(
                            text = "已选 ${state.selectedNoteIds.size} 篇",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    },
                    actions = {
                        IconButton(onClick = {
                            val allIds = if (inSearch) {
                                state.searchHits.map { it.noteId }
                            } else {
                                displayedNotes.map { it.id }
                            }
                            viewModel.selectAllNotes(allIds)
                        }) {
                            Icon(Icons.Default.SelectAll, contentDescription = "全选")
                        }
                        IconButton(onClick = { showBatchMoveSheet = true }) {
                            Icon(Icons.Default.DriveFileMove, contentDescription = "批量移动笔记本")
                        }
                        IconButton(onClick = { showBatchTagDialog = false }) {
                            Icon(Icons.Default.Label, contentDescription = "批量标签")
                        }
                        if (state.selectedNoteIds.size >= 2) {
                            IconButton(onClick = { showBatchMergeDialog = true }) {
                                Icon(Icons.AutoMirrored.Filled.MergeType, contentDescription = "合并所选笔记")
                            }
                        }
                        IconButton(onClick = { showBatchTrashConfirm = true }) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "批量删除",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    },
                )
            } else {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (state.showConflictsOnly) "冲突笔记" else "全部笔记",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (state.settings.showNoteCounts) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${displayedNotes.size}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                    actions = {
                        // Sync status icon / button (tap while syncing to cancel!)
                        IconButton(
                            onClick = {
                                if (state.isSyncing) viewModel.cancelSyncNow() else onSyncNow()
                            },
                        ) {
                            if (state.isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                )
                            } else if (state.lastSyncError != null) {
                                Icon(
                                    imageVector = Icons.Default.CloudOff,
                                    contentDescription = "同步出错",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Sync,
                                    contentDescription = "立即同步",
                                )
                            }
                        }

                        // Sort & List Density menu
                        Box {
                            IconButton(onClick = { showSortMenu = true }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Sort,
                                    contentDescription = "排序与视图",
                                )
                            }
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false },
                            ) {
                                Text(
                                    text = "列表显示密度",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                                )
                                NoteListDensity.entries.forEach { density ->
                                    val selected = state.mobilePrefs.noteListDensity == density
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = density.label,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            )
                                        },
                                        onClick = {
                                            showSortMenu = false
                                            viewModel.setNoteListDensity(density)
                                        },
                                    )
                                }
                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                Text(
                                    text = "笔记排序方式",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                                )
                                NoteSortOption.entries.forEach { opt ->
                                    val selected = state.mobilePrefs.noteSort == opt
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = opt.label,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                            )
                                        },
                                        onClick = {
                                            showSortMenu = false
                                            onSelectSort(opt)
                                        },
                                    )
                                }
                            }
                        }
                    },
                )
            }

            // Conflict Warning Banner (Desktop Parity)
            if (state.conflictNotes.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clickable { viewModel.setShowConflictsOnly(!state.showConflictsOnly) },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (state.showConflictsOnly) {
                                "正在仅显示 ${state.conflictNotes.size} 篇同步冲突副本（点击返回全部笔记）"
                            } else {
                                "检测到 ${state.conflictNotes.size} 篇同步冲突副本，点击筛选并解决"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Search bar + filter capsule toggle
            if (!state.showConflictsOnly) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = onSearchChange,
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        placeholder = { Text("搜索笔记或使用筛选...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (state.searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { showSaveSearchDialog = true }) {
                                        Icon(
                                            imageVector = Icons.Default.BookmarkAdd,
                                            contentDescription = "保存此搜索",
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    IconButton(onClick = { onSearchChange("") }) {
                                        Icon(Icons.Default.Clear, contentDescription = "清空搜索")
                                    }
                                }
                                IconButton(onClick = { showFilterChips = !showFilterChips }) {
                                    Icon(
                                        imageVector = Icons.Default.FilterList,
                                        contentDescription = "搜索筛选器",
                                        tint = if (showFilterChips) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                        ),
                    )
                }

                // Saved Searches Row (shared with Windows Desktop!)
                if (state.settings.savedSearches.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bookmarks,
                            contentDescription = "常用搜索",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        state.settings.savedSearches.forEach { saved ->
                            val active = state.searchQuery.trim() == saved.query.trim()
                            InputChip(
                                selected = active,
                                onClick = { onSearchChange(if (active) "" else saved.query) },
                                label = { Text(saved.name) },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "删除常用搜索",
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clickable { viewModel.deleteSavedSearch(saved.query) },
                                    )
                                },
                            )
                        }
                    }
                }

                // Interactive Search Filter Capsules (full Desktop filter syntax parity)
                AnimatedVisibility(visible = showFilterChips || state.searchQuery.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AssistChip(
                            onClick = { showNotebookFilterPicker = true },
                            label = { Text("按笔记本") },
                            leadingIcon = { Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        )
                        if (state.tags.isNotEmpty()) {
                            AssistChip(
                                onClick = { showTagFilterPicker = true },
                                label = { Text("按标签") },
                                leadingIcon = { Icon(Icons.Default.Label, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            )
                        }
                        FilterChip(
                            selected = state.searchQuery.contains("-tag:*"),
                            onClick = { onAppendFilter("-tag:*") },
                            label = { Text("无标签") },
                        )
                        FilterChip(
                            selected = state.searchQuery.contains("type:todo"),
                            onClick = { onAppendFilter("type:todo") },
                            label = { Text("仅待办") },
                        )
                        FilterChip(
                            selected = state.searchQuery.contains("iscompleted:0"),
                            onClick = { onAppendFilter("iscompleted:0") },
                            label = { Text("未完成") },
                        )
                        FilterChip(
                            selected = state.searchQuery.contains("has:image"),
                            onClick = { onAppendFilter("has:image") },
                            label = { Text("含图片") },
                        )
                        FilterChip(
                            selected = state.searchQuery.contains("has:attachment"),
                            onClick = { onAppendFilter("has:attachment") },
                            label = { Text("含附件") },
                        )
                        FilterChip(
                            selected = state.searchQuery.contains("updated:7d"),
                            onClick = { onAppendFilter("updated:7d") },
                            label = { Text("近7天更新") },
                        )
                        FilterChip(
                            selected = state.searchQuery.contains("created:30d"),
                            onClick = { onAppendFilter("created:30d") },
                            label = { Text("近30天新建") },
                        )
                    }
                }
            }

            PullToRefreshBox(
                isRefreshing = state.isSyncing,
                onRefresh = onSyncNow,
                modifier = Modifier.fillMaxSize(),
            ) {
                if (inSearch) {
                    if (state.searchHits.isEmpty() && !state.isSearching) {
                        EmptyPlaceholder("未找到匹配的笔记")
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 96.dp, top = 4.dp),
                        ) {
                            items(state.searchHits, key = { it.noteId }) { hit ->
                                val isSelected = state.selectedNoteIds.contains(hit.noteId)
                                SearchHitRow(
                                    hit = hit,
                                    folderPath = hit.parentId?.let { state.folderPaths[it] },
                                    showSnippet = state.mobilePrefs.noteListDensity == NoteListDensity.DETAILED || hit.snippet.isNotBlank(),
                                    inMultiSelect = inMultiSelect,
                                    isSelected = isSelected,
                                    onClick = {
                                        if (inMultiSelect) viewModel.toggleNoteSelection(hit.noteId) else onOpenNote(hit.noteId)
                                    },
                                    onLongClick = { viewModel.toggleNoteSelection(hit.noteId) },
                                    onToggleTodo = { onToggleTodo(hit.noteId) },
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                        }
                    }
                } else {
                    if (displayedNotes.isEmpty()) {
                        EmptyPlaceholder(
                            if (state.showConflictsOnly) {
                                "没有需要处理的冲突笔记"
                            } else {
                                "暂无笔记，点击右下角 + 新建，或在“设置”中连接同步服务器 / 导入 .jex"
                            },
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 96.dp, top = 4.dp),
                        ) {
                            items(displayedNotes, key = { it.id }) { item ->
                                val isSelected = state.selectedNoteIds.contains(item.id)
                                NoteSummaryCompactRow(
                                    item = item,
                                    folderPath = item.parentId?.let { state.folderPaths[it] },
                                    detailed = state.mobilePrefs.noteListDensity == NoteListDensity.DETAILED,
                                    inMultiSelect = inMultiSelect,
                                    isSelected = isSelected,
                                    showCustomReorder = isCustomOrder && !inMultiSelect,
                                    onClick = {
                                        if (inMultiSelect) viewModel.toggleNoteSelection(item.id) else onOpenNote(item.id)
                                    },
                                    onLongClick = { viewModel.toggleNoteSelection(item.id) },
                                    onToggleTodo = { onToggleTodo(item.id) },
                                    onTogglePin = { viewModel.togglePinNote(item.id) },
                                    onMoveOrderUp = { viewModel.moveNoteCustomOrder(displayedNotes, item.id, -1) },
                                    onMoveOrderDown = { viewModel.moveNoteCustomOrder(displayedNotes, item.id, +1) },
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            }
        }

        // Expandable FAB (+ 新建笔记 / + 新建待办 / + 从模板新建)
        if (!inMultiSelect) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AnimatedVisibility(visible = fabExpanded) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            tonalElevation = 4.dp,
                            shadowElevation = 4.dp,
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            modifier = Modifier.clickable {
                                fabExpanded = false
                                showTemplateSheet = true
                            },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("从模板新建 (${state.templates.size})", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            tonalElevation = 4.dp,
                            shadowElevation = 4.dp,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.clickable {
                                fabExpanded = false
                                onCreateNote(true)
                            },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Default.CheckBoxOutlineBlank, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("新建待办", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            tonalElevation = 4.dp,
                            shadowElevation = 4.dp,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.clickable {
                                fabExpanded = false
                                onCreateNote(false)
                            },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("新建笔记", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SmallFloatingActionButton(
                        onClick = { fabExpanded = !fabExpanded },
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "更多新建选项",
                        )
                    }
                    ExtendedFloatingActionButton(
                        onClick = {
                            fabExpanded = false
                            onCreateNote(false)
                        },
                        icon = { Icon(Icons.Default.Add, contentDescription = null) },
                        text = { Text("新建笔记") },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }
        }
    }

    if (showNotebookFilterPicker) {
        NotebookFilterSheet(
            folders = state.folders,
            folderPaths = state.folderPaths,
            onDismiss = { showNotebookFilterPicker = false },
            onPick = { folder ->
                showNotebookFilterPicker = false
                val quoted = if (folder.title.contains(' ')) "\"${folder.title}\"" else folder.title
                onAppendFilter("notebook:$quoted")
            },
        )
    }

    if (showTagFilterPicker) {
        TagFilterSheet(
            tags = state.tags,
            onDismiss = { showTagFilterPicker = false },
            onPick = { tag ->
                showTagFilterPicker = false
                val quoted = if (tag.title.contains(' ')) "\"${tag.title}\"" else tag.title
                onAppendFilter("tag:$quoted")
            },
        )
    }

    if (showSaveSearchDialog) {
        var nameInput by remember { mutableStateOf(state.searchQuery.trim()) }
        AlertDialog(
            onDismissRequest = { showSaveSearchDialog = false },
            title = { Text("保存为常用搜索") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "查询条件：${state.searchQuery.trim()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("显示名称") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.saveCurrentSearchQuery(nameInput)
                        showSaveSearchDialog = false
                    },
                ) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveSearchDialog = false }) { Text("取消") }
            },
        )
    }

    if (showTemplateSheet) {
        TemplatePickerSheet(
            templates = state.templates,
            onDismiss = { showTemplateSheet = false },
            onCreateFromTemplate = { tpl, asTodo ->
                showTemplateSheet = false
                viewModel.createNewFromTemplate(tpl, isTodo = asTodo)
            },
            onDeleteTemplate = { tpl ->
                viewModel.deleteTemplate(tpl)
            },
        )
    }

    if (showBatchMoveSheet) {
        NotebookFilterSheet(
            title = "批量移动 ${state.selectedNoteIds.size} 篇笔记到笔记本",
            folders = state.folders,
            folderPaths = state.folderPaths,
            onDismiss = { showBatchMoveSheet = false },
            onPick = { folder ->
                showBatchMoveSheet = false
                viewModel.batchMoveSelectedNotes(folder.id)
            },
        )
    }

    showBatchTagDialog?.let { initialRemove ->
        var removeMode by remember { mutableStateOf(initialRemove) }
        var tagInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBatchTagDialog = null },
            title = { Text("批量管理标签（${state.selectedNoteIds.size} 篇）") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !removeMode,
                            onClick = { removeMode = false },
                            label = { Text("添加标签") },
                        )
                        FilterChip(
                            selected = removeMode,
                            onClick = { removeMode = true },
                            label = { Text("移除标签") },
                        )
                    }
                    OutlinedTextField(
                        value = tagInput,
                        onValueChange = { tagInput = it },
                        label = { Text("标签名称") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (state.tags.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            state.tags.take(15).forEach { t ->
                                AssistChip(
                                    onClick = {
                                        viewModel.batchTagSelectedNotes(t.title, remove = removeMode)
                                        showBatchTagDialog = null
                                    },
                                    label = { Text(t.title) },
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (tagInput.isNotBlank()) {
                            viewModel.batchTagSelectedNotes(tagInput, remove = removeMode)
                            showBatchTagDialog = null
                        }
                    },
                ) { Text(if (removeMode) "批量移除" else "批量添加") }
            },
            dismissButton = {
                TextButton(onClick = { showBatchTagDialog = null }) { Text("取消") }
            },
        )
    }

    if (showBatchMergeDialog) {
        var mergeTitle by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBatchMergeDialog = false },
            title = { Text("合并 ${state.selectedNoteIds.size} 篇笔记") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "所选笔记的正文与标签将合并为一篇新笔记，原笔记移入回收站。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = mergeTitle,
                        onValueChange = { mergeTitle = it },
                        label = { Text("合并后新标题（留空使用第一篇标题）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showBatchMergeDialog = false
                        viewModel.batchMergeSelectedNotes(mergeTitle)
                    },
                ) { Text("合并") }
            },
            dismissButton = {
                TextButton(onClick = { showBatchMergeDialog = false }) { Text("取消") }
            },
        )
    }

    if (showBatchTrashConfirm) {
        AlertDialog(
            onDismissRequest = { showBatchTrashConfirm = false },
            title = { Text("批量移入回收站") },
            text = { Text("确定将所选的 ${state.selectedNoteIds.size} 篇笔记移入回收站吗？") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showBatchTrashConfirm = false
                        viewModel.batchTrashSelectedNotes()
                    },
                ) { Text("移入回收站", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showBatchTrashConfirm = false }) { Text("取消") }
            },
        )
    }
}

@Composable
fun NoteSummaryCompactRow(
    item: NoteSummary,
    folderPath: String?,
    onClick: () -> Unit,
    onToggleTodo: () -> Unit,
    detailed: Boolean = false,
    inMultiSelect: Boolean = false,
    isSelected: Boolean = false,
    showCustomReorder: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onTogglePin: (() -> Unit)? = null,
    onMoveOrderUp: (() -> Unit)? = null,
    onMoveOrderDown: (() -> Unit)? = null,
) {
    val isCompleted = item.isTodo && item.todoCompleted != null && item.todoCompleted > 0L
    val rowBg = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (inMultiSelect) {
            Icon(
                imageVector = if (isSelected) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                contentDescription = "选择笔记",
                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(end = 10.dp)
                    .size(22.dp),
            )
        } else if (item.isTodo) {
            IconButton(
                onClick = onToggleTodo,
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    imageVector = if (isCompleted) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                    contentDescription = "切换完成状态",
                    tint = if (isCompleted) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(21.dp),
                )
            }
            Spacer(Modifier.width(6.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (item.isPinned) {
                    Icon(
                        imageVector = Icons.Default.PushPin,
                        contentDescription = "已置顶",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(end = 5.dp)
                            .size(15.dp),
                    )
                }
                if (item.isConflict) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.padding(end = 6.dp),
                    ) {
                        Text(
                            text = "冲突",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                }
                Text(
                    text = item.title.ifBlank { "无标题" },
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (item.isPinned) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                    color = if (isCompleted) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.weight(1f),
                )
            }

            if (detailed && item.excerpt.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = item.excerpt,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.height(3.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!folderPath.isNullOrBlank()) {
                    Text(
                        text = folderPath,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
                Text(
                    text = TimeFormatters.formatCompact(item.userUpdatedTime),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (showCustomReorder) {
            Row {
                IconButton(onClick = { onMoveOrderUp?.invoke() }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.ArrowUpward, contentDescription = "上移", modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = { onMoveOrderDown?.invoke() }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.ArrowDownward, contentDescription = "下移", modifier = Modifier.size(16.dp))
                }
            }
        } else if (!inMultiSelect && onTogglePin != null && item.isPinned) {
            IconButton(onClick = onTogglePin, modifier = Modifier.size(30.dp)) {
                Icon(
                    imageVector = Icons.Default.PushPin,
                    contentDescription = "取消置顶",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun SearchHitRow(
    hit: SearchHit,
    folderPath: String?,
    showSnippet: Boolean,
    inMultiSelect: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleTodo: () -> Unit,
) {
    val extraColors = LocalJotColors.current
    val isCompleted = hit.isTodo && hit.todoCompleted != null && hit.todoCompleted > 0L
    val rowBg = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val highlightedTitle = remember(hit.title, hit.highlightTerms, extraColors) {
        highlightTermsInText(
            hit.title.ifBlank { "无标题" },
            hit.highlightTerms,
            extraColors.highlightBg,
            extraColors.highlightFg,
        )
    }
    val highlightedSnippet = remember(hit.snippet, hit.highlightTerms, extraColors) {
        val clean = hit.snippet.replace("[[JOT_HL]]", "").replace("[[/JOT_HL]]", "").trim()
        highlightTermsInText(clean, hit.highlightTerms, extraColors.highlightBg, extraColors.highlightFg)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (inMultiSelect) {
            Icon(
                imageVector = if (isSelected) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                contentDescription = null,
                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(end = 10.dp)
                    .size(22.dp),
            )
        } else if (hit.isTodo) {
            IconButton(
                onClick = onToggleTodo,
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    imageVector = if (isCompleted) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                    contentDescription = null,
                    tint = if (isCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(21.dp),
                )
            }
            Spacer(Modifier.width(6.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (hit.isConflict) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.padding(end = 6.dp),
                    ) {
                        Text(
                            text = "冲突",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                }
                Text(
                    text = highlightedTitle,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                )
            }
            if (showSnippet && highlightedSnippet.text.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = highlightedSnippet,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(3.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!folderPath.isNullOrBlank()) {
                    Text(
                        text = folderPath,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
                Text(
                    text = TimeFormatters.formatCompact(hit.updatedTime),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun highlightTermsInText(
    text: String,
    terms: List<String>,
    bgColor: androidx.compose.ui.graphics.Color,
    fgColor: androidx.compose.ui.graphics.Color,
): AnnotatedString {
    if (text.isEmpty() || terms.isEmpty()) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        val lower = text.lowercase()
        for (rawTerm in terms) {
            val t = rawTerm.trim().lowercase()
            if (t.isEmpty()) continue
            var startIdx = 0
            while (startIdx < lower.length) {
                val found = lower.indexOf(t, startIdx)
                if (found < 0) break
                addStyle(
                    SpanStyle(background = bgColor, color = fgColor, fontWeight = FontWeight.SemiBold),
                    found,
                    found + t.length,
                )
                startIdx = found + t.length
            }
        }
    }
}

@Composable
private fun TemplatePickerSheet(
    templates: List<TemplateItem>,
    onDismiss: () -> Unit,
    onCreateFromTemplate: (TemplateItem, Boolean) -> Unit,
    onDeleteTemplate: (TemplateItem) -> Unit,
) {
    var asTodo by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 28.dp),
        ) {
            Text(
                text = "从模板新建（支持 {{date}} / {{time}} 变量）",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = !asTodo,
                    onClick = { asTodo = false },
                    label = { Text("新建为普通笔记") },
                )
                FilterChip(
                    selected = asTodo,
                    onClick = { asTodo = true },
                    label = { Text("新建为待办事项") },
                )
            }
            if (templates.isEmpty()) {
                Text(
                    text = "暂无模板。打开任意笔记 → 右上角更多菜单 → 选择「存为笔记模板」，或给笔记打上 template 标签即可跨设备同步模板。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(20.dp),
                )
            } else {
                LazyColumn(modifier = Modifier.height(320.dp)) {
                    items(templates, key = { "${it.synced}_${it.name}_${it.noteId}" }) { tpl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onCreateFromTemplate(tpl, asTodo) }
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tpl.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                Text(
                                    text = if (tpl.synced) "跨端同步模板 (#template)" else "本机模板",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { onDeleteTemplate(tpl) }) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "删除模板",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    }
                }
            }
        }
    }
}

@Composable
fun NotebookFilterSheet(
    folders: List<FolderSummary>,
    folderPaths: Map<String, String>,
    onDismiss: () -> Unit,
    onPick: (FolderSummary) -> Unit,
    title: String = "选择笔记本",
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(bottom = 24.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            LazyColumn(modifier = Modifier.height(360.dp)) {
                items(folders, key = { it.id }) { folder ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(folder) }
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!folder.icon.isNullOrBlank()) {
                            Text(folder.icon, modifier = Modifier.padding(end = 10.dp))
                        } else {
                            Icon(
                                imageVector = Icons.Default.Folder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                        }
                        Text(
                            text = folderPaths[folder.id] ?: folder.title,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${folder.noteCount}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TagFilterSheet(
    tags: List<TagSummary>,
    onDismiss: () -> Unit,
    onPick: (TagSummary) -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(bottom = 24.dp)) {
            Text(
                text = "选择要筛选的标签",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            LazyColumn(modifier = Modifier.height(320.dp)) {
                items(tags, key = { it.id }) { tag ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(tag) }
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Label,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = tag.title,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${tag.noteCount}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyPlaceholder(message: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
