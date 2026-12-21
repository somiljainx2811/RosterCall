package com.somil.rostercall

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files
import java.time.LocalDateTime

class StoreTest {
    private fun store() = Store(Files.createTempDirectory("fc").toFile()) { LocalDateTime.of(2026, 12, 13, 15, 43, 59) }

    @Test fun markOnceAndExport() {
        val s = store()
        assertTrue(s.markAttendance("Asha"))
        assertFalse(s.markAttendance("Asha"))
        assertFalse(s.markAttendance("Unknown"))
        val report = s.exportDay("2026-12-13", listOf("Asha", "Ravi")).readText()
        assertTrue(report.contains("| Asha |"))
        assertTrue(report.contains("- Ravi"))
    }

    @Test fun sanitizeLikeDesktop() {
        assertEquals("Somil_Jain", sanitizeName("  Somil Jain "))
        assertEquals("a_b", sanitizeName("__a/b--"))
        assertEquals("", sanitizeName("!!!"))
    }

    @Test fun matchesClosestAndRejectsFar() {
        val g = Gallery(listOf("A", "B"), listOf(l2(floatArrayOf(1f, 0f)), l2(floatArrayOf(0f, 1f))))
        assertEquals("A", decide(g.match(l2(floatArrayOf(0.9f, 0.1f))), 0.6f))
        assertEquals("Unknown", decide(g.match(l2(floatArrayOf(0.7f, 0.7f))), 0.8f))
    }
}
