package io.github.feimao999.jotlite.ui.editor

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.BorderColor
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Title
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.feimao999.jotlite.ui.theme.JotExtraColors
import io.github.feimao999.jotlite.ui.theme.LocalJotColors

@Composable
fun MarkdownSourceEditorPane(
    title: String,
    markdown: String,
    baseFontSizeSp: Int,
    onTitleChange: (String) -> Unit,
    onMarkdownChange: (String) -> Unit,
    onPickGalleryImage: () -> Unit,
    onTakeCameraPhoto: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    val extraColors = LocalJotColors.current
    val fontSize = baseFontSizeSp.coerceIn(13, 24).sp

    var tfv by remember {
        mutableStateOf(TextFieldValue(text = markdown, selection = TextRange(markdown.length)))
    }
    val undoStack = remember { mutableStateListOf<String>() }
    val redoStack = remember { mutableStateListOf<String>() }

    // Sync external edits (e.g. photo inserted from camera/gallery or switching from WYSIWYG)
    LaunchedEffect(markdown) {
        if (markdown != tfv.text) {
            val safeCursor = tfv.selection.end.coerceIn(0, markdown.length)
            tfv = TextFieldValue(text = markdown, selection = TextRange(safeCursor))
        }
    }

    val syntaxHighlightTransformation = remember(primary, extraColors) {
        VisualTransformation { raw ->
            TransformedText(
                text = highlightMarkdownSyntax(raw.text, primary, extraColors),
                offsetMapping = OffsetMapping.Identity,
            )
        }
    }

    fun pushEdit(nextVal: TextFieldValue) {
        if (nextVal.text != tfv.text) {
            if (undoStack.lastOrNull() != tfv.text) {
                if (undoStack.size >= 40) undoStack.removeAt(0)
                undoStack.add(tfv.text)
            }
            redoStack.clear()
            tfv = nextVal
            onMarkdownChange(nextVal.text)
        } else {
            tfv = nextVal
        }
    }

    fun wrapSelection(prefix: String, suffix: String = prefix, placeholder: String = "") {
        val text = tfv.text
        val start = minOf(tfv.selection.start, tfv.selection.end).coerceIn(0, text.length)
        val end = maxOf(tfv.selection.start, tfv.selection.end).coerceIn(0, text.length)
        val selected = if (start < end) text.substring(start, end) else placeholder
        val inserted = "$prefix$selected$suffix"
        val newText = text.substring(0, start) + inserted + text.substring(end)
        val cursorStart = start + prefix.length
        val cursorEnd = cursorStart + selected.length
        pushEdit(TextFieldValue(newText, TextRange(cursorStart, cursorEnd)))
    }

    fun insertAtCursor(snippet: String) {
        val text = tfv.text
        val pos = tfv.selection.end.coerceIn(0, text.length)
        val newText = text.substring(0, pos) + snippet + text.substring(pos)
        val nextPos = pos + snippet.length
        pushEdit(TextFieldValue(newText, TextRange(nextPos)))
    }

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
            BasicTextField(
                value = title,
                onValueChange = onTitleChange,
                textStyle = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                cursorBrush = SolidColor(primary),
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

            BasicTextField(
                value = tfv,
                onValueChange = ::pushEdit,
                textStyle = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = fontSize,
                    color = MaterialTheme.colorScheme.onSurface,
                    lineHeight = fontSize * 1.55f,
                ),
                cursorBrush = SolidColor(primary),
                visualTransformation = syntaxHighlightTransformation,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 64.dp),
                decorationBox = { inner ->
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (tfv.text.isEmpty()) {
                            Text(
                                text = "在此编写 Markdown 源码...",
                                style = TextStyle(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = fontSize,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                ),
                            )
                        }
                        inner()
                    }
                },
            )
        }

        // Scrollable Markdown Quick Formatting Toolbar above Soft Keyboard
        Surface(
            tonalElevation = 3.dp,
            shadowElevation = 4.dp,
            color = MaterialTheme.colorScheme.surface,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                IconButton(
                    enabled = undoStack.isNotEmpty(),
                    onClick = {
                        if (undoStack.isNotEmpty()) {
                            val prev = undoStack.removeAt(undoStack.lastIndex)
                            redoStack.add(tfv.text)
                            tfv = TextFieldValue(prev, TextRange(prev.length))
                            onMarkdownChange(prev)
                        }
                    },
                ) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "撤销")
                }
                IconButton(
                    enabled = redoStack.isNotEmpty(),
                    onClick = {
                        if (redoStack.isNotEmpty()) {
                            val next = redoStack.removeAt(redoStack.lastIndex)
                            undoStack.add(tfv.text)
                            tfv = TextFieldValue(next, TextRange(next.length))
                            onMarkdownChange(next)
                        }
                    },
                ) {
                    Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "重做")
                }
                IconButton(onClick = { wrapSelection("**", "**", "粗体") }) {
                    Icon(Icons.Default.FormatBold, contentDescription = "粗体")
                }
                IconButton(onClick = { wrapSelection("*", "*", "斜体") }) {
                    Icon(Icons.Default.FormatItalic, contentDescription = "斜体")
                }
                IconButton(onClick = { wrapSelection("==", "==", "高亮") }) {
                    Icon(
                        imageVector = Icons.Default.BorderColor,
                        contentDescription = "高亮",
                        tint = primary,
                    )
                }
                IconButton(onClick = { insertAtCursor("\n## ") }) {
                    Icon(Icons.Default.Title, contentDescription = "标题")
                }
                IconButton(onClick = { insertAtCursor("\n- [ ] ") }) {
                    Icon(Icons.Default.CheckBoxOutlineBlank, contentDescription = "待办框")
                }
                IconButton(onClick = { insertAtCursor("\n- ") }) {
                    Icon(Icons.Default.FormatListBulleted, contentDescription = "列表")
                }
                TextButton(onClick = { insertAtCursor(" | ") }) {
                    Text("|", fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = { insertAtCursor("<br>") }) {
                    Text("<br>", fontFamily = FontFamily.Monospace)
                }
                IconButton(onClick = { insertAtCursor("\n\n---\n\n") }) {
                    Icon(Icons.Default.HorizontalRule, contentDescription = "分割线")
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
}

private val mdBoldPattern = Regex("""\*\*[^*\n]+\*\*""")
private val mdHighlightPattern = Regex("""==[^=\n]+==|<mark>[^<\n]+</mark>""", RegexOption.IGNORE_CASE)
private val mdCodePattern = Regex("""`[^`\n]+`""")

private fun highlightMarkdownSyntax(
    source: String,
    primaryColor: Color,
    extraColors: JotExtraColors,
): AnnotatedString {
    if (source.isEmpty()) return AnnotatedString("")
    val builder = AnnotatedString.Builder(source)

    // Line-level highlights (Headings & table pipes)
    var lineStart = 0
    while (lineStart < source.length) {
        val nl = source.indexOf('\n', lineStart)
        val lineEnd = if (nl == -1) source.length else nl
        val line = source.substring(lineStart, lineEnd)
        val trimmed = line.trimStart()
        if (trimmed.startsWith("#")) {
            builder.addStyle(
                SpanStyle(color = primaryColor, fontWeight = FontWeight.Bold),
                lineStart,
                lineEnd,
            )
        } else if (trimmed.contains('|')) {
            for (idx in lineStart until lineEnd) {
                if (source[idx] == '|') {
                    builder.addStyle(
                        SpanStyle(color = primaryColor, fontWeight = FontWeight.Bold),
                        idx,
                        idx + 1,
                    )
                }
            }
        }
        lineStart = if (nl == -1) source.length else nl + 1
    }

    for (m in mdBoldPattern.findAll(source)) {
        builder.addStyle(SpanStyle(fontWeight = FontWeight.Bold), m.range.first, m.range.last + 1)
    }
    for (m in mdHighlightPattern.findAll(source)) {
        builder.addStyle(
            SpanStyle(background = extraColors.highlightBg, color = extraColors.highlightFg),
            m.range.first,
            m.range.last + 1,
        )
    }
    for (m in mdCodePattern.findAll(source)) {
        builder.addStyle(
            SpanStyle(background = extraColors.codeBg),
            m.range.first,
            m.range.last + 1,
        )
    }

    return builder.toAnnotatedString()
}
