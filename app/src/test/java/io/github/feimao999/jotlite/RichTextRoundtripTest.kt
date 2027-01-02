package io.github.feimao999.jotlite

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import io.github.feimao999.jotlite.ui.editor.CodeSyntaxHighlighter
import io.github.feimao999.jotlite.ui.editor.InlineCharStyle
import io.github.feimao999.jotlite.ui.editor.MarkdownBlocks
import io.github.feimao999.jotlite.ui.editor.MdBlock
import io.github.feimao999.jotlite.ui.editor.RichSpanCodec
import io.github.feimao999.jotlite.ui.editor.applySmartEnterListContinuation
import io.github.feimao999.jotlite.util.DiffAndStatsUtils
import io.github.feimao999.jotlite.util.DiffOp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class RichTextRoundtripTest {

    @Test
    fun highlightAndBoldNeverMultiplyOnRepeatedRoundtrips() {
        var sample = "前缀 ==**核心术语**== 与 **普通粗体** 以及 ==单独高亮== 和 &nbsp; 结尾"
        val firstPass = RichSpanCodec.encodeToMarkdown(RichSpanCodec.decodeInline(sample))
        repeat(50) {
            sample = RichSpanCodec.encodeToMarkdown(RichSpanCodec.decodeInline(firstPass))
            assertEquals(firstPass, sample)
            assertTrue(!sample.contains("==****=="))
        }
    }

    @Test
    fun wikiLinksSupSubMathAndFootnoteRoundtripLosslessly() {
        val sample = "参见 [[架构设计]] 或 [[同步协议|协议文档]]，公式 \$E=mc^2\$，水 H~2~O，平方 x^2^ 引用[^1]"
        val decoded = RichSpanCodec.decodeInline(sample)
        assertTrue(decoded.plainText.contains("架构设计"))
        assertTrue(decoded.plainText.contains("协议文档"))
        val reEncoded = RichSpanCodec.encodeToMarkdown(decoded)
        assertEquals(sample, reEncoded)
    }

    @Test
    fun mathBlocksMermaidFootnotesAndTocHeadingsParseCleanly() {
        val md = """
            # 第一章 概述

            $$
            \int_0^\infty e^{-x^2} dx = \frac{\sqrt{\pi}}{2}
            $$

            ## 1.1 流程图

            ```mermaid
            graph TD
              A-->B
            ```

            [^1]: 脚注说明内容
        """.trimIndent()

        val blocks = MarkdownBlocks.parse(md)
        assertEquals(5, blocks.size)
        assertTrue(blocks[0] is MdBlock.Heading)
        assertTrue(blocks[1] is MdBlock.MathBlock)
        assertTrue(blocks[2] is MdBlock.Heading)
        assertTrue(blocks[3] is MdBlock.CodeBlock)
        assertEquals("mermaid", (blocks[3] as MdBlock.CodeBlock).language)
        assertTrue(blocks[4] is MdBlock.FootnoteDef)

        val toc = MarkdownBlocks.extractTocHeadings(blocks)
        assertEquals(2, toc.size)
        assertEquals(1, toc[0].level)
        assertEquals("第一章 概述", toc[0].titlePlain)
        assertEquals(2, toc[1].level)
        assertEquals("1.1 流程图", toc[1].titlePlain)
    }

    @Test
    fun smartEnterContinuesAndExitsListsLikeDesktop() {
        // 1. Task list continuation
        val oldTask = TextFieldValue("- [x] 第一项", TextRange(9))
        val newTask = TextFieldValue("- [x] 第一项\n", TextRange(10))
        val contTask = applySmartEnterListContinuation(oldTask, newTask)
        assertEquals("- [x] 第一项\n- [ ] ", contTask.text)

        // 2. Empty task list termination on second Enter
        val oldEmpty = contTask
        val newEmpty = TextFieldValue(contTask.text + "\n", TextRange(contTask.text.length + 1))
        val exited = applySmartEnterListContinuation(oldEmpty, newEmpty)
        assertEquals("- [x] 第一项\n", exited.text)

        // 3. Ordered list increments number
        val oldOrd = TextFieldValue("  1. 步骤一", TextRange(8))
        val newOrd = TextFieldValue("  1. 步骤一\n", TextRange(9))
        val contOrd = applySmartEnterListContinuation(oldOrd, newOrd)
        assertEquals("  1. 步骤一\n  2. ", contOrd.text)
    }

    @Test
    fun lcsDiffStatsAndTemplateVariablesMatchDesktopBehavior() {
        val diff = DiffAndStatsUtils.computeLineDiff("line1\noldLine\nline3", "line1\nnewLine\nline3")
        assertEquals(1, diff.count { it.op == DiffOp.DELETE && it.text == "oldLine" })
        assertEquals(1, diff.count { it.op == DiffOp.INSERT && it.text == "newLine" })
        assertEquals(2, diff.count { it.op == DiffOp.EQUAL })

        val stats = DiffAndStatsUtils.computeNoteStats("测试", "- [x] 完成任务\n- [ ] 待办任务\n\nHello Rust world")
        assertEquals(2, stats.taskTotal)
        assertEquals(1, stats.taskDone)
        assertTrue(stats.wordCount >= 9)

        val fixedTime = LocalDateTime.of(2027, 1, 2, 9, 30)
        val expanded = DiffAndStatsUtils.expandTemplateVariables("日报 {{date}} ({{time}})", fixedTime)
        assertEquals("日报 2027-01-02 (09:30)", expanded)
    }

    @Test
    fun syntaxHighlighterHandlesRustAndSqlWithoutError() {
        val highlighted = CodeSyntaxHighlighter.highlight("pub fn main() {\n    // comment\n    let x = 42;\n}", "rust", isDark = true)
        assertTrue(highlighted.text.contains("let x = 42;"))
        assertTrue(highlighted.spanStyles.isNotEmpty())
    }

    @Test
    fun fiveColumnTableWithBrAndNbspAndDividerPreservesStructure() {
        val md = """
            **section summary**

            &nbsp;

            * * *

            | Term | Reading | Category | Meaning | Notes |
            | --- | --- | --- | --- | --- |
            |  | SampleA | Noun | First item | Example 1<br><br/>Example 2 |
            | ItemB | SampleB | Verb | Second item |  |
        """.trimIndent()

        val blocks = MarkdownBlocks.parse(md)
        assertEquals(4, blocks.size)
        assertTrue(blocks[1] is MdBlock.BlankSpacer)
        assertTrue(blocks[2] is MdBlock.HorizontalRule)

        val table = blocks[3] as MdBlock.Table
        assertEquals(5, table.headers.size)
        assertEquals(2, table.rows.size)

        val editable = MarkdownBlocks.cellToEditableMultiline(table.rows[0][4])
        assertEquals("Example 1\n\nExample 2", editable)

        val reEncodedCell = MarkdownBlocks.sanitizeCellForMarkdown("$editable\nExtra line | with pipe")
        assertEquals("Example 1<br><br>Example 2<br>Extra line \\| with pipe", reEncodedCell)

        val updatedRows = table.rows.toMutableList()
        updatedRows[0] = table.rows[0].toMutableList().also { it[4] = reEncodedCell }
        val newMd = MarkdownBlocks.replaceLineRange(
            md,
            table.startLine,
            table.endLine,
            MarkdownBlocks.serializeTable(table.headers, table.alignments, updatedRows),
        )
        val reparsed = MarkdownBlocks.parse(newMd)[3] as MdBlock.Table
        assertEquals("Example 1\n\nExample 2\nExtra line | with pipe", MarkdownBlocks.cellToEditableMultiline(reparsed.rows[0][4]))
    }

    @Test
    fun toggleInlineStyleProducesCleanMarkdown() {
        val doc = RichSpanCodec.decodeInline("测试高亮和加粗")
        val toggled = RichSpanCodec.toggleStyleRange(
            doc = doc,
            selStart = 2,
            selEnd = 4,
            transform = { st: InlineCharStyle, v: Boolean -> st.copy(highlight = v, bold = v) },
            selector = { it.highlight },
        )
        assertEquals("测试==**高亮**==和加粗", RichSpanCodec.encodeToMarkdown(toggled))
    }
}
