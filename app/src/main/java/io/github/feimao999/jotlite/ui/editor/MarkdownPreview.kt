package io.github.feimao999.jotlite.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.decode.SvgDecoder
import coil.request.ImageRequest
import io.github.feimao999.jotlite.bridge.JotRepository
import io.github.feimao999.jotlite.model.ResourceLocalState
import io.github.feimao999.jotlite.ui.theme.LocalJotColors
import io.github.feimao999.jotlite.util.ImageCompressor
import kotlinx.coroutines.launch
import java.io.File
import java.nio.ByteBuffer

@Composable
fun MarkdownPreviewPane(
    title: String,
    markdown: String,
    baseFontSizeSp: Int,
    resourceDownloadMode: String,
    onToggleTaskLine: (Int) -> Unit,
    onLinkClick: (String) -> Unit,
    onCopiedToast: () -> Unit,
    modifier: Modifier = Modifier,
    lazyListState: LazyListState = rememberLazyListState(),
    findQuery: String = "",
    enableMathSvg: Boolean = true,
    enableMermaidSvg: Boolean = true,
) {
    val blocks = remember(markdown) { MarkdownBlocks.parse(markdown) }
    var zoomedImageModel by remember { mutableStateOf<Any?>(null) }
    val fontSize = baseFontSizeSp.coerceIn(13, 24).sp

    SelectionContainer {
        LazyColumn(
            state = lazyListState,
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (title.isNotBlank()) {
                item(key = "__note_title_hdr__") {
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold,
                                lineHeight = 30.sp,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(6.dp))
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                }
            }

            itemsIndexed(blocks, key = { idx, b -> "${idx}_${b.startLine}" }) { _, block ->
                RenderPreviewBlock(
                    block = block,
                    baseFontSize = fontSize,
                    resourceDownloadMode = resourceDownloadMode,
                    onToggleTaskLine = onToggleTaskLine,
                    onLinkClick = onLinkClick,
                    onZoomImage = { zoomedImageModel = it },
                    onCopiedToast = onCopiedToast,
                    findQuery = findQuery,
                    enableMathSvg = enableMathSvg,
                    enableMermaidSvg = enableMermaidSvg,
                )
            }
        }
    }

    zoomedImageModel?.let { model ->
        FullscreenZoomImageDialog(
            imageModel = model,
            onDismiss = { zoomedImageModel = null },
        )
    }
}

@Composable
fun RenderPreviewBlock(
    block: MdBlock,
    baseFontSize: TextUnit,
    resourceDownloadMode: String,
    onToggleTaskLine: (Int) -> Unit,
    onLinkClick: (String) -> Unit,
    onZoomImage: (Any) -> Unit,
    onCopiedToast: () -> Unit,
    onTableRowClick: ((MdBlock.Table, Int) -> Unit)? = null,
    findQuery: String = "",
    enableMathSvg: Boolean = true,
    enableMermaidSvg: Boolean = true,
) {
    val extraColors = LocalJotColors.current
    val primary = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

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
            val annotated = remember(block.rawInline, primary, extraColors, findQuery) {
                RichSpanCodec.decodeInline(block.rawInline).toAnnotatedString(primary, extraColors, findQuery)
            }
            RichInlineText(
                annotated = annotated,
                style = TextStyle(
                    fontSize = baseFontSize * scale,
                    fontWeight = FontWeight.Bold,
                    color = onSurface,
                    lineHeight = baseFontSize * scale * 1.35f,
                ),
                onLinkClick = onLinkClick,
                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
            )
        }

        is MdBlock.Paragraph -> {
            val annotated = remember(block.rawInline, primary, extraColors, findQuery) {
                RichSpanCodec.decodeInline(block.rawInline).toAnnotatedString(primary, extraColors, findQuery)
            }
            RichInlineText(
                annotated = annotated,
                style = TextStyle(
                    fontSize = baseFontSize,
                    color = onSurface,
                    lineHeight = baseFontSize * 1.55f,
                ),
                onLinkClick = onLinkClick,
            )
        }

        is MdBlock.FootnoteDef -> {
            val annotated = remember(block.rawInline, primary, extraColors, findQuery) {
                RichSpanCodec.decodeInline(block.rawInline).toAnnotatedString(primary, extraColors, findQuery)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = "[${block.label}]: ",
                    style = TextStyle(
                        fontSize = (baseFontSize.value - 1.5f).sp,
                        fontWeight = FontWeight.SemiBold,
                        color = primary,
                    ),
                )
                RichInlineText(
                    annotated = annotated,
                    style = TextStyle(
                        fontSize = (baseFontSize.value - 1f).sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = (baseFontSize.value * 1.4f).sp,
                    ),
                    onLinkClick = onLinkClick,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        is MdBlock.TaskListItem -> {
            val annotated = remember(block.rawInline, primary, extraColors, findQuery) {
                RichSpanCodec.decodeInline(block.rawInline).toAnnotatedString(primary, extraColors, findQuery)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = (block.indent * 16).dp),
                verticalAlignment = Alignment.Top,
            ) {
                DisableSelection {
                    Icon(
                        imageVector = if (block.checked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                        contentDescription = "切换任务框",
                        tint = if (block.checked) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(top = 2.dp, end = 8.dp)
                            .size(20.dp)
                            .clickable { onToggleTaskLine(block.startLine) },
                    )
                }
                RichInlineText(
                    annotated = annotated,
                    style = TextStyle(
                        fontSize = baseFontSize,
                        color = if (block.checked) MaterialTheme.colorScheme.onSurfaceVariant else onSurface,
                        textDecoration = if (block.checked) TextDecoration.LineThrough else TextDecoration.None,
                        lineHeight = baseFontSize * 1.5f,
                    ),
                    onLinkClick = onLinkClick,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        is MdBlock.BulletListItem -> {
            val annotated = remember(block.rawInline, primary, extraColors, findQuery) {
                RichSpanCodec.decodeInline(block.rawInline).toAnnotatedString(primary, extraColors, findQuery)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = (block.indent * 16).dp),
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = "•",
                    style = TextStyle(
                        fontSize = baseFontSize,
                        fontWeight = FontWeight.Bold,
                        color = primary,
                    ),
                    modifier = Modifier.padding(end = 8.dp),
                )
                RichInlineText(
                    annotated = annotated,
                    style = TextStyle(
                        fontSize = baseFontSize,
                        color = onSurface,
                        lineHeight = baseFontSize * 1.5f,
                    ),
                    onLinkClick = onLinkClick,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        is MdBlock.OrderedListItem -> {
            val annotated = remember(block.rawInline, primary, extraColors, findQuery) {
                RichSpanCodec.decodeInline(block.rawInline).toAnnotatedString(primary, extraColors, findQuery)
            }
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
                RichInlineText(
                    annotated = annotated,
                    style = TextStyle(
                        fontSize = baseFontSize,
                        color = onSurface,
                        lineHeight = baseFontSize * 1.5f,
                    ),
                    onLinkClick = onLinkClick,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        is MdBlock.Blockquote -> {
            val annotated = remember(block.rawInline, primary, extraColors, findQuery) {
                RichSpanCodec.decodeInline(block.rawInline).toAnnotatedString(primary, extraColors, findQuery)
            }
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
                RichInlineText(
                    annotated = annotated,
                    style = TextStyle(
                        fontSize = baseFontSize,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = baseFontSize * 1.5f,
                    ),
                    onLinkClick = onLinkClick,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }

        is MdBlock.MathBlock -> {
            if (enableMathSvg) {
                DisableSelection {
                    NativeMathSvgCard(
                        latex = block.latex,
                        fgColor = onSurface,
                        fontSizeSp = baseFontSize.value,
                        onZoomImage = onZoomImage,
                    )
                }
            } else {
                CodeBlockCard(
                    language = "latex",
                    code = block.latex,
                    baseFontSize = baseFontSize,
                    isDark = isDark,
                    onCopiedToast = onCopiedToast,
                )
            }
        }

        is MdBlock.CodeBlock -> {
            if (enableMermaidSvg && block.language.equals("mermaid", ignoreCase = true)) {
                DisableSelection {
                    NativeMermaidSvgCard(
                        source = block.code,
                        isDark = isDark,
                        baseFontSize = baseFontSize,
                        onZoomImage = onZoomImage,
                        onCopiedToast = onCopiedToast,
                    )
                }
            } else {
                CodeBlockCard(
                    language = block.language,
                    code = block.code,
                    baseFontSize = baseFontSize,
                    isDark = isDark,
                    onCopiedToast = onCopiedToast,
                )
            }
        }

        is MdBlock.ImageAttachment -> {
            DisableSelection {
                JotImageCard(
                    alt = block.alt,
                    target = block.target,
                    resourceId = block.resourceId,
                    downloadMode = resourceDownloadMode,
                    onZoomImage = onZoomImage,
                )
            }
        }

        is MdBlock.Table -> {
            NativeScrollableTable(
                table = block,
                baseFontSize = baseFontSize,
                onLinkClick = onLinkClick,
                onRowClick = onTableRowClick?.let { cb -> { rowIdx -> cb(block, rowIdx) } },
                findQuery = findQuery,
            )
        }
    }
}

@Composable
private fun CodeBlockCard(
    language: String,
    code: String,
    baseFontSize: TextUnit,
    isDark: Boolean,
    onCopiedToast: () -> Unit,
) {
    val extraColors = LocalJotColors.current
    val onSurface = MaterialTheme.colorScheme.onSurface
    val clipboard = LocalClipboardManager.current
    val highlighted = remember(code, language, isDark) {
        CodeSyntaxHighlighter.highlight(code, language, isDark)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(extraColors.codeBg)
            .border(1.dp, extraColors.codeBorder, RoundedCornerShape(10.dp)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = language.ifBlank { "code" },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            DisableSelection {
                IconButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(code))
                        onCopiedToast()
                    },
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "复制代码",
                        modifier = Modifier.size(15.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        HorizontalDivider(color = extraColors.codeBorder)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(12.dp),
        ) {
            Text(
                text = highlighted,
                style = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = (baseFontSize.value - 1.5f).coerceAtLeast(12f).sp,
                    color = onSurface,
                    lineHeight = 20.sp,
                ),
            )
        }
    }
}

@Composable
fun NativeMathSvgCard(
    latex: String,
    fgColor: Color,
    fontSizeSp: Float,
    onZoomImage: (Any) -> Unit,
) {
    val context = LocalContext.current
    val extraColors = LocalJotColors.current
    val fgHex = remember(fgColor) {
        val argb = fgColor.toArgb()
        String.format("#%06X", 0xFFFFFF and argb)
    }
    var svgXml by remember(latex, fgHex, fontSizeSp) { mutableStateOf<String?>(null) }
    var failed by remember(latex) { mutableStateOf(false) }

    LaunchedEffect(latex, fgHex, fontSizeSp) {
        if (latex.isBlank()) return@LaunchedEffect
        runCatching {
            JotRepository.renderMathSvg(latex, display = true, fgHex = fgHex, fontSize = fontSizeSp)
        }.onSuccess { svg ->
            svgXml = svg
            failed = false
        }.onFailure {
            failed = true
        }
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = extraColors.codeBg.copy(alpha = 0.65f),
        border = androidx.compose.foundation.BorderStroke(1.dp, extraColors.codeBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        val svg = svgXml
        if (svg != null && svg.contains("<svg")) {
            val req = remember(svg, context) {
                ImageRequest.Builder(context)
                    .data(ByteBuffer.wrap(svg.toByteArray(Charsets.UTF_8)))
                    .decoderFactory(SvgDecoder.Factory())
                    .build()
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onZoomImage(req) }
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = req,
                    contentDescription = latex,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 36.dp, max = 260.dp),
                )
            }
        } else {
            Text(
                text = if (failed) "$$ $latex $$" else "正在渲染数学公式...",
                style = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                modifier = Modifier.padding(12.dp),
            )
        }
    }
}

@Composable
private fun NativeMermaidSvgCard(
    source: String,
    isDark: Boolean,
    baseFontSize: TextUnit,
    onZoomImage: (Any) -> Unit,
    onCopiedToast: () -> Unit,
) {
    val context = LocalContext.current
    val extraColors = LocalJotColors.current
    var svgXml by remember(source, isDark) { mutableStateOf<String?>(null) }
    var showSource by remember { mutableStateOf(false) }
    var renderError by remember(source, isDark) { mutableStateOf<String?>(null) }

    LaunchedEffect(source, isDark) {
        if (source.isBlank()) return@LaunchedEffect
        runCatching {
            JotRepository.renderMermaidSvg(source, dark = isDark)
        }.onSuccess { svg ->
            svgXml = svg
            renderError = null
        }.onFailure { e ->
            renderError = e.message
        }
    }

    if (showSource || renderError != null) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (svgXml != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Text(
                        text = "切换为图表视图",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { showSource = false },
                    )
                }
            }
            CodeBlockCard(
                language = "mermaid",
                code = source,
                baseFontSize = baseFontSize,
                isDark = isDark,
                onCopiedToast = onCopiedToast,
            )
        }
    } else {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surface,
            border = androidx.compose.foundation.BorderStroke(1.dp, extraColors.codeBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(extraColors.codeBg)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Mermaid 图表（点击可双指缩放）",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = { showSource = true },
                        modifier = Modifier.size(26.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Code,
                            contentDescription = "查看源码",
                            modifier = Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                HorizontalDivider(color = extraColors.codeBorder)
                val svg = svgXml
                if (svg != null && svg.contains("<svg")) {
                    val req = remember(svg, context) {
                        ImageRequest.Builder(context)
                            .data(ByteBuffer.wrap(svg.toByteArray(Charsets.UTF_8)))
                            .decoderFactory(SvgDecoder.Factory())
                            .build()
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onZoomImage(req) }
                            .padding(12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        AsyncImage(
                            model = req,
                            contentDescription = "Mermaid 图表",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 80.dp, max = 380.dp),
                        )
                        Icon(
                            imageVector = Icons.Default.ZoomIn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(18.dp),
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("正在渲染 Mermaid 矢量图...", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
fun NativeScrollableTable(
    table: MdBlock.Table,
    baseFontSize: TextUnit,
    onLinkClick: (String) -> Unit,
    onRowClick: ((Int) -> Unit)? = null,
    findQuery: String = "",
) {
    val extraColors = LocalJotColors.current
    val primary = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val colCount = table.headers.size.coerceAtLeast(1)

    val colWidths = remember(table) {
        (0 until colCount).map { colIdx ->
            var maxChars = displayWidthEstimate(table.headers.getOrElse(colIdx) { "" })
            for (row in table.rows) {
                val cell = MarkdownBlocks.cellToEditableMultiline(row.getOrElse(colIdx) { "" })
                for (line in cell.split('\n')) {
                    maxChars = maxOf(maxChars, displayWidthEstimate(line))
                }
            }
            when {
                maxChars <= 4 -> 76.dp
                maxChars <= 8 -> 112.dp
                maxChars <= 16 -> 165.dp
                maxChars <= 26 -> 220.dp
                else -> 265.dp
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, extraColors.tableBorder),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            // Header row
            Row(
                modifier = Modifier
                    .background(extraColors.tableHeaderBg)
                    .height(IntrinsicSize.Min),
            ) {
                for (colIdx in 0 until colCount) {
                    val headerRaw = table.headers.getOrElse(colIdx) { "" }
                    val annotated = remember(headerRaw, primary, extraColors, findQuery) {
                        RichSpanCodec.decodeInline(headerRaw).toAnnotatedString(primary, extraColors, findQuery)
                    }
                    Box(
                        modifier = Modifier
                            .width(colWidths[colIdx])
                            .fillMaxHeight()
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                    ) {
                        Text(
                            text = annotated,
                            style = TextStyle(
                                fontSize = (baseFontSize.value - 0.5f).sp,
                                fontWeight = FontWeight.Bold,
                                color = onSurface,
                                textAlign = alignToTextAlign(table.alignments.getOrElse(colIdx) { TableAlign.LEFT }),
                            ),
                        )
                    }
                    if (colIdx < colCount - 1) {
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(extraColors.tableBorder),
                        )
                    }
                }
            }

            // Data rows
            table.rows.forEachIndexed { rowIdx, row ->
                HorizontalDivider(thickness = 1.dp, color = extraColors.tableBorder)
                val rowMod = if (onRowClick != null) {
                    Modifier
                        .clickable { onRowClick(rowIdx) }
                        .height(IntrinsicSize.Min)
                } else {
                    Modifier.height(IntrinsicSize.Min)
                }
                Row(modifier = rowMod) {
                    for (colIdx in 0 until colCount) {
                        val cellRaw = row.getOrElse(colIdx) { "" }.replace("""\|""", "|")
                        val annotated = remember(cellRaw, primary, extraColors, findQuery) {
                            RichSpanCodec.decodeInline(cellRaw).toAnnotatedString(primary, extraColors, findQuery)
                        }
                        Box(
                            modifier = Modifier
                                .width(colWidths[colIdx])
                                .fillMaxHeight()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            if (onRowClick != null) {
                                Text(
                                    text = annotated,
                                    style = TextStyle(
                                        fontSize = (baseFontSize.value - 0.5f).sp,
                                        color = onSurface,
                                        lineHeight = (baseFontSize.value * 1.4f).sp,
                                        textAlign = alignToTextAlign(table.alignments.getOrElse(colIdx) { TableAlign.LEFT }),
                                    ),
                                )
                            } else {
                                RichInlineText(
                                    annotated = annotated,
                                    style = TextStyle(
                                        fontSize = (baseFontSize.value - 0.5f).sp,
                                        color = onSurface,
                                        lineHeight = (baseFontSize.value * 1.4f).sp,
                                        textAlign = alignToTextAlign(table.alignments.getOrElse(colIdx) { TableAlign.LEFT }),
                                    ),
                                    onLinkClick = onLinkClick,
                                )
                            }
                        }
                        if (colIdx < colCount - 1) {
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .fillMaxHeight()
                                    .background(extraColors.tableBorder),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun JotImageCard(
    alt: String,
    target: String,
    resourceId: String?,
    downloadMode: String,
    onZoomImage: (Any) -> Unit,
) {
    val scope = rememberCoroutineScope()
    if (resourceId == null) {
        AsyncImage(
            model = target,
            contentDescription = alt,
            contentScale = ContentScale.FillWidth,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable { onZoomImage(target) },
        )
        return
    }

    var localState by remember(resourceId) { mutableStateOf<ResourceLocalState?>(null) }
    var isDownloading by remember(resourceId) { mutableStateOf(false) }
    var errorMsg by remember(resourceId) { mutableStateOf<String?>(null) }

    LaunchedEffect(resourceId, downloadMode) {
        runCatching { JotRepository.getResourceLocalState(resourceId) }
            .onSuccess { st ->
                localState = st
                if (!st.cached && downloadMode != "manual") {
                    isDownloading = true
                    runCatching { JotRepository.ensureResourceBlob(resourceId) }
                        .onSuccess { fetched ->
                            localState = fetched
                            isDownloading = false
                        }
                        .onFailure { e ->
                            errorMsg = e.message
                            isDownloading = false
                        }
                }
            }
    }

    val st = localState
    when {
        st?.cached == true -> {
            val context = LocalContext.current
            val file = remember(st.path) { File(st.path) }
            val model: Any = remember(file, st.mime, context) {
                if (st.mime.contains("svg", ignoreCase = true)) {
                    ImageRequest.Builder(context)
                        .data(file)
                        .decoderFactory(SvgDecoder.Factory())
                        .build()
                } else {
                    file
                }
            }
            AsyncImage(
                model = model,
                contentDescription = alt.ifBlank { st.filename },
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onZoomImage(model) },
            )
        }

        isDownloading -> {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "正在加载图片 ${alt.ifBlank { st?.filename.orEmpty() }}...",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }

        else -> {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        isDownloading = true
                        errorMsg = null
                        scope.launch {
                            runCatching { JotRepository.ensureResourceBlob(resourceId) }
                                .onSuccess { fetched ->
                                    localState = fetched
                                    isDownloading = false
                                }
                                .onFailure { e ->
                                    errorMsg = e.message
                                    isDownloading = false
                                }
                        }
                    },
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (errorMsg != null) Icons.Default.BrokenImage else Icons.Default.Download,
                        contentDescription = null,
                        tint = if (errorMsg != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        val sizeLabel = st?.size?.takeIf { it > 0 }?.let { " · ${ImageCompressor.formatSize(it)}" }.orEmpty()
                        Text(
                            text = (alt.ifBlank { st?.filename?.ifBlank { "图片附件" } ?: "图片附件" }) + sizeLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = errorMsg ?: "点击下载并查看图片",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (errorMsg != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Suppress("DEPRECATION")
@Composable
private fun RichInlineText(
    annotated: AnnotatedString,
    style: TextStyle,
    onLinkClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasLinks = remember(annotated) {
        annotated.getStringAnnotations("URL", 0, annotated.length).isNotEmpty()
    }
    if (!hasLinks) {
        Text(text = annotated, style = style, modifier = modifier)
    } else {
        ClickableText(
            text = annotated,
            style = style,
            modifier = modifier,
            onClick = { offset ->
                annotated.getStringAnnotations("URL", offset, offset)
                    .firstOrNull()
                    ?.let { onLinkClick(it.item) }
            },
        )
    }
}

@Composable
private fun FullscreenZoomImageDialog(
    imageModel: Any,
    onDismiss: () -> Unit,
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val isSvgReq = imageModel is ImageRequest

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (isSvgReq) MaterialTheme.colorScheme.surface else Color.Black.copy(alpha = 0.94f))
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (scale > 1.05f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.5f
                            }
                        },
                    )
                }
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 6f)
                        scale = nextScale
                        offset = if (nextScale <= 1.02f) {
                            Offset.Zero
                        } else {
                            offset + pan
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = imageModel,
                contentDescription = "双指缩放预览",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y,
                    ),
            )

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "关闭",
                    tint = if (isSvgReq) MaterialTheme.colorScheme.onSurface else Color.White,
                )
            }
        }
    }
}

private fun alignToTextAlign(a: TableAlign): TextAlign = when (a) {
    TableAlign.LEFT -> TextAlign.Start
    TableAlign.CENTER -> TextAlign.Center
    TableAlign.RIGHT -> TextAlign.End
}

private fun displayWidthEstimate(s: String): Int {
    val clean = s.replace("**", "").replace("==", "").replace("++", "")
    var units = 0
    for (ch in clean) {
        units += if (ch.code > 0x2E80) 2 else 1
    }
    return (units + 1) / 2
}
