package com.galaxy.ring.ble

import com.galaxy.ring.data.ScreenBrightness

/**
 * Probe helper for the 4-level ring screen brightness (Off | Dim | Soft | Strong).
 *
 * The working BLE key/payload is not known yet, so the caller tries [orderedCandidates] one by one,
 * logs every TX/RX with [describe], and caches the first candidate the ring answers
 * (MonitoringSettings.brightnessKey / brightnessShape).
 * Candidate keys: 0x0285, 0x0208, 0x0266, 0x0306, 0x0307 with level 0/1/2/3.
 * Payload shapes are probe guesses: [level] and [on(0/1), level].
 */
object BrightnessProbe {

    const val BLE_KEY_SCREEN_CONTROL = 0x0285

    val CANDIDATE_KEYS: List<Int> = listOf(0x0285, 0x0208, 0x0266, 0x0306, 0x0307)

    const val SHAPE_LEVEL_ONLY = 0
    const val SHAPE_ON_PLUS_LEVEL = 1

    val KNOWN_BAD_KEYS: Set<Int> = setOf(0x0208)

    data class Candidate(val key: Int, val shape: Int)

    fun isKnownBadKey(key: Int): Boolean = key in KNOWN_BAD_KEYS

    fun candidates(): List<Candidate> = CANDIDATE_KEYS.flatMap { key ->
        listOf(Candidate(key, SHAPE_LEVEL_ONLY), Candidate(key, SHAPE_ON_PLUS_LEVEL))
    }

    /**
     * The cached working candidate is tried first, then the rest in probe order.
     * Any cached key matching [KNOWN_BAD_KEYS] (such as 0x0208, which only ever returns ACK-empty)
     * is ignored so reconnect does not keep sending the wrong key.
     */
    fun orderedCandidates(cachedKey: Int?, cachedShape: Int?): List<Candidate> {
        val all = candidates()
        if (cachedKey == null || cachedShape == null || isKnownBadKey(cachedKey)) return all
        val cached = Candidate(cachedKey, cachedShape)
        return listOf(cached) + all.filter { it != cached }
    }

    /**
     * Primary command path for Off/On: key 0x0285, WRITE, payload single byte 0x00 (off) or 0x01 (on).
     * For SHAPE_LEVEL_ONLY (shape 0): Off -> 0x00, Dim/Soft/Strong -> 0x01 (on).
     * For SHAPE_ON_PLUS_LEVEL (shape 1): Off -> [0x00, 0x00], On -> [0x01, level].
     */
    fun payload(shape: Int, brightness: ScreenBrightness): ByteArray = when (shape) {
        SHAPE_ON_PLUS_LEVEL -> byteArrayOf(
            (if (brightness == ScreenBrightness.OFF) 0 else 1).toByte(),
            (if (brightness == ScreenBrightness.OFF) 0 else brightness.level).toByte()
        )
        else -> byteArrayOf(
            (if (brightness == ScreenBrightness.OFF) 0x00 else 0x01).toByte()
        )
    }

    fun buildCommand(candidate: Candidate, brightness: ScreenBrightness): ByteArray =
        Protocol.encodeFrame(
            flag = Protocol.FLAG_COMMAND,
            key = candidate.key,
            keyFlag = Protocol.KEY_FLAG_WRITE,
            data = payload(candidate.shape, brightness)
        )

    /** True when an incoming frame carries the key that was just probed (an answer from the ring). */
    fun isResponseFor(frame: Protocol.Frame, candidate: Candidate): Boolean = frame.key == candidate.key

    /**
     * Checks if a frame carries a strong confirmation for the brightness candidate:
     * - Must match candidate key.
     * - 0x0208 is known-bad; never count as success or confirm.
     * - Ring ACK (flag 0x11 or empty payload) must NOT count as success.
     * - Requires a stronger signal: non-empty status payload or explicit success byte (data.isNotEmpty()).
     */
    fun isConfirmedResponse(frame: Protocol.Frame, candidate: Candidate): Boolean {
        if (frame.key != candidate.key) return false
        if (isKnownBadKey(frame.key) || frame.key == 0x0208) return false
        if (frame.flag == Protocol.FLAG_ACK && frame.data.isEmpty()) return false
        if (frame.data.isEmpty()) return false
        return true
    }

    /** Text for AppLog TX lines. */
    fun describe(candidate: Candidate, brightness: ScreenBrightness): String {
        val hex = payload(candidate.shape, brightness).joinToString(" ") { "%02X".format(it) }
        return "Brightness probe TX key=0x%04X shape=%d level=%d (%s) payload=[%s]".format(
            candidate.key, candidate.shape, brightness.level, brightness.label, hex
        )
    }
}
