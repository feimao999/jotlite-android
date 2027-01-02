@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.github.feimao999.jotlite.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.feimao999.jotlite.model.BacklinkRef
import io.github.feimao999.jotlite.model.Note
import io.github.feimao999.jotlite.model.NoteSummary
import io.github.feimao999.jotlite.model.Revision
import io.github.feimao999.jotlite.model.RevisionSummary
import io.github.feimao999.jotlite.model.ShareInfo
import io.github.feimao999.jotlite.ui.MainViewModel
import io.github.feimao999.jotlite.ui.editor.TocHeading
import io.github.feimao999.jotlite.util.DiffAndStatsUtils
import io.github.feimao999.jotlite.util.DiffLine
import io.github.feimao999.jotlite.util.DiffOp
import io.github.feimao999.jotlite.util.TimeFormatters

@Composable
fun InNoteFindReplaceBar(
    query: String,
    matchCount: Int,
    currentMatchIndex: Int,
    onQueryChange: (String) -> Unit,
    onPrevMatch: () -> Unit,
    onNextMatch: () -> Unit,
    onReplaceOne: (String) -> Unit,
    onReplaceAll: (String) -> Unit,
    onClose: () -> Unit,
) {
    var showReplaceRow by remember { mutableStateOf(false) }
    var replaceWith by remember { mutableStateOf("") }

    Surface(
        tonalElevation = 2.dp,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = { Text("在笔记内查找...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            val label = if (matchCount == 0) "0" else "${currentMatchIndex + 1}/$matchCount"
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (matchCount == 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(end = 8.dp),
                            )
                        }
                    },
                )
                IconButton(onClick = onPrevMatch, enabled = matchCount > 0, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.ArrowUpward, contentDescription = "上一个", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onNextMatch, enabled = matchCount > 0, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.ArrowDownward, contentDescription = "下一个", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = { showReplaceRow = !showReplaceRow }, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Default.FindReplace,
                        contentDescription = "替换",
                        tint = if (showReplaceRow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "关闭查找", modifier = Modifier.size(18.dp))
                }
            }

            if (showReplaceRow) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OutlinedTextField(
                        value = replaceWith,
                        onValueChange = { replaceWith = it },
                        placeholder = { Text("替换为...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(
                        enabled = query.isNotEmpty() && matchCount > 0,
                        onClick = { onReplaceOne(replaceWith) },
                    ) { Text("替换") }
                    Button(
                        enabled = query.isNotEmpty() && matchCount > 0,
                        onClick = { onReplaceAll(replaceWith) },
                    ) { Text("全部") }
                }
            }
        }
    }
}

@Composable
fun OutlineAndBacklinksSheet(
    note: Note,
    headings: List<TocHeading>,
    backlinks: List<BacklinkRef>,
    onDismiss: () -> Unit,
    onJumpToHeading: (TocHeading) -> Unit,
    onOpenBacklinkNote: (String) -> Unit,
    onCopiedLinkToast: () -> Unit,
) {
    var tab by remember { mutableIntStateOf(0) } // 0 = TOC, 1 = Backlinks
    val clipboard = LocalClipboardManager.current

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 28.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    label = { Text("章节大纲 (${headings.size})") },
                )
                FilterChip(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    label = { Text("反向链接 (${backlinks.size})") },
                )
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = {
                        val safeTitle = note.title.ifBlank { "无标题" }
                        clipboard.setText(AnnotatedString("[$safeTitle](:/${note.id})"))
                        onCopiedLinkToast()
                    },
                ) {
                    Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("复制内链")
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            if (tab == 0) {
                if (headings.isEmpty()) {
                    Text(
                        text = "当前笔记没有包含 Markdown 标题（# ~ ######）",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp),
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                        items(headings, key = { "${it.blockIndex}_${it.startLine}" }) { h ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onJumpToHeading(h) }
                                    .padding(
                                        start = (20 + (h.level - 1) * 16).dp,
                                        end = 20.dp,
                                        top = 11.dp,
                                        bottom = 11.dp,
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "H${h.level}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(end = 8.dp),
                                )
                                Text(
                                    text = h.titlePlain,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (h.level <= 2) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        }
                    }
                }
            } else {
                if (backlinks.isEmpty()) {
                    Text(
                        text = "暂无其他笔记引用本篇笔记（可在任意笔记中点击工具栏链接图标或复制本篇内链进行双向关联）",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp),
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                        items(backlinks, key = { it.id }) { bl ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenBacklinkNote(bl.id) }
                                    .padding(horizontal = 20.dp, vertical = 12.dp),
                            ) {
                                Text(
                                    text = bl.title.ifBlank { "无标题笔记" },
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                if (bl.excerpt.isNotBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = bl.excerpt,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InsertNoteLinkSheet(
    currentNoteId: String,
    allNotes: List<NoteSummary>,
    folderPaths: Map<String, String>,
    onDismiss: () -> Unit,
    onInsertLink: (String) -> Unit,
) {
    var filter by remember { mutableStateOf("") }
    var useWikiSyntax by remember { mutableStateOf(false) }

    val candidates = remember(filter, allNotes, currentNoteId) {
        val q = filter.trim().lowercase()
        allNotes
            .filter { it.id != currentNoteId }
            .filter { q.isEmpty() || it.title.lowercase().contains(q) || it.excerpt.lowercase().contains(q) }
            .take(80)
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "链接到其他笔记",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                FilterChip(
                    selected = !useWikiSyntax,
                    onClick = { useWikiSyntax = false },
                    label = { Text("Joplin 链接") },
                )
                Spacer(Modifier.width(6.dp))
                FilterChip(
                    selected = useWikiSyntax,
                    onClick = { useWikiSyntax = true },
                    label = { Text("[[WikiLink]]") },
                )
            }

            OutlinedTextField(
                value = filter,
                onValueChange = { filter = it },
                placeholder = { Text("搜索目标笔记标题...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            )

            LazyColumn(modifier = Modifier.height(300.dp)) {
                items(candidates, key = { it.id }) { item ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val title = item.title.ifBlank { "无标题" }
                                val md = if (useWikiSyntax) "[[$title]]" else "[$title](:/${item.id})"
                                onInsertLink(md)
                            }
                            .padding(horizontal = 20.dp, vertical = 11.dp),
                    ) {
                        Text(
                            text = item.title.ifBlank { "无标题" },
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val fp = item.parentId?.let { folderPaths[it] }
                        if (!fp.isNullOrBlank()) {
                            Text(
                                text = fp,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                }
            }
        }
    }
}

@Composable
fun RevisionHistoryDiffSheet(
    currentNote: Note,
    revisions: List<RevisionSummary>,
    viewModel: MainViewModel,
    onDismiss: () -> Unit,
    onRestoreRevision: (String) -> Unit,
) {
    var selectedRevId by remember(revisions) { mutableStateOf(revisions.firstOrNull()?.id) }
    var loadedRev by remember { mutableStateOf<Revision?>(null) }
    var loading by remember { mutableStateOf(false) }
    var viewMode by remember { mutableIntStateOf(0) } // 0 = LCS Diff, 1 = Full Snapshot Body

    LaunchedEffect(selectedRevId) {
        val rid = selectedRevId ?: return@LaunchedEffect
        loading = true
        viewModel.loadRevisionDetail(rid)
            .onSuccess { loadedRev = it }
        loading = false
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "历史版本与差异对比 (${revisions.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(onClick = { viewModel.createManualSnapshotForActiveNote() }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("创建快照")
                }
            }

            if (revisions.isEmpty()) {
                Text(
                    text = "当前笔记尚无历史快照，可点击右上角「创建快照」随时备份当前版本。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            } else {
                // Horizontal revision selector chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    revisions.forEach { rev ->
                        FilterChip(
                            selected = rev.id == selectedRevId,
                            onClick = { selectedRevId = rev.id },
                            label = {
                                Text("${TimeFormatters.formatCompact(rev.createdTime)} (${rev.bodyLen}B)")
                            },
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = viewMode == 0,
                        onClick = { viewMode = 0 },
                        label = { Text("差异对比 (历史 → 当前)") },
                    )
                    FilterChip(
                        selected = viewMode == 1,
                        onClick = { viewMode = 1 },
                        label = { Text("查看历史全文") },
                    )
                    Spacer(Modifier.weight(1f))
                    selectedRevId?.let { rid ->
                        Button(onClick = { onRestoreRevision(rid) }) {
                            Text("恢复此版")
                        }
                    }
                }

                if (loading) {
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    }
                } else {
                    val rev = loadedRev
                    if (rev != null) {
                        if (viewMode == 0) {
                            val diffLines = remember(rev.body, currentNote.body) {
                                DiffAndStatsUtils.computeLineDiff(rev.body, currentNote.body)
                            }
                            UnifiedDiffBox(diffLines = diffLines)
                        } else {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(280.dp),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .verticalScroll(rememberScrollState())
                                        .padding(12.dp),
                                ) {
                                    Text(
                                        text = rev.title.ifBlank { "无标题" },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                                    Text(
                                        text = rev.body,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ConflictCompareSheet(
    conflictNote: Note,
    viewModel: MainViewModel,
    onDismiss: () -> Unit,
    onKeepBoth: () -> Unit,
    onOverwriteOriginal: () -> Unit,
) {
    var origNote by remember { mutableStateOf<Note?>(null) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(conflictNote.conflictOriginalId) {
        val oid = conflictNote.conflictOriginalId
        if (!oid.isNullOrBlank()) {
            viewModel.loadConflictOriginalNote(oid).onSuccess { origNote = it }
        }
        loading = false
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "对比同步冲突差异（原笔记 → 此冲突副本）",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            when {
                loading -> CircularProgressIndicator(modifier = Modifier.size(24.dp))
                origNote == null -> Text(
                    text = "未能定位关联的原笔记（可能已被删除），建议点击「保留为独立笔记」直接解除冲突状态。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                else -> {
                    val diff = remember(origNote?.body, conflictNote.body) {
                        DiffAndStatsUtils.computeLineDiff(origNote?.body.orEmpty(), conflictNote.body)
                    }
                    UnifiedDiffBox(diffLines = diff)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onKeepBoth,
                    modifier = Modifier.weight(1f),
                ) { Text("保留为独立笔记") }
                if (origNote != null) {
                    Button(
                        onClick = onOverwriteOriginal,
                        modifier = Modifier.weight(1f),
                    ) { Text("用此副本覆盖原笔记") }
                }
            }
        }
    }
}

@Composable
private fun UnifiedDiffBox(diffLines: List<DiffLine>) {
    val addedCount = remember(diffLines) { diffLines.count { it.op == DiffOp.INSERT } }
    val removedCount = remember(diffLines) { diffLines.count { it.op == DiffOp.DELETE } }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "变更统计：+$addedCount 行新增  /  -$removedCount 行移除",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
            modifier = Modifier
                .fillMaxWidth()
                .height(270.dp),
        ) {
            if (addedCount == 0 && removedCount == 0) {
                Box(contentAlignment = Alignment.Center) {
                    Text("两版正文内容完全一致", style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                LazyColumn(modifier = Modifier.padding(vertical = 6.dp)) {
                    items(diffLines.size) { idx ->
                        val line = diffLines[idx]
                        val bg = when (line.op) {
                            DiffOp.INSERT -> Color(0x3322C55E)
                            DiffOp.DELETE -> Color(0x33EF4444)
                            DiffOp.EQUAL -> Color.Transparent
                        }
                        val prefix = when (line.op) {
                            DiffOp.INSERT -> "+ "
                            DiffOp.DELETE -> "- "
                            DiffOp.EQUAL -> "  "
                        }
                        val fg = when (line.op) {
                            DiffOp.INSERT -> Color(0xFF16A34A)
                            DiffOp.DELETE -> Color(0xFFDC2626)
                            DiffOp.EQUAL -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Text(
                            text = "$prefix${line.text}",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.5.sp,
                                lineHeight = 18.sp,
                            ),
                            color = fg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(bg)
                                .padding(horizontal = 10.dp, vertical = 1.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PublicShareSheet(
    serverUrl: String,
    isServerLoggedIn: Boolean,
    shares: List<ShareInfo>,
    viewModel: MainViewModel,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var expirySecs by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(Unit) {
        if (isServerLoggedIn) {
            viewModel.refreshActiveNoteShares()
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "发布公开只读网页分享",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )

            if (!isServerLoggedIn) {
                Text(
                    text = "公开网页分享需要先在「设置 → 同步目标与账号」中登录 JotLite 自建服务器（jotlite-server）。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    text = "有效期设置（自动上传内嵌图片，访问者无需登录即可浏览）：",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        null to "永不过期",
                        86_400L to "1 天",
                        604_800L to "7 天",
                        2_592_000L to "30 天",
                    ).forEach { (secs, label) ->
                        FilterChip(
                            selected = expirySecs == secs,
                            onClick = { expirySecs = secs },
                            label = { Text(label) },
                        )
                    }
                }

                Button(
                    onClick = {
                        viewModel.publishActiveNoteShare(expirySecs) { fullUrl ->
                            clipboard.setText(AnnotatedString(fullUrl))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("生成 / 刷新公开分享链接")
                }

                if (shares.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Text(
                        text = "当前有效分享链接 (${shares.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    val cleanBase = serverUrl.trim().trimEnd('/')
                    shares.forEach { sh ->
                        val fullUrl = if (sh.urlPath.startsWith("http")) sh.urlPath else "$cleanBase${sh.urlPath}"
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = fullUrl,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val expText = sh.expiresAt?.let { "到期：${TimeFormatters.formatCompact(it)}" } ?: "永不过期"
                                    Text(
                                        text = expText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(fullUrl))
                                        viewModel.showMessage("已复制分享链接")
                                    },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "复制", modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(fullUrl)))
                                        }
                                    },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "打开", modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = { viewModel.revokeNoteShare(sh.shareId) },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "撤销分享",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NoteInfoPropertiesSheet(
    note: Note,
    folderPath: String,
    showCompletionChart: Boolean,
    onSaveSourceUrl: (String?) -> Unit,
    onCopiedToast: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val stats = remember(note.title, note.body) {
        DiffAndStatsUtils.computeNoteStats(note.title, note.body)
    }
    var sourceUrlInput by remember(note.sourceUrl) { mutableStateOf(note.sourceUrl.orEmpty()) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "笔记统计与属性",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )

            // Stats Grid Card
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "字数：${stats.wordCount}   ·   字符：${stats.charCount}（不含空白 ${stats.nonWhitespaceChars}）",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "行数：${stats.lineCount}   ·   段落：${stats.paragraphCount}   ·   预计阅读：约 ${stats.readingMinutes} 分钟",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (stats.taskTotal > 0 && showCompletionChart) {
                        Spacer(Modifier.height(4.dp))
                        val progress = stats.taskDone.toFloat() / stats.taskTotal.toFloat()
                        Text(
                            text = "篇内任务清单完成度：${stats.taskDone} / ${stats.taskTotal} (${(progress * 100).toInt()}%)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // Metadata Info
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("所属笔记本：$folderPath", style = MaterialTheme.typography.bodySmall)
                Text("创建时间：${TimeFormatters.formatFull(note.userCreatedTime)}", style = MaterialTheme.typography.bodySmall)
                Text("更新时间：${TimeFormatters.formatFull(note.userUpdatedTime)}", style = MaterialTheme.typography.bodySmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "笔记 ID：${note.id}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = {
                            val mdLink = "[${note.title.ifBlank { "无标题" }}](:/${note.id})"
                            clipboard.setText(AnnotatedString(mdLink))
                            onCopiedToast("已复制 Markdown 内部链接")
                        },
                    ) { Text("复制内链") }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // Source URL (Clipper / Reference URL parity)
            OutlinedTextField(
                value = sourceUrlInput,
                onValueChange = { sourceUrlInput = it },
                label = { Text("来源网址 (Source URL)") },
                placeholder = { Text("https://...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                trailingIcon = {
                    if (sourceUrlInput.startsWith("http://") || sourceUrlInput.startsWith("https://")) {
                        IconButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(sourceUrlInput.trim())))
                                }
                            },
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "打开来源网页")
                        }
                    }
                },
            )
            if (sourceUrlInput.trim() != note.sourceUrl.orEmpty().trim()) {
                Button(
                    onClick = { onSaveSourceUrl(sourceUrlInput.trim().ifEmpty { null }) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("保存来源网址")
                }
            }
        }
    }
}
