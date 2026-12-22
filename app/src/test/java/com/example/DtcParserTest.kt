package com.example

import com.example.obd.DtcCatalog
import com.example.obd.DtcParser
import com.example.obd.toSpacedHex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DtcParserTest {

    @Test
    fun decodeTwoBytes_convertsAllCategoriesCorrectly() {
        assertEquals("P0133", DtcParser.decodeTwoBytesToDtc("0133"))
        assertEquals("P0301", DtcParser.decodeTwoBytesToDtc("0301"))
        assertEquals("P1234", DtcParser.decodeTwoBytesToDtc("1234"))
        assertEquals("C0035", DtcParser.decodeTwoBytesToDtc("4035"))
        assertEquals("B0001", DtcParser.decodeTwoBytesToDtc("8001"))
        assertEquals("U0100", DtcParser.decodeTwoBytesToDtc("C100"))
        assertNull(DtcParser.decodeTwoBytesToDtc("0000"))
        assertNull(DtcParser.decodeTwoBytesToDtc("XYZ"))
    }

    @Test
    fun parseMode03_canSingleFrameWithCountByte() {
        val raw = "43 02 01 33 03 01\r>"
        val outcome = DtcParser.parseMode03(raw)
        assertTrue(outcome is DtcParser.ParseOutcome.Codes)
        assertEquals(listOf("P0133", "P0301"), (outcome as DtcParser.ParseOutcome.Codes).codes)
    }

    @Test
    fun parseMode03_canCompactWithoutSpaces() {
        val raw = "430301714035C100"
        val outcome = DtcParser.parseMode03(raw)
        assertEquals(
            DtcParser.ParseOutcome.Codes(listOf("P0171", "C0035", "U0100")),
            outcome,
        )
    }

    @Test
    fun parseMode03_legacyIso9141WithPadding() {
        val raw = "43 01 33 04 20 00 00"
        val outcome = DtcParser.parseMode03(raw)
        assertEquals(
            DtcParser.ParseOutcome.Codes(listOf("P0133", "P0420")),
            outcome,
        )
    }

    @Test
    fun parseMode03_isoTpMultiFrame() {
        val raw = """
            SEARCHING...
            00A
            0: 43 04 01 33 03 00
            1: 04 20 C1 00 00 00
        """.trimIndent()
        val outcome = DtcParser.parseMode03(raw)
        assertEquals(
            DtcParser.ParseOutcome.Codes(listOf("P0133", "P0300", "P0420", "U0100")),
            outcome,
        )
    }

    @Test
    fun parseMode03_noDataAndZeroCodes() {
        assertEquals(DtcParser.ParseOutcome.NoData, DtcParser.parseMode03("NO DATA\r>"))
        assertEquals(DtcParser.ParseOutcome.NoData, DtcParser.parseMode03("SEARCHING...\rNO DATA"))
        assertEquals(
            DtcParser.ParseOutcome.Codes(emptyList()),
            DtcParser.parseMode03("43 00"),
        )
        assertEquals(
            DtcParser.ParseOutcome.Codes(emptyList()),
            DtcParser.parseMode03("43 00 00 00 00 00 00"),
        )
    }

    @Test
    fun parseMode03_errorMessages() {
        val unable = DtcParser.parseMode03("UNABLE TO CONNECT")
        assertTrue(unable is DtcParser.ParseOutcome.Error)

        val busInit = DtcParser.parseMode03("BUS INIT: ...ERROR")
        assertTrue(busInit is DtcParser.ParseOutcome.Error)
    }

    @Test
    fun mode04_confirmationCheck() {
        assertTrue(DtcParser.isMode04Confirmed("44\r>"))
        assertTrue(DtcParser.isMode04Confirmed("44 00 00"))
        assertTrue(DtcParser.isMode04Confirmed("OK\r>"))
        assertFalse(DtcParser.isMode04Confirmed("NO DATA"))
        assertFalse(DtcParser.isMode04Confirmed("7F 04 22"))
    }

    @Test
    fun dtcCatalog_returnsKnownAndNullForUnknown() {
        assertNotNull(DtcCatalog.lookup("P0301"))
        assertNotNull(DtcCatalog.lookup("u0100"))
        assertNull(DtcCatalog.lookup("P9999"))
    }

    @Test
    fun parseMode03WithHex_preservesOriginalTwoByteHexWord() {
        val raw = "43 02 01 33 C1 00"
        val outcome = DtcParser.parseMode03WithHex(raw)
        assertTrue(outcome is DtcParser.DetailedParseOutcome.Codes)
        val pairs = (outcome as DtcParser.DetailedParseOutcome.Codes).pairs
        assertEquals(2, pairs.size)
        assertEquals("P0133", pairs[0].code)
        assertEquals("0133", pairs[0].rawHexWord)
        assertEquals("U0100", pairs[1].code)
        assertEquals("C100", pairs[1].rawHexWord)
    }

    @Test
    fun byteArrayToSpacedHex_formatsCorrectly() {
        val bytes = byteArrayOf(0x43, 0x02, 0x01, 0x33, 0x0D)
        assertEquals("43 02 01 33 0D", bytes.toSpacedHex())
    }
}
