package io.github.feimao999.jotlite.ui.editor

/**
 * Pure-Kotlin lossless block parser for GFM + Joplin Markdown (`==highlight==`, `++underline++`,
 * `<br>`, standalone `&nbsp;`, `* * *`, GFM tables, task lists, code fences, and `:/<32-hex>` images).
 *
 * Every parsed block retains its exact `[startLine, endLine]` range in the original Markdown so
 * targeted edits (toggling a task checkbox, editing/inserting/deleting a table row via card sheet,
 * or editing a single visual block) only rewrite that block's lines without disturbing the rest of the document.
 */
sealed interface MdBlock {
    val startLine: Int
    val endLine: Int

    data class Heading(
        override val startLine: Int,
        override val endLine: Int,
        val level: Int,
        val rawInline: String,
    ) : MdBlock

    data class Paragraph(
        override val startLine: Int,
        override val endLine: Int,
        val rawInline: String,
    ) : MdBlock

    data class BlankSpacer(
        override val startLine: Int,
        override val endLine: Int,
        val rawToken: String, // "" or "&nbsp;"
    ) : MdBlock

    data class HorizontalRule(
        override val startLine: Int,
        override val endLine: Int,
        val rawLine: String,
    ) : MdBlock

    data class TaskListItem(
        override val startLine: Int,
        override val endLine: Int,
        val indent: Int,
        val checked: Boolean,
        val rawInline: String,
    ) : MdBlock

    data class BulletListItem(
        override val startLine: Int,
        override val endLine: Int,
        val indent: Int,
        val marker: Char,
        val rawInline: String,
    ) : MdBlock

    data class OrderedListItem(
        override val startLine: Int,
        override val endLine: Int,
        val indent: Int,
        val numberLabel: String,
        val rawInline: String,
    ) : MdBlock

    data class Blockquote(
        override val startLine: Int,
        override val endLine: Int,
        val rawInline: String,
    ) : MdBlock

    data class CodeBlock(
        override val startLine: Int,
        override val endLine: Int,
        val language: String,
        val code: String,
    ) : MdBlock

    data class ImageAttachment(
        override val startLine: Int,
        override val endLine: Int,
        val alt: String,
        val target: String, // e.g. ":/32hex" or "https://..."
        val resourceId: String?, // 32-char hex if Joplin internal resource
    ) : MdBlock

    data class Table(
        override val startLine: Int,
        override val endLine: Int,
        val headers: List<String>,
        val alignments: List<TableAlign>,
        val rows: List<List<String>>,
    ) : MdBlock
}

enum class TableAlign { LEFT, CENTER, RIGHT }

object MarkdownBlocks {

    private val headingRegex = Regex("""^(#{1,6})\s+(.*)$""")
    private val hrRegex = Regex("""^\s*(?:(?:\*\s*){3,}|(?:-\s*){3,}|(?:_\s*){3,})\s*$""")
    private val nbspLineRegex = Regex("""^\s*(?:&nbsp;|\u00A0)\s*$""", RegexOption.IGNORE_CASE)
    private val taskRegex = Regex("""^(\s*)[-*+]\s+\[([ xX])]\s*(.*)$""")
    private val bulletRegex = Regex("""^(\s*)([-*+])\s+(.*)$""")
    private val orderedRegex = Regex("""^(\s*)(\d+\.)\s+(.*)$""")
    private val fenceOpenRegex = Regex("""^\s*(`{3,}|~{3,})\s*([^\s`~]*).*$""")
    private val mdImageLineRegex = Regex("""^\s*!\[([^\]]*)]\(\s*([^\s)]+)(?:\s+"[^"]*")?\s*\)\s*$""")
    private val htmlImgLineRegex = Regex("""^\s*<img\b[^>]*\bsrc=["']([^"']+)["'][^>]*>\s*$""", RegexOption.IGNORE_CASE)
    private val htmlAltAttrRegex = Regex("""\balt=["']([^"']*)["']""", RegexOption.IGNORE_CASE)
    private val tableDelimiterCellRegex = Regex("""^:?-{2,}:?$""")
    private val joplinIdRegex = Regex("""^(?::/|jot://)?([0-9a-fA-F]{32})$""")

    fun parse(markdown: String): List<MdBlock> {
        val normalized = markdown.replace("\r\n", "\n")
        val lines = normalized.split('\n')
        val blocks = ArrayList<MdBlock>()
        var i = 0

        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trim()

            // 1. Empty line
            if (trimmed.isEmpty()) {
                i++
                continue
            }

            // 2. Standalone &nbsp; blank line spacer (preserves Joplin blank spacer paragraphs)
            if (nbspLineRegex.matches(line)) {
                blocks.add(MdBlock.BlankSpacer(i, i, line))
                i++
                continue
            }

            // 3. Fenced code block
            val fenceMatch = fenceOpenRegex.matchEntire(line)
            if (fenceMatch != null) {
                val fenceChars = fenceMatch.groupValues[1]
                val lang = fenceMatch.groupValues[2]
                val start = i
                i++
                val codeLines = ArrayList<String>()
                while (i < lines.size) {
                    if (lines[i].trimStart().startsWith(fenceChars)) {
                        i++
                        break
                    }
                    codeLines.add(lines[i])
                    i++
                }
                val end = (i - 1).coerceAtLeast(start)
                blocks.add(MdBlock.CodeBlock(start, end, lang, codeLines.joinToString("\n")))
                continue
            }

            // 4. GFM Table (header row + delimiter row `| --- | --- |`)
            if (looksLikeTableRow(line) && i + 1 < lines.size && isTableDelimiterRow(lines[i + 1])) {
                val start = i
                val headers = splitTableCells(lines[i])
                val delimCells = splitTableCells(lines[i + 1])
                val colCount = maxOf(headers.size, delimCells.size).coerceAtLeast(1)
                val normalizedHeaders = (0 until colCount).map { idx -> headers.getOrElse(idx) { "" } }
                val alignments = (0 until colCount).map { idx ->
                    val d = delimCells.getOrElse(idx) { "---" }.trim()
                    when {
                        d.startsWith(":") && d.endsWith(":") -> TableAlign.CENTER
                        d.endsWith(":") -> TableAlign.RIGHT
                        else -> TableAlign.LEFT
                    }
                }
                i += 2
                val rows = ArrayList<List<String>>()
                while (i < lines.size && lines[i].trim().isNotEmpty() && looksLikeTableRow(lines[i])) {
                    val rawCells = splitTableCells(lines[i])
                    val padded = (0 until colCount).map { idx -> rawCells.getOrElse(idx) { "" } }
                    rows.add(padded)
                    i++
                }
                val end = i - 1
                blocks.add(MdBlock.Table(start, end, normalizedHeaders, alignments, rows))
                continue
            }

            // 5. Horizontal Rule (`---`, `* * *`, `***`, `___`)
            if (hrRegex.matches(line)) {
                blocks.add(MdBlock.HorizontalRule(i, i, line))
                i++
                continue
            }

            // 6. Heading
            val hMatch = headingRegex.matchEntire(trimmed)
            if (hMatch != null) {
                blocks.add(
                    MdBlock.Heading(
                        startLine = i,
                        endLine = i,
                        level = hMatch.groupValues[1].length,
                        rawInline = hMatch.groupValues[2],
                    ),
                )
                i++
                continue
            }

            // 7. Standalone Image line (`![alt](:/id)` or `<img src=":/id"/>`)
            val mdImg = mdImageLineRegex.matchEntire(line)
            if (mdImg != null) {
                val alt = mdImg.groupValues[1]
                val target = mdImg.groupValues[2]
                blocks.add(MdBlock.ImageAttachment(i, i, alt, target, extractResourceId(target)))
                i++
                continue
            }
            val htmlImg = htmlImgLineRegex.matchEntire(line)
            if (htmlImg != null) {
                val target = htmlImg.groupValues[1]
                val alt = htmlAltAttrRegex.find(line)?.groupValues?.get(1).orEmpty()
                blocks.add(MdBlock.ImageAttachment(i, i, alt, target, extractResourceId(target)))
                i++
                continue
            }

            // 8. Task list item (`- [ ]` / `- [x]`)
            val taskMatch = taskRegex.matchEntire(line)
            if (taskMatch != null) {
                val indent = taskMatch.groupValues[1].length / 2
                val checked = taskMatch.groupValues[2].equals("x", ignoreCase = true)
                blocks.add(MdBlock.TaskListItem(i, i, indent, checked, taskMatch.groupValues[3]))
                i++
                continue
            }

            // 9. Bullet list item
            val bulletMatch = bulletRegex.matchEntire(line)
            if (bulletMatch != null) {
                val indent = bulletMatch.groupValues[1].length / 2
                val marker = bulletMatch.groupValues[2].firstOrNull() ?: '-'
                blocks.add(MdBlock.BulletListItem(i, i, indent, marker, bulletMatch.groupValues[3]))
                i++
                continue
            }

            // 10. Ordered list item
            val ordMatch = orderedRegex.matchEntire(line)
            if (ordMatch != null) {
                val indent = ordMatch.groupValues[1].length / 2
                blocks.add(
                    MdBlock.OrderedListItem(
                        i,
                        i,
                        indent,
                        ordMatch.groupValues[2],
                        ordMatch.groupValues[3],
                    ),
                )
                i++
                continue
            }

            // 11. Blockquote (`> ...`)
            if (trimmed.startsWith(">")) {
                val start = i
                val qLines = ArrayList<String>()
                while (i < lines.size && lines[i].trim().startsWith(">")) {
                    qLines.add(lines[i].trim().removePrefix(">").trimStart())
                    i++
                }
                blocks.add(MdBlock.Blockquote(start, i - 1, qLines.joinToString("\n")))
                continue
            }

            // 12. Paragraph (coalesce consecutive plain text lines until blank or structural line)
            val start = i
            val pLines = ArrayList<String>()
            pLines.add(line)
            i++
            while (i < lines.size) {
                val next = lines[i]
                val nextTrim = next.trim()
                if (nextTrim.isEmpty() ||
                    nbspLineRegex.matches(next) ||
                    fenceOpenRegex.matches(next) ||
                    hrRegex.matches(next) ||
                    headingRegex.matches(nextTrim) ||
                    mdImageLineRegex.matches(next) ||
                    htmlImgLineRegex.matches(next) ||
                    taskRegex.matches(next) ||
                    bulletRegex.matches(next) ||
                    orderedRegex.matches(next) ||
                    nextTrim.startsWith(">") ||
                    (looksLikeTableRow(next) && i + 1 < lines.size && isTableDelimiterRow(lines[i + 1]))
                ) {
                    break
                }
                pLines.add(next)
                i++
            }
            blocks.add(MdBlock.Paragraph(start, i - 1, pLines.joinToString("\n")))
        }

        return blocks
    }

    fun extractResourceId(target: String): String? {
        val m = joplinIdRegex.matchEntire(target.trim()) ?: return null
        return m.groupValues[1].lowercase()
    }

    fun toggleTaskAtLine(markdown: String, lineIndex: Int): String {
        val lines = markdown.replace("\r\n", "\n").split('\n').toMutableList()
        if (lineIndex !in lines.indices) return markdown
        val m = taskRegex.matchEntire(lines[lineIndex]) ?: return markdown
        val prefix = m.groupValues[1]
        val wasChecked = m.groupValues[2].equals("x", ignoreCase = true)
        val rest = m.groupValues[3]
        lines[lineIndex] = "$prefix- [${if (wasChecked) " " else "x"}] $rest"
        return lines.joinToString("\n")
    }

    fun replaceLineRange(markdown: String, startLine: Int, endLine: Int, replacementBlock: String): String {
        val lines = markdown.replace("\r\n", "\n").split('\n').toMutableList()
        if (startLine !in lines.indices) return if (markdown.isBlank()) replacementBlock else "$markdown\n\n$replacementBlock"
        val safeEnd = endLine.coerceIn(startLine, lines.lastIndex)
        val prefix = lines.subList(0, startLine)
        val suffix = lines.subList(safeEnd + 1, lines.size)
        val newLines = ArrayList<String>(prefix.size + suffix.size + 8)
        newLines.addAll(prefix)
        if (replacementBlock.isNotEmpty()) {
            newLines.addAll(replacementBlock.split('\n'))
        }
        newLines.addAll(suffix)
        return newLines.joinToString("\n")
    }

    fun serializeTable(
        headers: List<String>,
        alignments: List<TableAlign>,
        rows: List<List<String>>,
    ): String {
        val colCount = headers.size.coerceAtLeast(1)
        val sb = StringBuilder()
        sb.append("| ")
        sb.append(headers.joinToString(" | ") { sanitizeCellForMarkdown(it) })
        sb.append(" |\n| ")
        sb.append(
            (0 until colCount).joinToString(" | ") { idx ->
                when (alignments.getOrElse(idx) { TableAlign.LEFT }) {
                    TableAlign.LEFT -> "---"
                    TableAlign.CENTER -> ":---:"
                    TableAlign.RIGHT -> "---:"
                }
            },
        )
        sb.append(" |")
        for (row in rows) {
            sb.append("\n| ")
            sb.append((0 until colCount).joinToString(" | ") { idx ->
                sanitizeCellForMarkdown(row.getOrElse(idx) { "" })
            })
            sb.append(" |")
        }
        return sb.toString()
    }

    /** Converts `<br>` / `<br/>` in a table cell to natural `\n` for form editing, unescaping `\|`. */
    fun cellToEditableMultiline(cellRaw: String): String =
        cellRaw
            .replace(Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE), "\n")
            .replace("""\|""", "|")
            .trim()

    /** Converts multi-line form input back to GFM table cell text (`\n` -> `<br>`, unescaped `|` -> `\|`). */
    fun sanitizeCellForMarkdown(editableText: String): String {
        val normalized = editableText
            .replace("\r\n", "\n")
            .trim()
        // Escape bare `|` that isn't already `\|`
        val escapedPipes = buildString(normalized.length + 4) {
            for (idx in normalized.indices) {
                val ch = normalized[idx]
                if (ch == '|' && (idx == 0 || normalized[idx - 1] != '\\')) {
                    append("""\|""")
                } else {
                    append(ch)
                }
            }
        }
        return escapedPipes.replace("\n", "<br>")
    }

    private fun looksLikeTableRow(line: String): Boolean {
        val t = line.trim()
        return t.contains('|') && !t.startsWith("```") && !t.startsWith("~~~")
    }

    private fun isTableDelimiterRow(line: String): Boolean {
        if (!looksLikeTableRow(line)) return false
        val cells = splitTableCells(line)
        return cells.isNotEmpty() && cells.all { tableDelimiterCellRegex.matches(it.trim()) }
    }

    fun splitTableCells(line: String): List<String> {
        var s = line.trim()
        if (s.startsWith("|")) s = s.substring(1)
        if (s.endsWith("|") && !s.endsWith("""\|""")) s = s.substring(0, s.length - 1)

        val cells = ArrayList<String>()
        val cur = StringBuilder()
        var i = 0
        while (i < s.length) {
            if (s[i] == '\\' && i + 1 < s.length && s[i + 1] == '|') {
                cur.append("""\|""")
                i += 2
            } else if (s[i] == '|') {
                cells.add(cur.toString().trim())
                cur.setLength(0)
                i++
            } else {
                cur.append(s[i])
                i++
            }
        }
        cells.add(cur.toString().trim())
        return cells
    }
}
