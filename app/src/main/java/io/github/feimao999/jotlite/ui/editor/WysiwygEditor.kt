@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.feimao999.jotlite.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.BorderColor
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.FormatStrikethrough
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Title
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.feimao999.jotlite.ui.theme.LocalJotColors

private data class EditingTableTarget(
    val table: MdBlock.Table,
    val rowIndex: Int, // -1 means editing headers
)

private class ActiveBlockFormattingHandle(
    val toggleBold: () -> Unit,
    val toggleItalic: () -> Unit,
    val toggleHighlight: () -> Unit,
    val toggleUnderline: () -> Unit,
    val toggleStrike: () -> Unit,
)

@Composable
fun WysiwygEditorPane(
    title: String,
    markdown: String,
    baseFontSizeSp: Int,
    resourceDownloadMode: String,
    onTitleChange: (String) -> Unit,
    onMarkdownChange: (String) -> Unit,
    onPickGalleryImage: () -> Unit,
    onTakeCameraPhoto: () -> Unit,
    onPickAttachmentFile: () -> Unit = {},
    onRequestInsertNoteLink: () -> Unit = {},
    findQuery: String = "",
    modifier: Modifier = Modifier,
) {
    val blocks = remember(markdown) { MarkdownBlocks.parse(markdown) }
    val fontSize = baseFontSizeSp.coerceIn(13, 24).sp
    var focusedBlockIndex by remember { mutableIntStateOf(-1) }
    var activeHandle by remember { mutableStateOf<ActiveBlockFormattingHandle?>(null) }
    var editingTableTarget by remember { mutableStateOf<EditingTableTarget?>(null) }
    var showNewTableDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Note Title Input
            BasicTextField(
                value = title,
                onValueChange = onTitleChange,
                textStyle = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                decorationBox = { inner ->
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (title.isEmpty()) {
                            Text(
                                text = "输入笔记标题...",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            )
                        }
                        inner()
                    }
                },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            if (blocks.isEmpty()) {
                VisualInlineEditorField(
                    rawMarkdownInline = "",
                    placeholder = "点击输入正文（所见即所得，隐藏 Markdown 符号）...",
                    textStyle = TextStyle(
                        fontSize = fontSize,
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = fontSize * 1.55f,
                    ),
                    findQuery = findQuery,
                    onFocusAcquired = { handle ->
                        focusedBlockIndex = 0
                        activeHandle = handle
                    },
                    onCommitInline = { newInline ->
                        onMarkdownChange(newInline)
                    },
                )
            } else {
                blocks.forEachIndexed { index, block ->
                    WysiwygBlockItem(
                        block = block,
                        baseFontSize = fontSize,
                        resourceDownloadMode = resourceDownloadMode,
                        findQuery = findQuery,
                        onFocusAcquired = { handle ->
                            focusedBlockIndex = index
                            activeHandle = handle
                        },
                        onReplaceBlock = { replacement ->
                            val updated = MarkdownBlocks.replaceLineRange(
                                markdown,
                                block.startLine,
                                block.endLine,
                                replacement,
                            )
                            onMarkdownChange(updated)
                        },
                        onToggleTask = {
                            onMarkdownChange(MarkdownBlocks.toggleTaskAtLine(markdown, block.startLine))
                        },
                        onEditTableRow = { tbl, rIdx ->
                            editingTableTarget = EditingTableTarget(tbl, rIdx)
                        },
                        onAddTableRow = { tbl ->
                            val newRow = List(tbl.headers.size) { "" }
                            val updatedRows = tbl.rows + listOf(newRow)
                            val serialized = MarkdownBlocks.serializeTable(tbl.headers, tbl.alignments, updatedRows)
                            val updatedMd = MarkdownBlocks.replaceLineRange(
                                markdown,
                                tbl.startLine,
                                tbl.endLine,
                                serialized,
                            )
                            onMarkdownChange(updatedMd)
                            val reparsed = MarkdownBlocks.parse(updatedMd)
                                .filterIsInstance<MdBlock.Table>()
                                .firstOrNull { it.startLine == tbl.startLine }
                            if (reparsed != null) {
                                editingTableTarget = EditingTableTarget(reparsed, reparsed.rows.lastIndex)
                            }
                        },
                        onAddTableColumn = { tbl ->
                            val newColName = "列${tbl.headers.size + 1}"
                            val nextHeaders = tbl.headers + newColName
                            val nextAligns = tbl.alignments + TableAlign.LEFT
                            val nextRows = tbl.rows.map { it + "" }
                            val serialized = MarkdownBlocks.serializeTable(nextHeaders, nextAligns, nextRows)
                            onMarkdownChange(
                                MarkdownBlocks.replaceLineRange(markdown, tbl.startLine, tbl.endLine, serialized),
                            )
                        },
                    )
                }

                val lastBlock = blocks.lastOrNull()
                if (lastBlock is MdBlock.Table ||
                    lastBlock is MdBlock.ImageAttachment ||
                    lastBlock is MdBlock.HorizontalRule ||
                    lastBlock is MdBlock.CodeBlock ||
                    lastBlock is MdBlock.MathBlock
                ) {
                    TextButton(
                        onClick = {
                            val next = if (markdown.endsWith("\n\n")) "${markdown}新段落" else "$markdown\n\n"
                            onMarkdownChange(next + " ")
                        },
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("在下方继续输入文字段落")
                    }
                }
            }

            Spacer(Modifier.height(48.dp))
        }

        // Bottom WYSIWYG Formatting Bar docked above soft keyboard
        Surface(
            tonalElevation = 3.dp,
            shadowElevation = 4.dp,
            color = MaterialTheme.colorScheme.surface,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                IconButton(onClick = { activeHandle?.toggleBold?.invoke() }) {
                    Icon(Icons.Default.FormatBold, contentDescription = "粗体")
                }
                IconButton(onClick = { activeHandle?.toggleItalic?.invoke() }) {
                    Icon(Icons.Default.FormatItalic, contentDescription = "斜体")
                }
                IconButton(onClick = { activeHandle?.toggleHighlight?.invoke() }) {
                    Icon(
                        imageVector = Icons.Default.BorderColor,
                        contentDescription = "高亮",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                IconButton(onClick = { activeHandle?.toggleUnderline?.invoke() }) {
                    Icon(Icons.Default.FormatUnderlined, contentDescription = "下划线")
                }
                IconButton(onClick = { activeHandle?.toggleStrike?.invoke() }) {
                    Icon(Icons.Default.FormatStrikethrough, contentDescription = "删除线")
                }
                IconButton(onClick = {
                    val appended = appendBlockAtEnd(markdown, "## 新标题")
                    onMarkdownChange(appended)
                }) {
                    Icon(Icons.Default.Title, contentDescription = "插入标题")
                }
                IconButton(onClick = {
                    val appended = appendBlockAtEnd(markdown, "- [ ] 待办项")
                    onMarkdownChange(appended)
                }) {
                    Icon(Icons.Default.CheckBoxOutlineBlank, contentDescription = "插入待办项")
                }
                IconButton(onClick = {
                    val appended = appendBlockAtEnd(markdown, "- 列表项")
                    onMarkdownChange(appended)
                }) {
                    Icon(Icons.Default.FormatListBulleted, contentDescription = "插入列表")
                }
                IconButton(onClick = { showNewTableDialog = true }) {
                    Icon(Icons.Default.TableChart, contentDescription = "插入表格")
                }
                IconButton(onClick = {
                    val appended = appendBlockAtEnd(markdown, "```\n代码\n```")
                    onMarkdownChange(appended)
                }) {
                    Icon(Icons.Default.Code, contentDescription = "插入代码块")
                }
                IconButton(onClick = {
                    val appended = appendBlockAtEnd(markdown, "$$\nE = mc^2\n$$")
                    onMarkdownChange(appended)
                }) {
                    Icon(Icons.Default.Functions, contentDescription = "插入数学公式")
                }
                IconButton(onClick = {
                    val appended = appendBlockAtEnd(markdown, "---")
                    onMarkdownChange(appended)
                }) {
                    Icon(Icons.Default.HorizontalRule, contentDescription = "插入分割线")
                }
                IconButton(onClick = onRequestInsertNoteLink) {
                    Icon(Icons.Default.Link, contentDescription = "链接到其他笔记")
                }
                IconButton(onClick = onPickAttachmentFile) {
                    Icon(Icons.Default.AttachFile, contentDescription = "插入文件附件")
                }
                IconButton(onClick = onPickGalleryImage) {
                    Icon(Icons.Default.Image, contentDescription = "从相册插图")
                }
                IconButton(onClick = onTakeCameraPhoto) {
                    Icon(Icons.Default.CameraAlt, contentDescription = "拍照插图")
                }
            }
        }
    }

    editingTableTarget?.let { target ->
        TableRowFormBottomSheet(
            table = target.table,
            rowIndex = target.rowIndex,
            onDismiss = { editingTableTarget = null },
            onSaveTable = { newHeaders, newAligns, newRows ->
                val serialized = MarkdownBlocks.serializeTable(
                    headers = newHeaders,
                    alignments = newAligns,
                    rows = newRows,
                )
                val updated = MarkdownBlocks.replaceLineRange(
                    markdown,
                    target.table.startLine,
                    target.table.endLine,
                    serialized,
                )
                onMarkdownChange(updated)
                editingTableTarget = null
            },
        )
    }

    if (showNewTableDialog) {
        InsertTableDialog(
            onDismiss = { showNewTableDialog = false },
            onInsert = { cols, headers ->
                showNewTableDialog = false
                val hdrs = headers.ifEmpty { (1..cols).map { "列$it" } }
                val aligns = List(hdrs.size) { TableAlign.LEFT }
                val firstRow = List(hdrs.size) { "" }
                val tableMd = MarkdownBlocks.serializeTable(hdrs, aligns, listOf(firstRow))
                onMarkdownChange(appendBlockAtEnd(markdown, tableMd))
            },
        )
    }
}

@Composable
private fun WysiwygBlockItem(
    block: MdBlock,
    baseFontSize: TextUnit,
    resourceDownloadMode: String,
    findQuery: String,
    onFocusAcquired: (ActiveBlockFormattingHandle?) -> Unit,
    onReplaceBlock: (String) -> Unit,
    onToggleTask: () -> Unit,
    onEditTableRow: (MdBlock.Table, Int) -> Unit,
    onAddTableRow: (MdBlock.Table) -> Unit,
    onAddTableColumn: (MdBlock.Table) -> Unit,
) {
    val extraColors = LocalJotColors.current
    val onSurface = MaterialTheme.colorScheme.onSurface
    val primary = MaterialTheme.colorScheme.primary

    when (block) {
        is MdBlock.BlankSpacer -> {
            Spacer(Modifier.height(14.dp))
        }

        is MdBlock.HorizontalRule -> {
            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = 6.dp),
            )
        }

        is MdBlock.Heading -> {
            val scale = when (block.level) {
                1 -> 1.45f
                2 -> 1.28f
                3 -> 1.15f
                else -> 1.05f
            }
            val hashes = "#".repeat(block.level)
            VisualInlineEditorField(
                rawMarkdownInline = block.rawInline,
                placeholder = "标题...",
                textStyle = TextStyle(
                    fontSize = baseFontSize * scale,
                    fontWeight = FontWeight.Bold,
                    color = onSurface,
                    lineHeight = baseFontSize * scale * 1.35f,
                ),
                findQuery = findQuery,
                onFocusAcquired = onFocusAcquired,
                onCommitInline = { newInline ->
                    onReplaceBlock("$hashes ${newInline.replace('\n', ' ')}")
                },
            )
        }

        is MdBlock.Paragraph -> {
            VisualInlineEditorField(
                rawMarkdownInline = block.rawInline,
                placeholder = "输入正文...",
                textStyle = TextStyle(
                    fontSize = baseFontSize,
                    color = onSurface,
                    lineHeight = baseFontSize * 1.55f,
                ),
                findQuery = findQuery,
                onFocusAcquired = onFocusAcquired,
                onCommitInline = { newInline ->
                    onReplaceBlock(newInline)
                },
            )
        }

        is MdBlock.FootnoteDef -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = "[${block.label}]: ",
                    style = TextStyle(
                        fontSize = (baseFontSize.value - 1f).sp,
                        fontWeight = FontWeight.SemiBold,
                        color = primary,
                    ),
                )
                VisualInlineEditorField(
                    rawMarkdownInline = block.rawInline,
                    placeholder = "脚注内容...",
                    textStyle = TextStyle(
                        fontSize = (baseFontSize.value - 1f).sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = (baseFontSize.value * 1.4f).sp,
                    ),
                    findQuery = findQuery,
                    onFocusAcquired = onFocusAcquired,
                    onCommitInline = { newInline ->
                        onReplaceBlock("[^${block.label}]: ${newInline.replace('\n', ' ')}")
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        is MdBlock.TaskListItem -> {
            val indentPrefix = "  ".repeat(block.indent)
            val checkToken = if (block.checked) "[x]" else "[ ]"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = (block.indent * 16).dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    imageVector = if (block.checked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                    contentDescription = "切换完成状态",
                    tint = if (block.checked) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(top = 3.dp, end = 8.dp)
                        .size(20.dp)
                        .clickable { onToggleTask() },
                )
                VisualInlineEditorField(
                    rawMarkdownInline = block.rawInline,
                    placeholder = "待办事项...",
                    textStyle = TextStyle(
                        fontSize = baseFontSize,
                        color = if (block.checked) MaterialTheme.colorScheme.onSurfaceVariant else onSurface,
                        textDecoration = if (block.checked) TextDecoration.LineThrough else TextDecoration.None,
                        lineHeight = baseFontSize * 1.5f,
                    ),
                    findQuery = findQuery,
                    onFocusAcquired = onFocusAcquired,
                    onCommitInline = { newInline ->
                        onReplaceBlock("$indentPrefix- $checkToken ${newInline.replace('\n', ' ')}")
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        is MdBlock.BulletListItem -> {
            val indentPrefix = "  ".repeat(block.indent)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = (block.indent * 16).dp),
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = "•",
                    style = TextStyle(fontSize = baseFontSize, fontWeight = FontWeight.Bold, color = primary),
                    modifier = Modifier.padding(end = 8.dp),
                )
                VisualInlineEditorField(
                    rawMarkdownInline = block.rawInline,
                    placeholder = "列表项...",
                    textStyle = TextStyle(
                        fontSize = baseFontSize,
                        color = onSurface,
                        lineHeight = baseFontSize * 1.5f,
                    ),
                    findQuery = findQuery,
                    onFocusAcquired = onFocusAcquired,
                    onCommitInline = { newInline ->
                        onReplaceBlock("$indentPrefix${block.marker} ${newInline.replace('\n', ' ')}")
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        is MdBlock.OrderedListItem -> {
            val indentPrefix = "  ".repeat(block.indent)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = (block.indent * 16).dp),
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = block.numberLabel,
                    style = TextStyle(
                        fontSize = baseFontSize,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    modifier = Modifier.padding(end = 8.dp),
                )
                VisualInlineEditorField(
                    rawMarkdownInline = block.rawInline,
                    placeholder = "列表项...",
                    textStyle = TextStyle(
                        fontSize = baseFontSize,
                        color = onSurface,
                        lineHeight = baseFontSize * 1.5f,
                    ),
                    findQuery = findQuery,
                    onFocusAcquired = onFocusAcquired,
                    onCommitInline = { newInline ->
                        onReplaceBlock("$indentPrefix${block.numberLabel} ${newInline.replace('\n', ' ')}")
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        is MdBlock.Blockquote -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(extraColors.quoteBg)
                    .height(IntrinsicSize.Min),
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .fillMaxHeight()
                        .background(extraColors.quoteBar),
                )
                VisualInlineEditorField(
                    rawMarkdownInline = block.rawInline,
                    placeholder = "引用内容...",
                    textStyle = TextStyle(
                        fontSize = baseFontSize,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = baseFontSize * 1.5f,
                    ),
                    findQuery = findQuery,
                    onFocusAcquired = onFocusAcquired,
                    onCommitInline = { newInline ->
                        val quoted = newInline.split('\n').joinToString("\n") { "> $it" }
                        onReplaceBlock(quoted)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }

        is MdBlock.MathBlock -> {
            var latexText by remember(block.startLine, block.latex) { mutableStateOf(block.latex) }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(extraColors.codeBg)
                    .border(1.dp, extraColors.codeBorder, RoundedCornerShape(10.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "数学公式 (LaTeX · 实时预览)",
                    style = MaterialTheme.typography.labelSmall,
                    color = primary,
                )
                NativeMathSvgCard(
                    latex = latexText,
                    fgColor = onSurface,
                    fontSizeSp = baseFontSize.value,
                    onZoomImage = {},
                )
                BasicTextField(
                    value = latexText,
                    onValueChange = { next ->
                        latexText = next
                        onReplaceBlock("$$\n$next\n$$")
                    },
                    textStyle = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = (baseFontSize.value - 1.5f).coerceAtLeast(12f).sp,
                        color = onSurface,
                        lineHeight = 20.sp,
                    ),
                    cursorBrush = SolidColor(primary),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        is MdBlock.CodeBlock -> {
            var codeText by remember(block.startLine, block.code) { mutableStateOf(block.code) }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(extraColors.codeBg)
                    .border(1.dp, extraColors.codeBorder, RoundedCornerShape(10.dp))
                    .padding(12.dp),
            ) {
                Text(
                    text = block.language.ifBlank { "代码块" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                BasicTextField(
                    value = codeText,
                    onValueChange = { next ->
                        codeText = next
                        onReplaceBlock("```${block.language}\n$next\n```")
                    },
                    textStyle = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = (baseFontSize.value - 1.5f).coerceAtLeast(12f).sp,
                        color = onSurface,
                        lineHeight = 20.sp,
                    ),
                    cursorBrush = SolidColor(primary),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        is MdBlock.ImageAttachment -> {
            RenderPreviewBlock(
                block = block,
                baseFontSize = baseFontSize,
                resourceDownloadMode = resourceDownloadMode,
                onToggleTaskLine = {},
                onLinkClick = {},
                onZoomImage = {},
                onCopiedToast = {},
            )
        }

        is MdBlock.Table -> {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "点按任意一行可弹窗编辑单元格与表结构",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                NativeScrollableTable(
                    table = block,
                    baseFontSize = baseFontSize,
                    onLinkClick = {},
                    onRowClick = { rowIdx -> onEditTableRow(block, rowIdx) },
                    findQuery = findQuery,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(onClick = { onAddTableRow(block) }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("新增一行")
                    }
                    TextButton(onClick = { onAddTableColumn(block) }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("新增一列")
                    }
                    TextButton(onClick = { onEditTableRow(block, -1) }) {
                        Text("编辑表头/删列")
                    }
                }
            }
        }
    }
}

@Composable
private fun VisualInlineEditorField(
    rawMarkdownInline: String,
    placeholder: String,
    textStyle: TextStyle,
    findQuery: String,
    onFocusAcquired: (ActiveBlockFormattingHandle?) -> Unit,
    onCommitInline: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    val extraColors = LocalJotColors.current

    var richDoc by remember(rawMarkdownInline) {
        mutableStateOf(RichSpanCodec.decodeInline(rawMarkdownInline))
    }
    var tfv by remember(rawMarkdownInline) {
        mutableStateOf(TextFieldValue(text = richDoc.plainText, selection = TextRange(richDoc.plainText.length)))
    }

    val visualTransformation = remember(richDoc, primary, extraColors, findQuery) {
        VisualTransformation { _ ->
            TransformedText(
                text = richDoc.toAnnotatedString(primary, extraColors, findQuery),
                offsetMapping = OffsetMapping.Identity,
            )
        }
    }

    fun applyToggle(
        selector: (InlineCharStyle) -> Boolean,
        transform: (InlineCharStyle, Boolean) -> InlineCharStyle,
    ) {
        val sel = tfv.selection
        if (sel.collapsed) return
        val updatedDoc = RichSpanCodec.toggleStyleRange(
            doc = richDoc,
            selStart = sel.start,
            selEnd = sel.end,
            transform = transform,
            selector = selector,
        )
        richDoc = updatedDoc
        onCommitInline(RichSpanCodec.encodeToMarkdown(updatedDoc))
    }

    val handle = remember(rawMarkdownInline, onCommitInline) {
        ActiveBlockFormattingHandle(
            toggleBold = { applyToggle({ it.bold }, { st, v -> st.copy(bold = v) }) },
            toggleItalic = { applyToggle({ it.italic }, { st, v -> st.copy(italic = v) }) },
            toggleHighlight = { applyToggle({ it.highlight }, { st, v -> st.copy(highlight = v) }) },
            toggleUnderline = { applyToggle({ it.underline }, { st, v -> st.copy(underline = v) }) },
            toggleStrike = { applyToggle({ it.strike }, { st, v -> st.copy(strike = v) }) },
        )
    }

    BasicTextField(
        value = tfv,
        onValueChange = { nextVal ->
            val textChanged = nextVal.text != tfv.text
            tfv = nextVal
            if (textChanged) {
                val updatedDoc = RichSpanCodec.applyTextDiff(richDoc, nextVal.text, activeTypingStyle = null)
                richDoc = updatedDoc
                onCommitInline(RichSpanCodec.encodeToMarkdown(updatedDoc))
            }
        },
        textStyle = textStyle,
        cursorBrush = SolidColor(primary),
        visualTransformation = visualTransformation,
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { st ->
                if (st.isFocused) {
                    onFocusAcquired(handle)
                }
            },
        decorationBox = { inner ->
            Box(modifier = Modifier.fillMaxWidth()) {
                if (tfv.text.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = textStyle.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        ),
                    )
                }
                inner()
            }
        },
    )
}

@Composable
private fun TableRowFormBottomSheet(
    table: MdBlock.Table,
    rowIndex: Int, // -1 = edit headers
    onDismiss: () -> Unit,
    onSaveTable: (List<String>, List<TableAlign>, List<List<String>>) -> Unit,
) {
    val isHeader = rowIndex < 0
    val colCount = table.headers.size.coerceAtLeast(1)
    val initialValues = remember(table, rowIndex) {
        if (isHeader) {
            table.headers.map { MarkdownBlocks.cellToEditableMultiline(it) }
        } else {
            val row = table.rows.getOrElse(rowIndex) { List(colCount) { "" } }
            (0 until colCount).map { idx ->
                MarkdownBlocks.cellToEditableMultiline(row.getOrElse(idx) { "" })
            }
        }
    }
    val cellInputs = remember(table, rowIndex) {
        mutableStateListOf<String>().apply { addAll(initialValues) }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isHeader) "编辑表格表头与列" else "编辑表格第 ${rowIndex + 1} 行",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                if (!isHeader && table.rows.size > 1) {
                    IconButton(
                        onClick = {
                            val nextRows = table.rows.toMutableList().also { it.removeAt(rowIndex) }
                            onSaveTable(table.headers, table.alignments, nextRows)
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "删除本行",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            if (!isHeader) {
                Text(
                    text = "提示：直接按回车即可在单元格内换行（保存时自动转换为表格安全的 <br>）",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            for (colIdx in 0 until cellInputs.size) {
                val label = if (isHeader) {
                    "第 ${colIdx + 1} 列表头名称"
                } else {
                    table.headers.getOrElse(colIdx) { "" }.ifBlank { "第 ${colIdx + 1} 列" }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OutlinedTextField(
                        value = cellInputs.getOrElse(colIdx) { "" },
                        onValueChange = { cellInputs[colIdx] = it },
                        label = { Text(label) },
                        singleLine = isHeader,
                        minLines = 1,
                        maxLines = if (isHeader) 1 else 6,
                        modifier = Modifier.weight(1f),
                    )
                    if (isHeader && table.headers.size > 1 && cellInputs.size == table.headers.size) {
                        IconButton(
                            onClick = {
                                val nextHeaders = table.headers.filterIndexed { i, _ -> i != colIdx }
                                val nextAligns = table.alignments.filterIndexed { i, _ -> i != colIdx }
                                val nextRows = table.rows.map { r -> r.filterIndexed { i, _ -> i != colIdx } }
                                onSaveTable(nextHeaders, nextAligns, nextRows)
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "删除此列",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }

            if (!isHeader) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            val editedRow = cellInputs.toList()
                            val nextRows = table.rows.toMutableList().apply {
                                set(rowIndex, editedRow)
                                add(rowIndex + 1, List(colCount) { "" })
                            }
                            onSaveTable(table.headers, table.alignments, nextRows)
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("保存并在下方插一行")
                    }
                    Button(
                        onClick = {
                            val editedRow = cellInputs.toList()
                            val nextRows = table.rows.toMutableList().apply {
                                set(rowIndex, editedRow)
                            }
                            onSaveTable(table.headers, table.alignments, nextRows)
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("保存本行")
                    }
                }
            } else {
                Button(
                    onClick = {
                        onSaveTable(cellInputs.toList(), table.alignments, table.rows)
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("保存表头")
                }
            }
        }
    }
}

@Composable
private fun InsertTableDialog(
    onDismiss: () -> Unit,
    onInsert: (Int, List<String>) -> Unit,
) {
    var colCount by remember { mutableIntStateOf(3) }
    var headerCsv by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("插入 Markdown 表格") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("列数：")
                    (2..6).forEach { n ->
                        OutlinedButton(
                            onClick = { colCount = n },
                        ) {
                            Text(
                                text = "$n",
                                fontWeight = if (colCount == n) FontWeight.Bold else FontWeight.Normal,
                                color = if (colCount == n) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = headerCsv,
                    onValueChange = { headerCsv = it },
                    label = { Text("可选：表头（逗号分隔，如 单词,读音,释义）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val parsed = headerCsv
                        .split(',', '，')
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                    val finalCols = if (parsed.isNotEmpty()) parsed.size else colCount
                    onInsert(finalCols, parsed)
                },
            ) { Text("插入表格") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

private fun appendBlockAtEnd(markdown: String, block: String): String {
    val trimmed = markdown.trimEnd()
    return if (trimmed.isEmpty()) block else "$trimmed\n\n$block"
}
