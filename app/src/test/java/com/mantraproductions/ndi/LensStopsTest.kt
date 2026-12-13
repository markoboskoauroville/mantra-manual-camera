package com.mantraproductions.ndi

import org.junit.Assert.assertEquals
import org.junit.Test

/** v223: the Pixel 7's cameras as `dumpsys media.camera` printed them on 13.12.2026, and the keys they must make. */
class LensStopsTest {
    private val pixel7 = mapOf(
        "0" to CameraCatalogue.Cam("0", "Back", 6.81f, 9.792f, 0.67044258f, 8f, listOf("2", "4", "3"), 9.52f, 1.85f, 12),
        "2" to CameraCatalogue.Cam("2", "Back", 6.81f, 9.792f, 1f, 8f, minFocus = 9.52f, megapixels = 12),
        "4" to CameraCatalogue.Cam("4", "Back", 6.81f, 4.896f, 1f, 8f, minFocus = 9.52f, megapixels = 12),
        "3" to CameraCatalogue.Cam("3", "Back", 2.35f, 5.04f, 1f, 8f, minFocus = 0f, megapixels = 12),
        "1" to CameraCatalogue.Cam("1", "Front", 2.74f, 4.1968f, 0.8958f, 10f, listOf("6", "5"), 0f, 2.2f, 8),
        "6" to CameraCatalogue.Cam("6", "Front", 2.74f, 4.1968f, 1f, 8f),
        "5" to CameraCatalogue.Cam("5", "Front", 2.74f, 4.6848f, 1f, 10f),
    )

    @Test fun pixel7HasFourKeys() {
        val stops = CameraCatalogue.plan(pixel7, listOf("0", "1"))
        assertEquals(listOf("0.7x ultra wide", "1x main", "2x crop", "front"), stops.map { it.label })
        assertEquals(listOf(false, true, true, false), stops.map { it.canFocus })
        assertEquals(listOf("3", null, "4", null), stops.map { it.sensorId })
        assertEquals(0.6704f, stops[0].zoom, 0.001f)
        assertEquals(2f, stops[2].zoom, 0.001f)
        assertEquals(listOf("0", "0", "0", "1"), stops.map { it.id })
        assertEquals(listOf("3", null, null, null), stops.map { it.physicalId })   // v224: the ultra wide through its own camera
    }

    @Test fun physicalMembersListedAsCamerasAreNotOfferedTwice() {
        val stops = CameraCatalogue.plan(pixel7, listOf("0", "1", "2", "3", "4"))
        assertEquals(4, stops.size)
    }

    @Test fun aRealTelephotoIsCalledTele() {
        val cams = mapOf(
            "0" to CameraCatalogue.Cam("0", "Back", 6.9f, 9.8f, 0.5f, 30f, listOf("2", "3"), 10f),
            "2" to CameraCatalogue.Cam("2", "Back", 2.2f, 6.3f, minFocus = 0f),
            "3" to CameraCatalogue.Cam("3", "Back", 19.7f, 5.6f, minFocus = 5f),
        )
        assertEquals(listOf("0.5x ultra wide", "1x main", "5x tele"), CameraCatalogue.plan(cams, listOf("0")).map { it.label })
    }

    @Test fun ratioWords() {
        assertEquals("0.7x", CameraCatalogue.ratioLabel(0.6704f))
        assertEquals("2x", CameraCatalogue.ratioLabel(1.98f))
        assertEquals("2.5x", CameraCatalogue.ratioLabel(2.5f))
    }
}
