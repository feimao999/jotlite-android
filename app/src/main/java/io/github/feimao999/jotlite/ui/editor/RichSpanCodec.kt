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
 * - `^superscript^` and `<sup>...</sup>`
 * - `~subscript~` and `<sub>...</sub>`
 * - `[[WikiLink]]` and `[[Target|Alias]]`
 * - `[^footnote]` inline reference
 * - `$inline math$`
 * - `` `inline code` ``
 * - `[label](url)` links (annotated with tag `"URL"`)
 * - `<br>` / `<br/>` -> `\n`
 * - `&nbsp;` -> `\u00A0`
 */
data class InlineCharStyle(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val highlight: Boolean = false,
    val underline: Boolean = false,
    val strike: Boolean = false,
    val superscript: Boolean = false,
    val subscript: Boolean = false,
    val code: Boolean = false,
    val inlineMath: Boolean = false,
    val footnoteRef: Boolean = false,
    val wikiTarget: String? = null,
    val linkUrl: String? = null,
)

data class RichInlineDocument(
    val plainText: String,
    val charStyles: List<InlineCharStyle>, // 1-to-1 with plainText.length
) {
    fun toAnnotatedString(
        primaryColor: Color,
        extraColors: JotExtraColors,
        findHighlightQuery: String = "",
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
        val needle = findHighlightQuery.trim().lowercase()
        if (needle.isNotEmpty()) {
            val lower = plainText.lowercase()
            var idx = 0
            while (idx < lower.length) {
                val found = lower.indexOf(needle, idx)
                if (found < 0) break
                builder.addStyle(
                    SpanStyle(
                        background = Color(0xFFFFCA28),
                        color = Color(0xFF111111),
                        fontWeight = FontWeight.Bold,
                    ),
                    found,
                    found + needle.length,
                )
                idx = found + needle.length
            }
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
                // Escape sequence `\*`, `\=`, `\|`, `\$`, etc.
                if (text[i] == '\\' && i + 1 < text.length && text[i + 1] in "*_=`~+^$|[]()") {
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

                // Inline Math `$...$` (not `$$`, non-whitespace directly inside `$`)
                if (text[i] == '$' && !text.startsWith("$$", i)) {
                    val close = findSingleDelimiter(text, '$', i + 1)
                    if (close > i + 1) {
                        val expr = text.substring(i + 1, close)
                        if (!expr.first().isWhitespace() && !expr.last().isWhitespace() && !expr.all { it.isDigit() }) {
                            val st = inherited.copy(inlineMath = true)
                            for (ch in expr) {
                                sb.append(ch)
                                styles.add(st)
                            }
                            i = close + 1
                            continue
                        }
                    }
                }

                // WikiLink `[[Target]]` or `[[Target|Alias]]`
                if (text.startsWith("[[", i)) {
                    val close = text.indexOf("]]", i + 2)
                    if (close > i + 2 && !text.substring(i + 2, close).contains('\n')) {
                        val inner = text.substring(i + 2, close)
                        val pipe = inner.indexOf('|')
                        val target = if (pipe >= 0) inner.substring(0, pipe).trim() else inner.trim()
                        val display = if (pipe >= 0) inner.substring(pipe + 1).trim().ifEmpty { target } else target
                        if (target.isNotEmpty()) {
                            val st = inherited.copy(
                                wikiTarget = target,
                                linkUrl = "wikilink:$target",
                                underline = true,
                            )
                            for (ch in display) {
                                sb.append(ch)
                                styles.add(st)
                            }
                            i = close + 2
                            continue
                        }
                    }
                }

                // Footnote inline reference `[^label]` (not followed by `:`)
                if (text.startsWith("[^", i)) {
                    val close = text.indexOf(']', i + 2)
                    val isDef = close > i + 2 && close + 1 < text.length && text[close + 1] == ':'
                    if (close > i + 2 && !isDef && !text.substring(i + 2, close).contains('\n')) {
                        val label = text.substring(i + 2, close)
                        val st = inherited.copy(footnoteRef = true, superscript = true)
                        for (ch in label) {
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

                // HTML `<u>...</u>` or `<ins>...</ins>`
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

                // Subscript `~...~` (single tilde, not `~~`, no spaces inside)
                if (text[i] == '~' && !text.startsWith("~~", i)) {
                    val close = findSingleDelimiter(text, '~', i + 1)
                    if (close > i + 1 && !text.substring(i + 1, close).contains(' ')) {
                        parseSegment(text.substring(i + 1, close), inherited.copy(subscript = true))
                        i = close + 1
                        continue
                    }
                }
                if (text.regionMatches(i, "<sub>", 0, 5, ignoreCase = true)) {
                    val close = text.indexOf("</sub>", i + 5, ignoreCase = true)
                    if (close > i + 5) {
                        parseSegment(text.substring(i + 5, close), inherited.copy(subscript = true))
                        i = close + 6
                        continue
                    }
                }

                // Superscript `^...^` or `<sup>...</sup>`
                if (text[i] == '^') {
                    val close = findSingleDelimiter(text, '^', i + 1)
                    if (close > i + 1 && !text.substring(i + 1, close).contains(' ')) {
                        parseSegment(text.substring(i + 1, close), inherited.copy(superscript = true))
                        i = close + 1
                        continue
                    }
                }
                if (text.regionMatches(i, "<sup>", 0, 5, ignoreCase = true)) {
                    val close = text.indexOf("</sup>", i + 5, ignoreCase = true)
                    if (close > i + 5) {
                        parseSegment(text.substring(i + 5, close), inherited.copy(superscript = true))
                        i = close + 6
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
        }.copy(linkUrl = null, wikiTarget = null, footnoteRef = false)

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
        if (slice.all { it == '\n' }) return slice

        val leadingNewlines = slice.takeWhile { it == '\n' }
        val trailingNewlines = slice.takeLastWhile { it == '\n' }
        val core = slice.substring(leadingNewlines.length, slice.length - trailingNewlines.length)
        if (core.isEmpty()) return slice

        val normalizedCore = core.replace("\u00A0", "&nbsp;")
        if (style.code) {
            return "$leadingNewlines`$normalizedCore`$trailingNewlines"
        }
        if (style.inlineMath) {
            return "$leadingNewlines$$normalizedCore$$trailingNewlines"
        }
        if (style.footnoteRef) {
            return "$leadingNewlines[^$normalizedCore]$trailingNewlines"
        }
        if (style.wikiTarget != null) {
            val inner = if (style.wikiTarget == normalizedCore) {
                style.wikiTarget
            } else {
                "${style.wikiTarget}|$normalizedCore"
            }
            return "$leadingNewlines[[$inner]]$trailingNewlines"
        }

        var res = normalizedCore
        if (style.superscript) res = "^$res^"
        if (style.subscript) res = "~$res~"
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
        style.code || style.inlineMath -> extraColors.codeBg
        else -> Color.Unspecified
    }
    val fg = when {
        style.linkUrl != null || style.footnoteRef -> primaryColor
        style.highlight -> extraColors.highlightFg
        else -> Color.Unspecified
    }

    val shift = when {
        style.superscript -> BaselineShift.Superscript
        style.subscript -> BaselineShift.Subscript
        else -> BaselineShift.None
    }

    val fontSz = when {
        style.superscript || style.subscript -> 11.sp
        style.code || style.inlineMath -> 14.sp
        else -> androidx.compose.ui.unit.TextUnit.Unspecified
    }

    builder.addStyle(
        SpanStyle(
            fontWeight = if (style.bold || style.footnoteRef) FontWeight.Bold else null,
            fontStyle = if (style.italic || style.inlineMath) FontStyle.Italic else null,
            fontFamily = if (style.code || style.inlineMath) FontFamily.Monospace else null,
            background = bg,
            color = fg,
            textDecoration = textDeco,
            fontSize = fontSz,
            baselineShift = shift,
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
