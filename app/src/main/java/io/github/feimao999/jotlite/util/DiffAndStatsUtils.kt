package io.github.feimao999.jotlite.util

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

enum class DiffOp { EQUAL, DELETE, INSERT }

data class DiffLine(
    val op: DiffOp,
    val text: String,
    val oldLineNum: Int? = null,
    val newLineNum: Int? = null,
)

data class NoteStats(
    val charCount: Int,
    val nonWhitespaceChars: Int,
    val wordCount: Int,
    val lineCount: Int,
    val paragraphCount: Int,
    val taskTotal: Int,
    val taskDone: Int,
    val readingMinutes: Int,
)

/**
 * Pure-Kotlin line-level LCS diff (matching JotLite Desktop's `HistoryDialog` LCS diff),
 * template variable expansion (`{{date}}`, `{{time}}`, `{{datetime}}`), and note statistics calculator.
 */
object DiffAndStatsUtils {

    fun computeLineDiff(oldText: String, newText: String, maxLinesCap: Int = 800): List<DiffLine> {
        val oldLines = oldText.replace("\r\n", "\n").split('\n').let {
            if (it.size > maxLinesCap) it.take(maxLinesCap) else it
        }
        val newLines = newText.replace("\r\n", "\n").split('\n').let {
            if (it.size > maxLinesCap) it.take(maxLinesCap) else it
        }

        val m = oldLines.size
        val n = newLines.size
        val dp = Array(m + 1) { IntArray(n + 1) }

        for (i in m - 1 downTo 0) {
            for (j in n - 1 downTo 0) {
                dp[i][j] = if (oldLines[i] == newLines[j]) {
                    dp[i + 1][j + 1] + 1
                } else {
                    maxOf(dp[i + 1][j], dp[i][j + 1])
                }
            }
        }

        val out = ArrayList<DiffLine>(m + n)
        var i = 0
        var j = 0
        while (i < m && j < n) {
            when {
                oldLines[i] == newLines[j] -> {
                    out.add(DiffLine(DiffOp.EQUAL, oldLines[i], i + 1, j + 1))
                    i++
                    j++
                }
                dp[i + 1][j] >= dp[i][j + 1] -> {
                    out.add(DiffLine(DiffOp.DELETE, oldLines[i], oldLineNum = i + 1))
                    i++
                }
                else -> {
                    out.add(DiffLine(DiffOp.INSERT, newLines[j], newLineNum = j + 1))
                    j++
                }
            }
        }
        while (i < m) {
            out.add(DiffLine(DiffOp.DELETE, oldLines[i], oldLineNum = i + 1))
            i++
        }
        while (j < n) {
            out.add(DiffLine(DiffOp.INSERT, newLines[j], newLineNum = j + 1))
            j++
        }
        return out
    }

    fun computeNoteStats(title: String, body: String): NoteStats {
        val norm = body.replace("\r\n", "\n")
        val lines = if (norm.isEmpty()) emptyList() else norm.split('\n')
        val nonWs = norm.count { !it.isWhitespace() }
        val paragraphs = norm.split(Regex("""\n\s*\n""")).count { it.isNotBlank() }

        // Word count: CJK characters count individually + ASCII/Latin word runs
        var cjkChars = 0
        val asciiSb = StringBuilder(norm.length)
        for (ch in "$title\n$norm") {
            if (isCjk(ch)) {
                cjkChars++
                asciiSb.append(' ')
            } else {
                asciiSb.append(ch)
            }
        }
        val latinWords = asciiSb.toString().trim()
            .split(Regex("""\s+"""))
            .count { it.any(Char::isLetterOrDigit) }
        val totalWords = cjkChars + latinWords

        val taskRegex = Regex("""^\s*[-*+]\s+\[([ xX])]""")
        var taskTotal = 0
        var taskDone = 0
        for (line in lines) {
            val m = taskRegex.find(line)
            if (m != null) {
                taskTotal++
                if (m.groupValues[1].equals("x", ignoreCase = true)) {
                    taskDone++
                }
            }
        }

        val readingMins = maxOf(1, (totalWords + 299) / 300)
        return NoteStats(
            charCount = norm.length,
            nonWhitespaceChars = nonWs,
            wordCount = totalWords,
            lineCount = lines.size,
            paragraphCount = paragraphs,
            taskTotal = taskTotal,
            taskDone = taskDone,
            readingMinutes = if (totalWords == 0) 0 else readingMins,
        )
    }

    fun expandTemplateVariables(raw: String, now: LocalDateTime = LocalDateTime.now()): String {
        val dateStr = now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
        val timeStr = now.format(DateTimeFormatter.ofPattern("HH:mm"))
        val dtStr = "$dateStr $timeStr"
        return raw
            .replace("{{datetime}}", dtStr, ignoreCase = true)
            .replace("{{date}}", dateStr, ignoreCase = true)
            .replace("{{time}}", timeStr, ignoreCase = true)
            .replace("{{year}}", now.year.toString(), ignoreCase = true)
    }

    private fun isCjk(ch: Char): Boolean {
        val code = ch.code
        return (code in 0x4E00..0x9FFF) ||
            (code in 0x3400..0x4DBF) ||
            (code in 0x3040..0x30FF) ||
            (code in 0xAC00..0xD7AF)
    }
}
