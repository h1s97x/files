package com.zenkit.files.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FileSearchTest {

    private val entries = listOf(
        FileEntry("/r/假期计划.docx", "假期计划.docx", false, 10, 1),
        FileEntry("/r/Plan_2026.docx", "Plan_2026.docx", false, 10, 1),
        FileEntry("/r/Camera", "Camera", true, 0, 1),
        FileEntry("/r/报告 final.PDF", "报告 final.PDF", false, 10, 1),
    )

    @Test
    fun tokensSplitOnAsciiAndFullWidthSpaces() {
        assertEquals(listOf("报告", "pdf"), FileSearch.tokens("  报告\u3000PDF  报告 "))
        assertEquals(listOf("a", "b", "c"), FileSearch.tokens("a\tb\nc\u3000a"))
        assertTrue(FileSearch.tokens("   ").isEmpty())
    }

    @Test
    fun matchesIsCaseInsensitiveAndAndCombined() {
        assertTrue(FileSearch.matches("Plan_2026.docx", "plan"))
        assertTrue(FileSearch.matches("Plan_2026.docx", "plan 2026"))
        assertTrue(FileSearch.matches("报告 final.PDF", "报告  final"))
        assertFalse(FileSearch.matches("Plan_2026.docx", "plan 2025"))
        assertTrue(FileSearch.matches("任意名称", "  "))
    }

    @Test
    fun filterReturnsAllWhenQueryBlank() {
        assertEquals(entries, FileSearch.filter(entries, " "))
        assertEquals(entries, FileSearch.filter(entries, ""))
    }

    @Test
    fun filterSelectsMatchingEntries() {
        assertEquals(listOf("假期计划.docx"), FileSearch.filter(entries, "假期").map { it.name })
        assertEquals(listOf("Plan_2026.docx"), FileSearch.filter(entries, "2026 docx").map { it.name })
        assertEquals(listOf("Camera"), FileSearch.filter(entries, "cam").map { it.name })
        assertTrue(FileSearch.filter(entries, "不存在").isEmpty())
    }
}
