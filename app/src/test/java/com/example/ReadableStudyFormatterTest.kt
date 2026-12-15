package com.example

import com.example.data.repository.ReadableStudyFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadableStudyFormatterTest {

    @Test
    fun stripsMarkdownAndCodeBlocksIntoCleanStudyNotes() {
        val raw = """
            ### Gauss's Law Summary
            ```markdown
            **Electric Flux** = `Φ`
            ```
            * **Formula**: Φ = q / ε0
            - SI Unit: N·m²/C
        """.trimIndent()

        val formatted = ReadableStudyFormatter.formatReadableStudyText(raw)
        assertFalse(formatted.contains("###"))
        assertFalse(formatted.contains("**"))
        assertFalse(formatted.contains("```"))
        assertFalse(formatted.contains("`"))
        assertTrue(formatted.contains("Gauss's Law Summary"))
        assertTrue(formatted.contains("• Formula: Φ = q / ε0"))
        assertTrue(formatted.contains("• SI Unit: N·m²/C"))
    }

    @Test
    fun convertsLatexMathIntoReadableSymbols() {
        val raw = """
            Use ${'$'}${'$'}\frac{F}{q} = k \times \frac{Q}{r^{2}}${'$'}${'$'} and ${'$'}\Delta V = \sqrt{2}${'$'} \rightarrow \theta = 45^\circ.
        """.trimIndent()

        val formatted = ReadableStudyFormatter.formatReadableStudyText(raw)
        assertFalse(formatted.contains("\\frac"))
        assertFalse(formatted.contains("\\times"))
        assertFalse(formatted.contains("\\sqrt"))
        assertFalse(formatted.contains("$"))
        assertTrue(formatted.contains("F/q = k × Q/r²"))
        assertTrue(formatted.contains("ΔV = √(2)"))
        assertTrue(formatted.contains("→ θ = 45°"))
    }

    @Test
    fun handlesEmptyAndWhitespaceCleanly() {
        assertEquals("", ReadableStudyFormatter.formatReadableStudyText(""))
        assertEquals("Clean line", ReadableStudyFormatter.formatReadableStudyText("\n\nClean line  \n\n"))
    }
}
