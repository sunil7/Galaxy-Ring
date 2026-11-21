package com.galaxy.ring.ble

import com.galaxy.ring.data.ScreenBrightness
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrightnessProbeTest {

    @Test
    fun candidateKeysFollowProbeOrder() {
        assertEquals(listOf(0x0285, 0x0208, 0x0266, 0x0306, 0x0307), BrightnessProbe.CANDIDATE_KEYS)
        val all = BrightnessProbe.candidates()
        assertEquals(10, all.size) // 5 keys x 2 payload shapes
        assertEquals(0x0285, all.first().key)
    }

    @Test
    fun payloadShapesCarryTheLevel() {
        // Primary command path (SHAPE_LEVEL_ONLY): Off -> 0x00, On (Dim/Soft/Strong) -> 0x01
        assertArrayEquals(
            byteArrayOf(0x01),
            BrightnessProbe.payload(BrightnessProbe.SHAPE_LEVEL_ONLY, ScreenBrightness.SOFT)
        )
        assertArrayEquals(
            byteArrayOf(0x00),
            BrightnessProbe.payload(BrightnessProbe.SHAPE_LEVEL_ONLY, ScreenBrightness.OFF)
        )
        assertArrayEquals(
            byteArrayOf(0x01, 0x03),
            BrightnessProbe.payload(BrightnessProbe.SHAPE_ON_PLUS_LEVEL, ScreenBrightness.STRONG)
        )
        assertArrayEquals(
            byteArrayOf(0x00, 0x00),
            BrightnessProbe.payload(BrightnessProbe.SHAPE_ON_PLUS_LEVEL, ScreenBrightness.OFF)
        )
    }

    @Test
    fun commandIsAValidRwfitFrame() {
        val candidate = BrightnessProbe.Candidate(0x0285, BrightnessProbe.SHAPE_LEVEL_ONLY)
        val bytes = BrightnessProbe.buildCommand(candidate, ScreenBrightness.OFF)
        val frame = Protocol.parseFramesFromStream(bytes).first[0]
        assertEquals(0x0285, frame.key)
        assertEquals(Protocol.KEY_FLAG_WRITE, frame.keyFlag)
        assertArrayEquals(byteArrayOf(0x00), frame.data)
        assertTrue(frame.crcOk)
        assertTrue(BrightnessProbe.isResponseFor(frame, candidate))
    }

    @Test
    fun cachedCandidateIsTriedFirstWithoutDuplicates() {
        val ordered = BrightnessProbe.orderedCandidates(0x0266, BrightnessProbe.SHAPE_ON_PLUS_LEVEL)
        assertEquals(BrightnessProbe.Candidate(0x0266, BrightnessProbe.SHAPE_ON_PLUS_LEVEL), ordered.first())
        assertEquals(10, ordered.size)
        assertEquals(10, ordered.toSet().size)
        assertEquals(BrightnessProbe.candidates(), BrightnessProbe.orderedCandidates(null, null))
    }

    @Test
    fun cachedCandidateIgnoresKnownBad0x0208() {
        val ordered = BrightnessProbe.orderedCandidates(0x0208, BrightnessProbe.SHAPE_LEVEL_ONLY)
        // 0x0208 is known-bad and must NOT be promoted to first position; 0x0285 remains first
        assertEquals(0x0285, ordered.first().key)
        assertEquals(BrightnessProbe.candidates(), ordered)
    }

    @Test
    fun ackOnlyResponseIsNotConfirmed() {
        val candidate = BrightnessProbe.Candidate(0x0285, BrightnessProbe.SHAPE_LEVEL_ONLY)
        // Ring ACK with flag 0x11 and empty data (e.g. "02 85 00")
        val ackFrame = Protocol.Frame(
            flag = Protocol.FLAG_ACK,
            key = 0x0285,
            keyFlag = Protocol.KEY_FLAG_WRITE,
            data = byteArrayOf(),
            fullPayload = byteArrayOf(0x02, 0x85.toByte(), 0x00),
            crcOk = true
        )
        assertFalse(BrightnessProbe.isConfirmedResponse(ackFrame, candidate))
    }

    @Test
    fun strongerSignalResponseIsConfirmed() {
        val candidate = BrightnessProbe.Candidate(0x0285, BrightnessProbe.SHAPE_LEVEL_ONLY)
        // Frame with matching key and non-empty status payload
        val statusFrame = Protocol.Frame(
            flag = Protocol.FLAG_COMMAND,
            key = 0x0285,
            keyFlag = Protocol.KEY_FLAG_WRITE,
            data = byteArrayOf(0x01),
            fullPayload = byteArrayOf(0x02, 0x85.toByte(), 0x00, 0x01),
            crcOk = true
        )
        assertTrue(BrightnessProbe.isConfirmedResponse(statusFrame, candidate))
    }

    @Test
    fun knownBad0x0208NeverConfirmed() {
        val candidate = BrightnessProbe.Candidate(0x0208, BrightnessProbe.SHAPE_LEVEL_ONLY)
        val statusFrame = Protocol.Frame(
            flag = Protocol.FLAG_COMMAND,
            key = 0x0208,
            keyFlag = Protocol.KEY_FLAG_WRITE,
            data = byteArrayOf(0x01),
            fullPayload = byteArrayOf(0x02, 0x08, 0x00, 0x01),
            crcOk = true
        )
        assertFalse(BrightnessProbe.isConfirmedResponse(statusFrame, candidate))
    }

    @Test
    fun describeLogsKeyShapeLevelAndPayload() {
        val textOff = BrightnessProbe.describe(
            BrightnessProbe.Candidate(0x0285, BrightnessProbe.SHAPE_LEVEL_ONLY),
            ScreenBrightness.OFF
        )
        assertTrue(textOff.contains("key=0x0285"))
        assertTrue(textOff.contains("level=0"))
        assertTrue(textOff.contains("payload=[00]"))

        val textOn = BrightnessProbe.describe(
            BrightnessProbe.Candidate(0x0285, BrightnessProbe.SHAPE_LEVEL_ONLY),
            ScreenBrightness.SOFT
        )
        assertTrue(textOn.contains("key=0x0285"))
        assertTrue(textOn.contains("level=2"))
        assertTrue(textOn.contains("payload=[01]"))
    }
}
