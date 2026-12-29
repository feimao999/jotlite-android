package io.github.feimao999.jotlite

import io.github.feimao999.jotlite.ui.editor.InlineCharStyle
import io.github.feimao999.jotlite.ui.editor.MarkdownBlocks
import io.github.feimao999.jotlite.ui.editor.MdBlock
import io.github.feimao999.jotlite.ui.editor.RichSpanCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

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
