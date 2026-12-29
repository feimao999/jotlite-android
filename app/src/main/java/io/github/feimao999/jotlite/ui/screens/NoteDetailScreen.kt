@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.feimao999.jotlite.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import io.github.feimao999.jotlite.model.EditMode
import io.github.feimao999.jotlite.model.Note
import io.github.feimao999.jotlite.ui.MainUiState
import io.github.feimao999.jotlite.ui.MainViewModel
import io.github.feimao999.jotlite.ui.editor.MarkdownBlocks
import io.github.feimao999.jotlite.ui.editor.MarkdownPreviewPane
import io.github.feimao999.jotlite.ui.editor.MarkdownSourceEditorPane
import io.github.feimao999.jotlite.ui.editor.WysiwygEditorPane
import io.github.feimao999.jotlite.util.ImageCandidate
import io.github.feimao999.jotlite.util.ImageCompressor
import io.github.feimao999.jotlite.util.TimeFormatters
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun NoteDetailScreen(
    note: Note,
    state: MainUiState,
    viewModel: MainViewModel,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var overflowOpen by remember { mutableStateOf(false) }
    var showAddTagDialog by remember { mutableStateOf(false) }
    var showMoveFolderSheet by remember { mutableStateOf(false) }
    var showDueDialog by remember { mutableStateOf(false) }
    var showRevisionsSheet by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    // Camera & Photo Picker state + Compression prompt
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCompressionCandidate by remember { mutableStateOf<ImageCandidate?>(null) }

    fun handleIncomingImageUri(uri: Uri) {
        scope.launch {
            viewModel.inspectSelectedImage(uri)
                .onSuccess { candidate ->
                    when (state.settings.imageResizing) {
                        "always" -> {
                            viewModel.attachImageCandidate(candidate, compress = candidate.exceedsMaxDimension)
                                .onSuccess { mdImg ->
                                    val nextBody = if (note.body.isBlank()) mdImg else "${note.body.trimEnd()}\n\n$mdImg"
                                    viewModel.onActiveNoteEdited(newBody = nextBody)
                                }
                                .onFailure { viewModel.showMessage("插入图片失败：${it.message}") }
                        }
                        "never" -> {
                            viewModel.attachImageCandidate(candidate, compress = false)
                                .onSuccess { mdImg ->
                                    val nextBody = if (note.body.isBlank()) mdImg else "${note.body.trimEnd()}\n\n$mdImg"
                                    viewModel.onActiveNoteEdited(newBody = nextBody)
                                }
                                .onFailure { viewModel.showMessage("插入图片失败：${it.message}") }
                        }
                        else -> { // "ask" (default, matching Joplin & JotLite Desktop!)
                            if (candidate.exceedsMaxDimension) {
                                pendingCompressionCandidate = candidate
                            } else {
                                viewModel.attachImageCandidate(candidate, compress = false)
                                    .onSuccess { mdImg ->
                                        val nextBody = if (note.body.isBlank()) mdImg else "${note.body.trimEnd()}\n\n$mdImg"
                                        viewModel.onActiveNoteEdited(newBody = nextBody)
                                    }
                                    .onFailure { viewModel.showMessage("插入图片失败：${it.message}") }
                            }
                        }
                    }
                }
                .onFailure { e ->
                    viewModel.showMessage("读取图片失败：${e.message}")
                }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) handleIncomingImageUri(uri)
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { ok ->
        val uri = pendingCameraUri
        if (ok && uri != null) {
            handleIncomingImageUri(uri)
        }
    }

    fun launchCameraCapture() {
        runCatching {
            val dir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
            val photoFile = File(dir, "capture_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                photoFile,
            )
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        }.onFailure { e ->
            viewModel.showMessage("无法启动相机：${e.message}")
        }
    }

    fun launchGalleryPicker() {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
        )
    }

    BackHandler {
        if (state.isEditingNote) {
            viewModel.setEditingNote(false)
        } else {
            viewModel.closeActiveNote()
        }
    }

    val folderLabel = note.parentId?.let { state.folderPaths[it] } ?: "默认笔记本"
    val isTodoCompleted = note.isTodo && note.todoCompleted != null && note.todoCompleted > 0L

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = {
                        if (state.isEditingNote) {
                            viewModel.setEditingNote(false)
                        } else {
                            viewModel.closeActiveNote()
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                title = {
                    if (state.isEditingNote) {
                        // One-tap switcher between 所见即所得 and Markdown
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            EditMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = state.activeEditMode == mode,
                                    onClick = { viewModel.switchEditMode(mode) },
                                    label = { Text(mode.label, style = MaterialTheme.typography.labelMedium) },
                                )
                            }
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { showMoveFolderSheet = true },
                        ) {
                            Icon(
                                imageVector = Icons.Default.Folder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = folderLabel,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                actions = {
                    if (note.isTodo) {
                        IconButton(onClick = { viewModel.toggleTodoItem(note.id) }) {
                            Icon(
                                imageVector = if (isTodoCompleted) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                contentDescription = "完成待办",
                                tint = if (isTodoCompleted) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }

                    if (state.isEditingNote) {
                        IconButton(onClick = { viewModel.setEditingNote(false) }) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "完成编辑并预览",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    Box {
                        IconButton(onClick = { overflowOpen = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "更多操作")
                        }
                        DropdownMenu(expanded = overflowOpen, onDismissRequest = { overflowOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("移动到其他笔记本") },
                                onClick = {
                                    overflowOpen = false
                                    showMoveFolderSheet = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(if (note.isTodo) "转为普通笔记" else "转为待办事项") },
                                onClick = {
                                    overflowOpen = false
                                    viewModel.updateActiveNoteMeta(isTodo = !note.isTodo)
                                },
                            )
                            if (note.isTodo) {
                                DropdownMenuItem(
                                    text = { Text("设置待办提醒时间") },
                                    onClick = {
                                        overflowOpen = false
                                        showDueDialog = true
                                    },
                                )
                            }
                            if (state.activeNoteRevisions.isNotEmpty()) {
                                DropdownMenuItem(
                                    text = { Text("历史版本 (${state.activeNoteRevisions.size})") },
                                    onClick = {
                                        overflowOpen = false
                                        showRevisionsSheet = true
                                    },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("创建笔记副本") },
                                onClick = {
                                    overflowOpen = false
                                    viewModel.duplicateActiveNote()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("移入回收站", color = MaterialTheme.colorScheme.error) },
                                onClick = {
                                    overflowOpen = false
                                    showDeleteConfirm = true
                                },
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            if (!state.isEditingNote) {
                ExtendedFloatingActionButton(
                    onClick = { viewModel.setEditingNote(true) },
                    icon = { Icon(Icons.Default.Edit, contentDescription = null) },
                    text = { Text("编辑") },
                )
            }
        },
        bottomBar = {
            if (!state.isEditingNote) {
                // Clean Tag & Metadata Bar at bottom in Reading Preview mode
                Surface(
                    tonalElevation = 1.dp,
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (note.isTodo && note.todoDue != null && note.todoDue > 0L) {
                            AssistChip(
                                onClick = { showDueDialog = true },
                                leadingIcon = {
                                    Icon(Icons.Default.Alarm, contentDescription = null, modifier = Modifier.size(15.dp))
                                },
                                label = { Text(TimeFormatters.formatCompact(note.todoDue)) },
                            )
                        }
                        state.activeNoteTags.forEach { tag ->
                            InputChip(
                                selected = false,
                                onClick = { viewModel.removeTagFromActiveNote(tag.id) },
                                label = { Text(tag.title) },
                                trailingIcon = {
                                    Icon(Icons.Default.Close, contentDescription = "移除标签", modifier = Modifier.size(14.dp))
                                },
                            )
                        }
                        AssistChip(
                            onClick = { showAddTagDialog = true },
                            leadingIcon = {
                                Icon(Icons.Default.Label, contentDescription = null, modifier = Modifier.size(15.dp))
                            },
                            label = { Text("添加标签") },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (!state.isEditingNote) {
                MarkdownPreviewPane(
                    title = note.title,
                    markdown = note.body,
                    baseFontSizeSp = state.settings.editorFontSize,
                    resourceDownloadMode = state.settings.syncResourceDownloadMode,
                    onToggleTaskLine = { lineIdx ->
                        val nextBody = MarkdownBlocks.toggleTaskAtLine(note.body, lineIdx)
                        viewModel.onActiveNoteEdited(newBody = nextBody)
                    },
                    onLinkClick = { rawUrl ->
                        val internalId = MarkdownBlocks.extractResourceId(rawUrl)
                        if (internalId != null) {
                            viewModel.openNoteById(internalId)
                        } else if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(rawUrl)))
                            }
                        }
                    },
                    onCopiedToast = { viewModel.showMessage("已复制代码") },
                )
            } else {
                when (state.activeEditMode) {
                    EditMode.WYSIWYG -> {
                        WysiwygEditorPane(
                            title = note.title,
                            markdown = note.body,
                            baseFontSizeSp = state.settings.editorFontSize,
                            resourceDownloadMode = state.settings.syncResourceDownloadMode,
                            onTitleChange = { viewModel.onActiveNoteEdited(newTitle = it) },
                            onMarkdownChange = { viewModel.onActiveNoteEdited(newBody = it) },
                            onPickGalleryImage = ::launchGalleryPicker,
                            onTakeCameraPhoto = ::launchCameraCapture,
                        )
                    }

                    EditMode.MARKDOWN -> {
                        MarkdownSourceEditorPane(
                            title = note.title,
                            markdown = note.body,
                            baseFontSizeSp = state.settings.editorFontSize,
                            onTitleChange = { viewModel.onActiveNoteEdited(newTitle = it) },
                            onMarkdownChange = { viewModel.onActiveNoteEdited(newBody = it) },
                            onPickGalleryImage = ::launchGalleryPicker,
                            onTakeCameraPhoto = ::launchCameraCapture,
                        )
                    }
                }
            }
        }
    }

    // Image Compression Ask Dialog (matching Desktop behavior!)
    pendingCompressionCandidate?.let { candidate ->
        AlertDialog(
            onDismissRequest = { pendingCompressionCandidate = null },
            title = { Text("是否压缩图片？") },
            text = {
                Text(
                    "所选图片尺寸为 ${candidate.width} × ${candidate.height}（${ImageCompressor.formatSize(candidate.rawBytes.size.toLong())}），" +
                        "超过了设定的最大边长 ${candidate.maxDimension}px。\n\n压缩后插入可显著节省同步流量与服务器空间。",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val c = candidate
                        pendingCompressionCandidate = null
                        scope.launch {
                            viewModel.attachImageCandidate(c, compress = true)
                                .onSuccess { mdImg ->
                                    val nextBody = if (note.body.isBlank()) mdImg else "${note.body.trimEnd()}\n\n$mdImg"
                                    viewModel.onActiveNoteEdited(newBody = nextBody)
                                }
                                .onFailure { viewModel.showMessage("插入图片失败：${it.message}") }
                        }
                    },
                ) { Text("压缩后插入（推荐）") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { pendingCompressionCandidate = null }) {
                        Text("取消")
                    }
                    TextButton(
                        onClick = {
                            val c = candidate
                            pendingCompressionCandidate = null
                            scope.launch {
                                viewModel.attachImageCandidate(c, compress = false)
                                    .onSuccess { mdImg ->
                                        val nextBody = if (note.body.isBlank()) mdImg else "${note.body.trimEnd()}\n\n$mdImg"
                                        viewModel.onActiveNoteEdited(newBody = nextBody)
                                    }
                                    .onFailure { viewModel.showMessage("插入图片失败：${it.message}") }
                            }
                        },
                    ) { Text("原图插入") }
                }
            },
        )
    }

    if (showAddTagDialog) {
        var input by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddTagDialog = false },
            title = { Text("添加标签") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        label = { Text("输入新标签或选择已有标签") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    val existing = state.tags.filter { t ->
                        state.activeNoteTags.none { it.id == t.id }
                    }
                    if (existing.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            existing.take(15).forEach { tag ->
                                AssistChip(
                                    onClick = {
                                        viewModel.addTagToActiveNote(tag.title)
                                        showAddTagDialog = false
                                    },
                                    leadingIcon = { Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                    label = { Text(tag.title) },
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (input.isNotBlank()) {
                            viewModel.addTagToActiveNote(input)
                            showAddTagDialog = false
                        }
                    },
                ) { Text("添加") }
            },
            dismissButton = {
                TextButton(onClick = { showAddTagDialog = false }) { Text("取消") }
            },
        )
    }

    if (showMoveFolderSheet) {
        ModalBottomSheet(onDismissRequest = { showMoveFolderSheet = false }) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text(
                    text = "移动笔记到笔记本",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
                LazyColumn(modifier = Modifier.height(340.dp)) {
                    items(state.folders, key = { it.id }) { folder ->
                        val isCurrent = folder.id == note.parentId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showMoveFolderSheet = false
                                    viewModel.updateActiveNoteMeta(
                                        newParentId = folder.id,
                                        updateParent = true,
                                    )
                                }
                                .padding(horizontal = 20.dp, vertical = 13.dp),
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
                                text = state.folderPaths[folder.id] ?: folder.title,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            if (isCurrent) {
                                Text("当前", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDueDialog) {
        TodoDueDateTimeDialog(
            initialDueMs = note.todoDue,
            onDismiss = { showDueDialog = false },
            onClear = {
                showDueDialog = false
                viewModel.updateActiveNoteMeta(isTodo = true, todoDue = null, updateTodoDue = true)
            },
            onConfirm = { epochMs ->
                showDueDialog = false
                viewModel.updateActiveNoteMeta(isTodo = true, todoDue = epochMs, updateTodoDue = true)
            },
        )
    }

    if (showRevisionsSheet) {
        ModalBottomSheet(onDismissRequest = { showRevisionsSheet = false }) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text(
                    text = "笔记历史快照",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
                LazyColumn(modifier = Modifier.height(320.dp)) {
                    items(state.activeNoteRevisions, key = { it.id }) { rev ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = TimeFormatters.formatFull(rev.createdTime),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = "${rev.title.ifBlank { "无标题" }} · ${rev.bodyLen} 字节",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = {
                                showRevisionsSheet = false
                                viewModel.restoreRevisionToActiveNote(rev.id)
                            }) {
                                Text("恢复")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("移入回收站") },
            text = { Text("确定将「${note.title.ifBlank { "无标题" }}」移入回收站吗？") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.moveActiveNoteToTrash()
                    },
                ) { Text("移入回收站", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("取消") }
            },
        )
    }
}
