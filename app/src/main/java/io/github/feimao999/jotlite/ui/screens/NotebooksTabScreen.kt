@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.feimao999.jotlite.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.feimao999.jotlite.model.FolderSummary
import io.github.feimao999.jotlite.model.TagSummary
import io.github.feimao999.jotlite.model.TrashedNoteSummary
import io.github.feimao999.jotlite.ui.MainUiState
import io.github.feimao999.jotlite.ui.NotebooksSubView
import io.github.feimao999.jotlite.util.TimeFormatters

private data class FlatFolderNode(
    val folder: FolderSummary,
    val depth: Int,
    val hasChildren: Boolean,
    val isExpanded: Boolean,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NotebooksTabScreen(
    state: MainUiState,
    onSelectSubView: (NotebooksSubView) -> Unit,
    onToggleExpand: (String) -> Unit,
    onOpenFolder: (String?) -> Unit,
    onOpenTag: (String?) -> Unit,
    onOpenNote: (String) -> Unit,
    onToggleTodo: (String) -> Unit,
    onCreateNoteInFolder: (String) -> Unit,
    onCreateFolder: (String, String?) -> Unit,
    onRenameFolder: (String, String) -> Unit,
    onTrashFolder: (String) -> Unit,
    onRenameTag: (String, String) -> Unit,
    onDeleteTag: (String) -> Unit,
    onRestoreTrashedNote: (String) -> Unit,
    onPurgeTrashedNote: (String) -> Unit,
    onEmptyTrash: () -> Unit,
    onSyncNow: () -> Unit,
) {
    var createFolderParentId by remember { mutableStateOf<String?>(null) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var renamingFolder by remember { mutableStateOf<FolderSummary?>(null) }
    var trashingFolder by remember { mutableStateOf<FolderSummary?>(null) }
    var renamingTag by remember { mutableStateOf<TagSummary?>(null) }
    var showEmptyTrashConfirm by remember { mutableStateOf(false) }

    // Scoped folder or tag detail view
    val scopedFolder = state.selectedFolderId?.let { id -> state.folders.firstOrNull { it.id == id } }
    val scopedTag = state.selectedTagId?.let { id -> state.tags.firstOrNull { it.id == id } }

    if (scopedFolder != null || scopedTag != null) {
        BackHandler {
            if (scopedFolder != null) onOpenFolder(null) else onOpenTag(null)
        }
        val title = scopedFolder?.let { state.folderPaths[it.id] ?: it.title }
            ?: "# ${scopedTag?.title.orEmpty()}"
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = {
                            if (scopedFolder != null) onOpenFolder(null) else onOpenTag(null)
                        }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                        }
                    },
                    title = {
                        Text(
                            text = title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.SemiBold,
                        )
                    },
                    actions = {
                        if (scopedFolder != null) {
                            IconButton(onClick = {
                                createFolderParentId = scopedFolder.id
                                showCreateFolderDialog = true
                            }) {
                                Icon(Icons.Default.CreateNewFolder, contentDescription = "新建子笔记本")
                            }
                        }
                    },
                )

                // Direct sub-notebooks inside this folder (quick jump)
                val childFolders = if (scopedFolder != null) {
                    state.folders.filter { it.parentId == scopedFolder.id }
                } else {
                    emptyList()
                }

                PullToRefreshBox(
                    isRefreshing = state.isSyncing,
                    onRefresh = onSyncNow,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (childFolders.isEmpty() && state.scopedNotes.isEmpty()) {
                        EmptyPlaceholder("此分组下暂无笔记")
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 96.dp),
                        ) {
                            items(childFolders, key = { "sub_${it.id}" }) { sub ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .combinedClickable(
                                            onClick = { onOpenFolder(sub.id) },
                                            onLongClick = { renamingFolder = sub },
                                        )
                                        .padding(horizontal = 16.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Folder,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = sub.title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (state.settings.showNoteCounts) {
                                        Text(
                                            text = "${sub.noteCount}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }

                            items(state.scopedNotes, key = { it.id }) { note ->
                                NoteSummaryCompactRow(
                                    item = note,
                                    folderPath = null,
                                    onClick = { onOpenNote(note.id) },
                                    onToggleTodo = { onToggleTodo(note.id) },
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            }

            if (scopedFolder != null) {
                ExtendedFloatingActionButton(
                    onClick = { onCreateNoteInFolder(scopedFolder.id) },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(16.dp),
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("在此新建笔记") },
                )
            }
        }
    } else {
        // Main Tab 2: Segmented header (笔记本 | 标签 | 回收站)
        Column(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                title = {
                    Text(
                        text = state.notebooksSubView.label,
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                actions = {
                    if (state.notebooksSubView == NotebooksSubView.TREE) {
                        IconButton(onClick = {
                            createFolderParentId = null
                            showCreateFolderDialog = true
                        }) {
                            Icon(Icons.Default.CreateNewFolder, contentDescription = "新建笔记本")
                        }
                    } else if (state.notebooksSubView == NotebooksSubView.TRASH && state.trashedNotes.isNotEmpty()) {
                        IconButton(onClick = { showEmptyTrashConfirm = true }) {
                            Icon(
                                imageVector = Icons.Default.DeleteSweep,
                                contentDescription = "清空回收站",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                },
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NotebooksSubView.entries.forEach { sub ->
                    val countSuffix = when (sub) {
                        NotebooksSubView.TREE -> " (${state.folders.size})"
                        NotebooksSubView.TAGS -> if (state.tags.isNotEmpty()) " (${state.tags.size})" else ""
                        NotebooksSubView.TRASH -> if (state.trashedNotes.isNotEmpty()) " (${state.trashedNotes.size})" else ""
                    }
                    FilterChip(
                        selected = state.notebooksSubView == sub,
                        onClick = { onSelectSubView(sub) },
                        label = { Text("${sub.label}$countSuffix") },
                    )
                }
            }

            when (state.notebooksSubView) {
                NotebooksSubView.TREE -> {
                    val treeNodes = remember(state.folders, state.expandedFolderIds) {
                        flattenFolderTree(state.folders, state.expandedFolderIds)
                    }
                    PullToRefreshBox(
                        isRefreshing = state.isSyncing,
                        onRefresh = onSyncNow,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        if (treeNodes.isEmpty()) {
                            EmptyPlaceholder("暂无笔记本，点击右上角图标新建")
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = 32.dp, top = 4.dp),
                            ) {
                                items(treeNodes, key = { it.folder.id }) { node ->
                                    FolderTreeNodeRow(
                                        node = node,
                                        showCount = state.settings.showNoteCounts,
                                        onToggleExpand = { onToggleExpand(node.folder.id) },
                                        onOpen = { onOpenFolder(node.folder.id) },
                                        onCreateChild = {
                                            createFolderParentId = node.folder.id
                                            showCreateFolderDialog = true
                                        },
                                        onRename = { renamingFolder = node.folder },
                                        onTrash = { trashingFolder = node.folder },
                                    )
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                }
                            }
                        }
                    }
                }

                NotebooksSubView.TAGS -> {
                    if (state.tags.isEmpty()) {
                        EmptyPlaceholder("暂无标签（可在任意笔记底部栏添加标签）")
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 32.dp),
                        ) {
                            items(state.tags, key = { it.id }) { tag ->
                                var menuOpen by remember { mutableStateOf(false) }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .combinedClickable(
                                            onClick = { onOpenTag(tag.id) },
                                            onLongClick = { menuOpen = true },
                                        )
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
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
                                    Box {
                                        IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Default.MoreVert, contentDescription = "更多", modifier = Modifier.size(18.dp))
                                        }
                                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                            DropdownMenuItem(
                                                text = { Text("重命名标签") },
                                                onClick = {
                                                    menuOpen = false
                                                    renamingTag = tag
                                                },
                                            )
                                            DropdownMenuItem(
                                                text = { Text("删除标签", color = MaterialTheme.colorScheme.error) },
                                                onClick = {
                                                    menuOpen = false
                                                    onDeleteTag(tag.id)
                                                },
                                            )
                                        }
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                            }
                        }
                    }
                }

                NotebooksSubView.TRASH -> {
                    if (state.trashedNotes.isEmpty()) {
                        EmptyPlaceholder("回收站为空")
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 32.dp),
                        ) {
                            items(state.trashedNotes, key = { it.id }) { item ->
                                TrashedNoteRow(
                                    item = item,
                                    onRestore = { onRestoreTrashedNote(item.id) },
                                    onPurge = { onPurgeTrashedNote(item.id) },
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                            }
                        }
                    }
                }
            }
        }
    }

    // Create Folder Dialog
    if (showCreateFolderDialog) {
        var titleInput by remember { mutableStateOf("") }
        val parentTitle = createFolderParentId?.let { state.folderPaths[it] }
        AlertDialog(
            onDismissRequest = { showCreateFolderDialog = false },
            title = { Text(if (parentTitle == null) "新建笔记本" else "在「$parentTitle」下新建子笔记本") },
            text = {
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    label = { Text("笔记本名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (titleInput.isNotBlank()) {
                            onCreateFolder(titleInput, createFolderParentId)
                            showCreateFolderDialog = false
                        }
                    },
                ) { Text("创建") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFolderDialog = false }) { Text("取消") }
            },
        )
    }

    // Rename Folder Dialog
    renamingFolder?.let { target ->
        var titleInput by remember(target.id) { mutableStateOf(target.title) }
        AlertDialog(
            onDismissRequest = { renamingFolder = null },
            title = { Text("重命名笔记本") },
            text = {
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    label = { Text("笔记本名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (titleInput.isNotBlank()) {
                            onRenameFolder(target.id, titleInput)
                            renamingFolder = null
                        }
                    },
                ) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { renamingFolder = null }) { Text("取消") }
            },
        )
    }

    // Trash Folder Confirm
    trashingFolder?.let { target ->
        AlertDialog(
            onDismissRequest = { trashingFolder = null },
            title = { Text("移入回收站") },
            text = { Text("确定要将笔记本「${target.title}」及其中的笔记移入回收站吗？") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onTrashFolder(target.id)
                        trashingFolder = null
                    },
                ) { Text("移入回收站", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { trashingFolder = null }) { Text("取消") }
            },
        )
    }

    // Rename Tag Dialog
    renamingTag?.let { target ->
        var titleInput by remember(target.id) { mutableStateOf(target.title) }
        AlertDialog(
            onDismissRequest = { renamingTag = null },
            title = { Text("重命名标签") },
            text = {
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    label = { Text("标签名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (titleInput.isNotBlank()) {
                            onRenameTag(target.id, titleInput)
                            renamingTag = null
                        }
                    },
                ) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { renamingTag = null }) { Text("取消") }
            },
        )
    }

    if (showEmptyTrashConfirm) {
        AlertDialog(
            onDismissRequest = { showEmptyTrashConfirm = false },
            title = { Text("清空回收站") },
            text = { Text("确定要永久删除回收站中的全部 ${state.trashedNotes.size} 篇笔记吗？此操作无法撤销。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showEmptyTrashConfirm = false
                        onEmptyTrash()
                    },
                ) { Text("永久清空", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showEmptyTrashConfirm = false }) { Text("取消") }
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderTreeNodeRow(
    node: FlatFolderNode,
    showCount: Boolean,
    onToggleExpand: () -> Unit,
    onOpen: () -> Unit,
    onCreateChild: () -> Unit,
    onRename: () -> Unit,
    onTrash: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val indent = (node.depth * 20).dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onOpen,
                onLongClick = { menuOpen = true },
            )
            .padding(start = 8.dp + indent, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (node.hasChildren) {
            IconButton(onClick = onToggleExpand, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = if (node.isExpanded) {
                        Icons.Default.KeyboardArrowDown
                    } else {
                        Icons.AutoMirrored.Filled.KeyboardArrowRight
                    },
                    contentDescription = if (node.isExpanded) "折叠" else "展开",
                    modifier = Modifier.size(20.dp),
                )
            }
        } else {
            Spacer(Modifier.width(32.dp))
        }

        Icon(
            imageVector = Icons.Default.Folder,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(10.dp))

        Text(
            text = node.folder.title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (node.depth == 0) FontWeight.Medium else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )

        if (showCount) {
            Text(
                text = "${node.folder.noteCount}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }

        Box {
            IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "笔记本菜单",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text("新建子笔记本") },
                    onClick = {
                        menuOpen = false
                        onCreateChild()
                    },
                )
                DropdownMenuItem(
                    text = { Text("重命名") },
                    onClick = {
                        menuOpen = false
                        onRename()
                    },
                )
                DropdownMenuItem(
                    text = { Text("移入回收站", color = MaterialTheme.colorScheme.error) },
                    onClick = {
                        menuOpen = false
                        onTrash()
                    },
                )
            }
        }
    }
}

@Composable
private fun TrashedNoteRow(
    item: TrashedNoteSummary,
    onRestore: () -> Unit,
    onPurge: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title.ifBlank { "无标题" },
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "删除于 ${TimeFormatters.formatCompact(item.deletedTime)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onRestore) {
            Icon(
                imageVector = Icons.Default.RestoreFromTrash,
                contentDescription = "还原",
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        IconButton(onClick = onPurge) {
            Icon(
                imageVector = Icons.Default.DeleteForever,
                contentDescription = "永久删除",
                tint = MaterialTheme.colorScheme.error,
            )
        }
    }
}

private fun flattenFolderTree(
    folders: List<FolderSummary>,
    expandedIds: Set<String>,
): List<FlatFolderNode> {
    val byId = folders.associateBy { it.id }
    val childrenByParent = HashMap<String?, MutableList<FolderSummary>>()
    for (f in folders) {
        val parentKey = f.parentId?.takeIf { it.isNotBlank() && byId.containsKey(it) }
        childrenByParent.getOrPut(parentKey) { mutableListOf() }.add(f)
    }

    val out = ArrayList<FlatFolderNode>(folders.size)
    val visited = HashSet<String>()

    fun walk(parentId: String?, depth: Int) {
        val list = childrenByParent[parentId] ?: return
        for (folder in list) {
            if (!visited.add(folder.id)) continue
            val hasKids = !childrenByParent[folder.id].isNullOrEmpty()
            val isExp = expandedIds.contains(folder.id)
            out.add(FlatFolderNode(folder, depth, hasKids, isExp))
            if (hasKids && isExp) {
                walk(folder.id, depth + 1)
            }
        }
    }

    walk(null, 0)
    return out
}
