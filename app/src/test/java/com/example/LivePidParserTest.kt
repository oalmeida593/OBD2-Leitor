package com.example

import com.example.obd.LivePidParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LivePidParserTest {

    @Test
    fun parseRpm_decodesSpacedAndCompact() {
        assertEquals(2000f, LivePidParser.parseRpm("41 0C 1F 40")!!, 0.01f)
        assertEquals(800f, LivePidParser.parseRpm("010C\r410C0C80>")!!, 0.01f)
        assertNull(LivePidParser.parseRpm("NO DATA"))
    }

    @Test
    fun parseSpeed_decodesKmh() {
        assertEquals(72f, LivePidParser.parseSpeedKmh("41 0D 48")!!, 0.01f)
        assertEquals(0f, LivePidParser.parseSpeedKmh("410D00")!!, 0.01f)
        assertNull(LivePidParser.parseSpeedKmh("SEARCHING...\rNO DATA"))
    }

    @Test
    fun parseThrottleAndLoad_decodesPercentage() {
        assertEquals(100f, LivePidParser.parseThrottlePct("41 11 FF")!!, 0.01f)
        assertEquals(0f, LivePidParser.parseThrottlePct("411100")!!, 0.01f)
        assertEquals(50.196f, LivePidParser.parseEngineLoadPct("41 04 80")!!, 0.05f)
    }

    @Test
    fun parseCoolant_appliesMinus40Offset() {
        assertEquals(90f, LivePidParser.parseCoolantC("41 05 82")!!, 0.01f)
        assertEquals(-40f, LivePidParser.parseCoolantC("410500")!!, 0.01f)
    }

    @Test
    fun parseVoltage_handlesAtrvFormats() {
        assertEquals(13.8f, LivePidParser.parseVoltage("13.8V\r>")!!, 0.01f)
        assertEquals(12.4f, LivePidParser.parseVoltage("12.4")!!, 0.01f)
        assertNull(LivePidParser.parseVoltage("?"))
        assertNull(LivePidParser.parseVoltage("NO DATA"))
    }
}
