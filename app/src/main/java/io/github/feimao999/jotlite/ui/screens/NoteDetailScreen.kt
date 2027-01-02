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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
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
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
    val previewListState = rememberLazyListState()

    var overflowOpen by remember { mutableStateOf(false) }
    var showFindBar by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var currentMatchIdx by remember { mutableIntStateOf(0) }

    var showOutlineSheet by remember { mutableStateOf(false) }
    var showInsertNoteLinkSheet by remember { mutableStateOf(false) }
    var showAddTagDialog by remember { mutableStateOf(false) }
    var showMoveFolderSheet by remember { mutableStateOf(false) }
    var showDueDialog by remember { mutableStateOf(false) }
    var showRevisionsSheet by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }
    var showInfoSheet by remember { mutableStateOf(false) }
    var showConflictCompareSheet by remember { mutableStateOf(false) }
    var showSaveTemplateDialog by remember { mutableStateOf(false) }
    var showExportSingleDialog by remember { mutableStateOf(false) }
    var pendingExportFormat by remember { mutableStateOf("md") }
    var missingWikiLinkToCreate by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    // Camera, Photo Picker & Arbitrary File Attachment launchers
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCompressionCandidate by remember { mutableStateOf<ImageCandidate?>(null) }

    val parsedBlocks = remember(note.body) { MarkdownBlocks.parse(note.body) }
    val tocHeadings = remember(parsedBlocks) { MarkdownBlocks.extractTocHeadings(parsedBlocks) }

    // Match positions & matching block indices for In-Note Find & Replace
    val findMatchOffsets = remember(note.body, findQuery) {
        val q = findQuery.trim().lowercase()
        if (q.isEmpty()) {
            emptyList()
        } else {
            val lower = note.body.lowercase()
            val out = ArrayList<Int>()
            var idx = 0
            while (idx < lower.length) {
                val found = lower.indexOf(q, idx)
                if (found < 0) break
                out.add(found)
                idx = found + q.length
            }
            out
        }
    }
    val matchingBlockIndices = remember(parsedBlocks, note.body, findQuery) {
        val q = findQuery.trim().lowercase()
        if (q.isEmpty()) {
            emptyList()
        } else {
            val lines = note.body.replace("\r\n", "\n").split('\n')
            parsedBlocks.mapIndexedNotNull { bIdx, b ->
                val slice = lines.subList(
                    b.startLine.coerceIn(0, (lines.size - 1).coerceAtLeast(0)),
                    (b.endLine + 1).coerceIn(0, lines.size),
                ).joinToString("\n").lowercase()
                if (slice.contains(q)) bIdx else null
            }
        }
    }

    fun appendSnippetToBody(snippet: String) {
        val nextBody = if (note.body.isBlank()) snippet else "${note.body.trimEnd()}\n\n$snippet"
        viewModel.onActiveNoteEdited(newBody = nextBody)
    }

    fun handleIncomingImageUri(uri: Uri) {
        scope.launch {
            viewModel.inspectSelectedImage(uri)
                .onSuccess { candidate ->
                    when (state.settings.imageResizing) {
                        "always" -> {
                            viewModel.attachImageCandidate(candidate, compress = candidate.exceedsMaxDimension)
                                .onSuccess(::appendSnippetToBody)
                                .onFailure { viewModel.showMessage("插入图片失败：${it.message}") }
                        }
                        "never" -> {
                            viewModel.attachImageCandidate(candidate, compress = false)
                                .onSuccess(::appendSnippetToBody)
                                .onFailure { viewModel.showMessage("插入图片失败：${it.message}") }
                        }
                        else -> {
                            if (candidate.exceedsMaxDimension) {
                                pendingCompressionCandidate = candidate
                            } else {
                                viewModel.attachImageCandidate(candidate, compress = false)
                                    .onSuccess(::appendSnippetToBody)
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

    val fileAttachmentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                viewModel.attachArbitraryFileUri(uri)
                    .onSuccess { mdLink ->
                        appendSnippetToBody(mdLink)
                        viewModel.showMessage("已插入文件附件")
                    }
                    .onFailure { e ->
                        viewModel.showMessage("插入附件失败：${e.message}")
                    }
            }
        }
    }

    val singleNoteExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*"),
    ) { destUri ->
        if (destUri != null) {
            viewModel.exportToUri(destUri, format = pendingExportFormat, noteId = note.id)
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

    fun launchFileAttachmentPicker() {
        fileAttachmentLauncher.launch(arrayOf("*/*"))
    }

    fun handleLinkClicked(rawUrl: String) {
        if (rawUrl.startsWith("wikilink:") ||
            rawUrl.startsWith(":/") ||
            rawUrl.startsWith("jot://") ||
            MarkdownBlocks.extractResourceId(rawUrl) != null
        ) {
            scope.launch {
                viewModel.resolveInternalTarget(rawUrl)
                    .onSuccess { resolved ->
                        when (resolved.kind) {
                            "note" -> viewModel.openNoteById(resolved.id)
                            "resource" -> {
                                viewModel.showMessage("正在准备打开附件 ${resolved.filename.ifBlank { resolved.title }}...")
                                viewModel.prepareResourceFileForExternalOpen(resolved.id)
                                    .onSuccess { (file, mime) ->
                                        runCatching {
                                            val contentUri = FileProvider.getUriForFile(
                                                context,
                                                "${context.packageName}.fileprovider",
                                                file,
                                            )
                                            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                                                setDataAndType(contentUri, mime)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(Intent.createChooser(viewIntent, "打开附件"))
                                        }.onFailure {
                                            viewModel.showMessage("未找到可打开此附件类型的应用 ($mime)")
                                        }
                                    }
                                    .onFailure { e ->
                                        viewModel.showMessage("无法打开附件：${e.message}")
                                    }
                            }
                            "wikilink_missing" -> {
                                if (resolved.title.isNotBlank()) {
                                    missingWikiLinkToCreate = resolved.title
                                }
                            }
                            else -> viewModel.showMessage("未找到链接指向的笔记或附件")
                        }
                    }
                    .onFailure { e ->
                        viewModel.showMessage("解析内部链接失败：${e.message}")
                    }
            }
        } else if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://") || rawUrl.startsWith("mailto:")) {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(rawUrl)))
            }
        }
    }

    BackHandler {
        if (showFindBar) {
            showFindBar = false
            findQuery = ""
        } else if (state.isEditingNote) {
            viewModel.setEditingNote(false)
        } else {
            viewModel.closeActiveNote()
        }
    }

    val folderLabel = note.parentId?.let { state.folderPaths[it] } ?: "默认笔记本"
    val isTodoCompleted = note.isTodo && note.todoCompleted != null && note.todoCompleted > 0L
    val isServerLoggedIn = state.settings.syncTarget == "jot_server" &&
        state.settings.serverUrl.isNotBlank() &&
        state.settings.authToken.isNotBlank()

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

                    // In-note Find & Replace button
                    IconButton(
                        onClick = {
                            showFindBar = !showFindBar
                            if (!showFindBar) findQuery = ""
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "篇内查找与替换",
                            tint = if (showFindBar) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    // TOC Outline & Backlinks button (when in preview or when headings/backlinks exist)
                    if (!state.isEditingNote) {
                        IconButton(onClick = { showOutlineSheet = true }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.FormatListBulleted,
                                contentDescription = "章节大纲与反向链接",
                                tint = if (state.activeNoteBacklinks.isNotEmpty()) {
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
                                text = { Text(if (note.isPinned) "取消置顶" else "置顶笔记") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.PushPin,
                                        contentDescription = null,
                                        tint = if (note.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                                onClick = {
                                    overflowOpen = false
                                    viewModel.togglePinNote(note.id)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("章节大纲与反向链接 (${tocHeadings.size}/${state.activeNoteBacklinks.size})") },
                                onClick = {
                                    overflowOpen = false
                                    showOutlineSheet = true
                                },
                            )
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
                            DropdownMenuItem(
                                text = { Text("历史版本与对比 (${state.activeNoteRevisions.size})") },
                                onClick = {
                                    overflowOpen = false
                                    showRevisionsSheet = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("公开网页分享...") },
                                onClick = {
                                    overflowOpen = false
                                    showShareSheet = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("笔记统计与属性") },
                                onClick = {
                                    overflowOpen = false
                                    showInfoSheet = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("存为笔记模板") },
                                onClick = {
                                    overflowOpen = false
                                    showSaveTemplateDialog = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("导出本篇笔记...") },
                                onClick = {
                                    overflowOpen = false
                                    showExportSingleDialog = true
                                },
                            )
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
                        if (note.isPinned) {
                            AssistChip(
                                onClick = { viewModel.togglePinNote(note.id) },
                                leadingIcon = {
                                    Icon(Icons.Default.PushPin, contentDescription = null, modifier = Modifier.size(14.dp))
                                },
                                label = { Text("已置顶") },
                            )
                        }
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // Conflict Resolution Action Banner (Desktop Parity)
            if (note.isConflict) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "此篇为同步冲突副本",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { showConflictCompareSheet = true }) {
                            Text("对比并解决", color = MaterialTheme.colorScheme.onErrorContainer, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // In-Note Find & Replace Bar
            if (showFindBar) {
                InNoteFindReplaceBar(
                    query = findQuery,
                    matchCount = findMatchOffsets.size,
                    currentMatchIndex = currentMatchIdx.coerceIn(0, (findMatchOffsets.size - 1).coerceAtLeast(0)),
                    onQueryChange = {
                        findQuery = it
                        currentMatchIdx = 0
                        if (!state.isEditingNote && it.isNotBlank()) {
                            val firstBlock = matchingBlockIndices.firstOrNull()
                            if (firstBlock != null) {
                                val titleOffset = if (note.title.isNotBlank()) 1 else 0
                                scope.launch { previewListState.animateScrollToItem(firstBlock + titleOffset) }
                            }
                        }
                    },
                    onPrevMatch = {
                        if (findMatchOffsets.isNotEmpty()) {
                            val next = (currentMatchIdx - 1 + findMatchOffsets.size) % findMatchOffsets.size
                            currentMatchIdx = next
                            if (!state.isEditingNote && matchingBlockIndices.isNotEmpty()) {
                                val bIdx = matchingBlockIndices[next % matchingBlockIndices.size]
                                val titleOffset = if (note.title.isNotBlank()) 1 else 0
                                scope.launch { previewListState.animateScrollToItem(bIdx + titleOffset) }
                            }
                        }
                    },
                    onNextMatch = {
                        if (findMatchOffsets.isNotEmpty()) {
                            val next = (currentMatchIdx + 1) % findMatchOffsets.size
                            currentMatchIdx = next
                            if (!state.isEditingNote && matchingBlockIndices.isNotEmpty()) {
                                val bIdx = matchingBlockIndices[next % matchingBlockIndices.size]
                                val titleOffset = if (note.title.isNotBlank()) 1 else 0
                                scope.launch { previewListState.animateScrollToItem(bIdx + titleOffset) }
                            }
                        }
                    },
                    onReplaceOne = { replacement ->
                        if (findMatchOffsets.isNotEmpty()) {
                            val safeIdx = currentMatchIdx.coerceIn(0, findMatchOffsets.lastIndex)
                            val start = findMatchOffsets[safeIdx]
                            val end = (start + findQuery.trim().length).coerceAtMost(note.body.length)
                            val updated = note.body.substring(0, start) + replacement + note.body.substring(end)
                            viewModel.onActiveNoteEdited(newBody = updated)
                        }
                    },
                    onReplaceAll = { replacement ->
                        val q = findQuery.trim()
                        if (q.isNotEmpty()) {
                            val count = findMatchOffsets.size
                            val updated = note.body.replace(q, replacement, ignoreCase = true)
                            viewModel.onActiveNoteEdited(newBody = updated)
                            viewModel.showMessage("已替换全部 $count 处匹配")
                        }
                    },
                    onClose = {
                        showFindBar = false
                        findQuery = ""
                    },
                )
            }

            Box(modifier = Modifier.weight(1f)) {
                if (!state.isEditingNote) {
                    MarkdownPreviewPane(
                        title = note.title,
                        markdown = note.body,
                        baseFontSizeSp = state.settings.editorFontSize,
                        resourceDownloadMode = state.settings.syncResourceDownloadMode,
                        lazyListState = previewListState,
                        findQuery = findQuery,
                        enableMathSvg = state.settings.markdown.katex,
                        enableMermaidSvg = state.settings.markdown.mermaid,
                        onToggleTaskLine = { lineIdx ->
                            val nextBody = MarkdownBlocks.toggleTaskAtLine(note.body, lineIdx)
                            viewModel.onActiveNoteEdited(newBody = nextBody)
                        },
                        onLinkClick = ::handleLinkClicked,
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
                                onPickAttachmentFile = ::launchFileAttachmentPicker,
                                onRequestInsertNoteLink = { showInsertNoteLinkSheet = true },
                                findQuery = findQuery,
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
                                onPickAttachmentFile = ::launchFileAttachmentPicker,
                                onRequestInsertNoteLink = { showInsertNoteLinkSheet = true },
                                findQuery = findQuery,
                            )
                        }
                    }
                }
            }
        }
    }

    // Image Compression Ask Dialog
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
                                .onSuccess(::appendSnippetToBody)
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
                                    .onSuccess(::appendSnippetToBody)
                                    .onFailure { viewModel.showMessage("插入图片失败：${it.message}") }
                            }
                        },
                    ) { Text("原图插入") }
                }
            },
        )
    }

    // WikiLink create-on-click prompt
    missingWikiLinkToCreate?.let { newTitle ->
        AlertDialog(
            onDismissRequest = { missingWikiLinkToCreate = null },
            title = { Text("新建双链笔记") },
            text = { Text("尚未存在标题为「$newTitle」的笔记，是否立即创建并打开？") },
            confirmButton = {
                TextButton(
                    onClick = {
                        missingWikiLinkToCreate = null
                        viewModel.createNewNote(
                            isTodo = false,
                            targetFolderId = note.parentId,
                            initialTitle = newTitle,
                        )
                    },
                ) { Text("立即新建") }
            },
            dismissButton = {
                TextButton(onClick = { missingWikiLinkToCreate = null }) { Text("取消") }
            },
        )
    }

    if (showOutlineSheet) {
        OutlineAndBacklinksSheet(
            note = note,
            headings = tocHeadings,
            backlinks = state.activeNoteBacklinks,
            onDismiss = { showOutlineSheet = false },
            onJumpToHeading = { heading ->
                showOutlineSheet = false
                if (state.isEditingNote) {
                    viewModel.setEditingNote(false)
                }
                val titleOffset = if (note.title.isNotBlank()) 1 else 0
                scope.launch {
                    previewListState.animateScrollToItem(heading.blockIndex + titleOffset)
                }
            },
            onOpenBacklinkNote = { targetId ->
                showOutlineSheet = false
                viewModel.openNoteById(targetId)
            },
            onCopiedLinkToast = { viewModel.showMessage("已复制本篇 Markdown 内链") },
        )
    }

    if (showInsertNoteLinkSheet) {
        InsertNoteLinkSheet(
            currentNoteId = note.id,
            allNotes = state.allNotes,
            folderPaths = state.folderPaths,
            onDismiss = { showInsertNoteLinkSheet = false },
            onInsertLink = { linkMd ->
                showInsertNoteLinkSheet = false
                appendSnippetToBody(linkMd)
                viewModel.showMessage("已插入内部笔记链接")
            },
        )
    }

    if (showRevisionsSheet) {
        RevisionHistoryDiffSheet(
            currentNote = note,
            revisions = state.activeNoteRevisions,
            viewModel = viewModel,
            onDismiss = { showRevisionsSheet = false },
            onRestoreRevision = { revId ->
                showRevisionsSheet = false
                viewModel.restoreRevisionToActiveNote(revId)
            },
        )
    }

    if (showConflictCompareSheet) {
        ConflictCompareSheet(
            conflictNote = note,
            viewModel = viewModel,
            onDismiss = { showConflictCompareSheet = false },
            onKeepBoth = {
                showConflictCompareSheet = false
                viewModel.resolveActiveConflictAsNormalNote()
            },
            onOverwriteOriginal = {
                showConflictCompareSheet = false
                viewModel.overwriteOriginalWithActiveConflict()
            },
        )
    }

    if (showShareSheet) {
        PublicShareSheet(
            serverUrl = state.settings.serverUrl,
            isServerLoggedIn = isServerLoggedIn,
            shares = state.activeNoteShares,
            viewModel = viewModel,
            onDismiss = { showShareSheet = false },
        )
    }

    if (showInfoSheet) {
        NoteInfoPropertiesSheet(
            note = note,
            folderPath = folderLabel,
            showCompletionChart = state.settings.showCheckboxCompletionChart,
            onSaveSourceUrl = { newUrl ->
                viewModel.updateActiveNoteMeta(sourceUrl = newUrl, updateSourceUrl = true)
                viewModel.showMessage("已更新来源网址")
            },
            onCopiedToast = { viewModel.showMessage(it) },
            onDismiss = { showInfoSheet = false },
        )
    }

    if (showSaveTemplateDialog) {
        var tplName by remember(note.title) { mutableStateOf(note.title) }
        var syncedTpl by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { showSaveTemplateDialog = false },
            title = { Text("存为笔记模板") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = tplName,
                        onValueChange = { tplName = it },
                        label = { Text("模板名称") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = syncedTpl,
                            onClick = { syncedTpl = true },
                            label = { Text("跨设备同步模板 (#template)") },
                        )
                        FilterChip(
                            selected = !syncedTpl,
                            onClick = { syncedTpl = false },
                            label = { Text("仅本机") },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.saveActiveNoteAsTemplate(tplName, synced = syncedTpl)
                        showSaveTemplateDialog = false
                    },
                ) { Text("保存模板") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveTemplateDialog = false }) { Text("取消") }
            },
        )
    }

    if (showExportSingleDialog) {
        val baseTitle = note.title.ifBlank { "note" }.replace(Regex("""[\\/:*?"<>|]"""), "_")
        AlertDialog(
            onDismissRequest = { showExportSingleDialog = false },
            title = { Text("导出当前笔记") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        Triple("md", "Markdown 文件 (.md)", "$baseTitle.md"),
                        Triple("md_fm", "Markdown + Front Matter (.md)", "$baseTitle.md"),
                        Triple("html", "独立网页文件 (.html)", "$baseTitle.html"),
                        Triple("jex", "Joplin 归档包 (.jex，含附件)", "$baseTitle.jex"),
                    ).forEach { (fmt, label, suggestedName) ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showExportSingleDialog = false
                                    pendingExportFormat = fmt
                                    singleNoteExportLauncher.launch(suggestedName)
                                },
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showExportSingleDialog = false }) { Text("取消") }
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
                            if (!folder.icon.isNullOrBlank()) {
                                Text(folder.icon, modifier = Modifier.padding(end = 12.dp))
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
