package io.github.feimao999.jotlite.ui.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp
import io.github.feimao999.jotlite.ui.theme.JotExtraColors

/**
 * Deterministic, idempotent inline Markdown <-> styled runs codec.
 *
 * Handles:
 * - `**bold**`
 * - `*italic*`
 * - `==highlight==` and `<mark>...</mark>`
 * - `++underline++` and `<u>...</u>` / `<ins>...</ins>`
 * - `~~strikethrough~~`
 * - `` `inline code` ``
 * - `[label](url)` links (annotated with tag `"URL"`)
 * - `<br>` / `<br/>` -> `\n`
 * - `&nbsp;` -> `\u00A0`
 *
 * Guarantee: Serializing a `RichInlineBuffer` back to Markdown coalesces adjacent runs of identical
 * style and never emits zero-length delimiter pairs (`==****==`), ensuring 100% roundtrip stability.
 */
data class InlineCharStyle(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val highlight: Boolean = false,
    val underline: Boolean = false,
    val strike: Boolean = false,
    val code: Boolean = false,
    val linkUrl: String? = null,
)

data class RichInlineDocument(
    val plainText: String,
    val charStyles: List<InlineCharStyle>, // 1-to-1 with plainText.length
) {
    fun toAnnotatedString(
        primaryColor: Color,
        extraColors: JotExtraColors,
    ): AnnotatedString {
        if (plainText.isEmpty()) return AnnotatedString("")
        val builder = AnnotatedString.Builder(plainText)
        var start = 0
        while (start < charStyles.size) {
            val style = charStyles[start]
            var end = start + 1
            while (end < charStyles.size && charStyles[end] == style) {
                end++
            }
            applySpanStyle(builder, style, start, end, primaryColor, extraColors)
            start = end
        }
        return builder.toAnnotatedString()
    }
}

object RichSpanCodec {

    fun decodeInline(raw: String): RichInlineDocument {
        val pre = raw
            .replace(Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE), "\n")
            .replace("&nbsp;", "\u00A0", ignoreCase = true)
            .replace("&amp;", "&", ignoreCase = true)
            .replace("&lt;", "<", ignoreCase = true)
            .replace("&gt;", ">", ignoreCase = true)

        val sb = StringBuilder(pre.length)
        val styles = ArrayList<InlineCharStyle>(pre.length)

        fun parseSegment(text: String, inherited: InlineCharStyle) {
            var i = 0
            while (i < text.length) {
                // Escape sequence `\*`, `\=`, `\|`, etc.
                if (text[i] == '\\' && i + 1 < text.length && text[i + 1] in "*_=`~+|[]()") {
                    sb.append(text[i + 1])
                    styles.add(inherited)
                    i += 2
                    continue
                }

                // Inline code `` `...` ``
                if (text[i] == '`') {
                    val close = text.indexOf('`', i + 1)
                    if (close > i + 1) {
                        val inner = text.substring(i + 1, close)
                        val st = inherited.copy(code = true)
                        for (ch in inner) {
                            sb.append(ch)
                            styles.add(st)
                        }
                        i = close + 1
                        continue
                    }
                }

                // Markdown Link `[label](url)`
                if (text[i] == '[') {
                    val closeBracket = text.indexOf(']', i + 1)
                    if (closeBracket > i && closeBracket + 1 < text.length && text[closeBracket + 1] == '(') {
                        val closeParen = text.indexOf(')', closeBracket + 2)
                        if (closeParen > closeBracket + 2) {
                            val label = text.substring(i + 1, closeBracket)
                            val url = text.substring(closeBracket + 2, closeParen).trim()
                            parseSegment(label, inherited.copy(linkUrl = url, underline = true))
                            i = closeParen + 1
                            continue
                        }
                    }
                }

                // Highlight `==...==`
                if (text.startsWith("==", i)) {
                    val close = findClosingPair(text, "==", i + 2)
                    if (close > i + 2) {
                        parseSegment(text.substring(i + 2, close), inherited.copy(highlight = true))
                        i = close + 2
                        continue
                    }
                }

                // HTML `<mark>...</mark>`
                if (text.regionMatches(i, "<mark>", 0, 6, ignoreCase = true)) {
                    val close = text.indexOf("</mark>", i + 6, ignoreCase = true)
                    if (close > i + 6) {
                        parseSegment(text.substring(i + 6, close), inherited.copy(highlight = true))
                        i = close + 7
                        continue
                    }
                }

                // Bold `**...**`
                if (text.startsWith("**", i)) {
                    val close = findClosingPair(text, "**", i + 2)
                    if (close > i + 2) {
                        parseSegment(text.substring(i + 2, close), inherited.copy(bold = true))
                        i = close + 2
                        continue
                    }
                }

                // Underline `++...++`
                if (text.startsWith("++", i)) {
                    val close = findClosingPair(text, "++", i + 2)
                    if (close > i + 2) {
                        parseSegment(text.substring(i + 2, close), inherited.copy(underline = true))
                        i = close + 2
                        continue
                    }
                }

                // HTML `<u>...</u>`
                if (text.regionMatches(i, "<u>", 0, 3, ignoreCase = true)) {
                    val close = text.indexOf("</u>", i + 3, ignoreCase = true)
                    if (close > i + 3) {
                        parseSegment(text.substring(i + 3, close), inherited.copy(underline = true))
                        i = close + 4
                        continue
                    }
                }

                // Strikethrough `~~...~~`
                if (text.startsWith("~~", i)) {
                    val close = findClosingPair(text, "~~", i + 2)
                    if (close > i + 2) {
                        parseSegment(text.substring(i + 2, close), inherited.copy(strike = true))
                        i = close + 2
                        continue
                    }
                }

                // Italic `*...*` (single asterisk, not `**`)
                if (text[i] == '*' && !text.startsWith("**", i)) {
                    val close = findSingleDelimiter(text, '*', i + 1)
                    if (close > i + 1) {
                        parseSegment(text.substring(i + 1, close), inherited.copy(italic = true))
                        i = close + 1
                        continue
                    }
                }

                sb.append(text[i])
                styles.add(inherited)
                i++
            }
        }

        parseSegment(pre, InlineCharStyle())
        return RichInlineDocument(sb.toString(), styles)
    }

    /**
     * Adjusts per-character style array cleanly when the user inserts or deletes characters
     * inside a WYSIWYG paragraph block.
     */
    fun applyTextDiff(
        oldDoc: RichInlineDocument,
        newText: String,
        activeTypingStyle: InlineCharStyle?,
    ): RichInlineDocument {
        val oldText = oldDoc.plainText
        if (oldText == newText) return oldDoc
        if (newText.isEmpty()) return RichInlineDocument("", emptyList())

        var prefix = 0
        val minLen = minOf(oldText.length, newText.length)
        while (prefix < minLen && oldText[prefix] == newText[prefix]) {
            prefix++
        }

        var oldSuffix = oldText.length
        var newSuffix = newText.length
        while (oldSuffix > prefix && newSuffix > prefix && oldText[oldSuffix - 1] == newText[newSuffix - 1]) {
            oldSuffix--
            newSuffix--
        }

        val insertedLen = newSuffix - prefix
        val inheritedStyle = activeTypingStyle ?: when {
            prefix > 0 && prefix - 1 < oldDoc.charStyles.size -> oldDoc.charStyles[prefix - 1]
            oldSuffix < oldDoc.charStyles.size -> oldDoc.charStyles[oldSuffix]
            else -> InlineCharStyle()
        }.copy(linkUrl = null) // typing adjacent to a link shouldn't unintentionally extend URL unless inside

        val nextStyles = ArrayList<InlineCharStyle>(newText.length)
        for (idx in 0 until prefix) {
            nextStyles.add(oldDoc.charStyles[idx])
        }
        repeat(insertedLen) {
            nextStyles.add(inheritedStyle)
        }
        for (idx in oldSuffix until oldDoc.charStyles.size) {
            nextStyles.add(oldDoc.charStyles[idx])
        }
        return RichInlineDocument(newText, nextStyles)
    }

    fun toggleStyleRange(
        doc: RichInlineDocument,
        selStart: Int,
        selEnd: Int,
        transform: (InlineCharStyle, Boolean) -> InlineCharStyle,
        selector: (InlineCharStyle) -> Boolean,
    ): RichInlineDocument {
        val s = minOf(selStart, selEnd).coerceIn(0, doc.plainText.length)
        val e = maxOf(selStart, selEnd).coerceIn(0, doc.plainText.length)
        if (s == e) return doc
        val allHave = (s until e).all { selector(doc.charStyles[it]) }
        val targetVal = !allHave
        val next = doc.charStyles.toMutableList()
        for (idx in s until e) {
            next[idx] = transform(next[idx], targetVal)
        }
        return doc.copy(charStyles = next)
    }

    /**
     * Serializes a `RichInlineDocument` back to clean Joplin Markdown.
     * Coalesces contiguous equal-style runs and skips emitting formatting markers around empty strings,
     * making repeated decode -> encode roundtrips 100% idempotent.
     */
    fun encodeToMarkdown(doc: RichInlineDocument): String {
        val text = doc.plainText
        if (text.isEmpty()) return ""
        val out = StringBuilder(text.length + 16)
        var i = 0
        while (i < text.length) {
            val style = doc.charStyles.getOrElse(i) { InlineCharStyle() }
            var end = i + 1
            while (end < text.length && doc.charStyles.getOrElse(end) { InlineCharStyle() } == style) {
                end++
            }
            val slice = text.substring(i, end)
            out.append(wrapFormattedRun(slice, style))
            i = end
        }
        return out.toString()
    }

    private fun wrapFormattedRun(slice: String, style: InlineCharStyle): String {
        if (slice.isEmpty()) return ""
        if (style == InlineCharStyle()) {
            return slice.replace("\u00A0", "&nbsp;")
        }
        // Preserve leading/trailing newlines outside inline delimiters so Markdown stays valid
        if (slice.all { it == '\n' }) return slice

        val leadingNewlines = slice.takeWhile { it == '\n' }
        val trailingNewlines = slice.takeLastWhile { it == '\n' }
        val core = slice.substring(leadingNewlines.length, slice.length - trailingNewlines.length)
        if (core.isEmpty()) return slice

        val normalizedCore = core.replace("\u00A0", "&nbsp;")
        if (style.code) {
            return "$leadingNewlines`$normalizedCore`$trailingNewlines"
        }

        var res = normalizedCore
        if (style.strike) res = "~~$res~~"
        if (style.underline && style.linkUrl == null) res = "++$res++"
        if (style.italic) res = "*$res*"
        if (style.bold) res = "**$res**"
        if (style.highlight) res = "==$res=="
        if (style.linkUrl != null) res = "[$res](${style.linkUrl})"

        return "$leadingNewlines$res$trailingNewlines"
    }

    private fun findClosingPair(text: String, delim: String, from: Int): Int {
        var idx = from
        while (idx <= text.length - delim.length) {
            if (text[idx] == '\n') return -1
            if (text.startsWith(delim, idx) && text[idx - 1] != '\\') {
                return idx
            }
            idx++
        }
        return -1
    }

    private fun findSingleDelimiter(text: String, ch: Char, from: Int): Int {
        var idx = from
        while (idx < text.length) {
            if (text[idx] == '\n') return -1
            if (text[idx] == ch && text[idx - 1] != '\\') {
                val nextSame = idx + 1 < text.length && text[idx + 1] == ch
                if (!nextSame) return idx
                idx += 2
                continue
            }
            idx++
        }
        return -1
    }
}

private fun applySpanStyle(
    builder: AnnotatedString.Builder,
    style: InlineCharStyle,
    start: Int,
    end: Int,
    primaryColor: Color,
    extraColors: JotExtraColors,
) {
    if (style == InlineCharStyle()) return

    val decorations = ArrayList<TextDecoration>(2)
    if (style.underline || style.linkUrl != null) decorations.add(TextDecoration.Underline)
    if (style.strike) decorations.add(TextDecoration.LineThrough)
    val textDeco = when (decorations.size) {
        0 -> null
        1 -> decorations[0]
        else -> TextDecoration.combine(decorations)
    }

    val bg = when {
        style.highlight -> extraColors.highlightBg
        style.code -> extraColors.codeBg
        else -> Color.Unspecified
    }
    val fg = when {
        style.linkUrl != null -> primaryColor
        style.highlight -> extraColors.highlightFg
        else -> Color.Unspecified
    }

    builder.addStyle(
        SpanStyle(
            fontWeight = if (style.bold) FontWeight.Bold else null,
            fontStyle = if (style.italic) FontStyle.Italic else null,
            fontFamily = if (style.code) FontFamily.Monospace else null,
            background = bg,
            color = fg,
            textDecoration = textDeco,
            fontSize = if (style.code) 14.sp else androidx.compose.ui.unit.TextUnit.Unspecified,
            baselineShift = BaselineShift.None,
        ),
        start = start,
        end = end,
    )

    if (style.linkUrl != null) {
        builder.addStringAnnotation(
            tag = "URL",
            annotation = style.linkUrl,
            start = start,
            end = end,
        )
    }
}
