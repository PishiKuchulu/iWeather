package com.pishi.iweather

import com.pishi.iweather.ui.aqiGaugeFraction
import com.pishi.iweather.ui.precipBarFractions
import com.pishi.iweather.ui.precipExpectedMm
import com.pishi.iweather.ui.precipMaxProbability
import com.pishi.iweather.ui.tempRangeSegment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Reference-image chart geometry: range bars, AQI gauge and precipitation bars. */
class RedesignMathTest {

    @Test
    fun tempRangeSegmentPositionsInsideForecastRange() {
        val segment = tempRangeSegment(20.0, 30.0, 10.0, 40.0)
        assertEquals(1f / 3f, segment.start, 0.0001f)
        assertEquals(2f / 3f, segment.end, 0.0001f)
    }

    @Test
    fun tempRangeSegmentNormalizesAndClamps() {
        val reversed = tempRangeSegment(35.0, 5.0, 40.0, 10.0)
        assertEquals(0f, reversed.start, 0.0001f)
        assertEquals(5f / 6f, reversed.end, 0.0001f)
    }

    @Test
    fun tempRangeSegmentFlatForecastIsFullWidth() {
        val segment = tempRangeSegment(18.0, 18.0, 18.0, 18.0)
        assertEquals(0f, segment.start, 0.0001f)
        assertEquals(1f, segment.end, 0.0001f)
    }

    @Test
    fun aqiGaugeUsesReadableSaturatingScales() {
        assertEquals(0.5f, aqiGaugeFraction(150, us = true), 0.0001f)
        assertEquals(0.5f, aqiGaugeFraction(60, us = false), 0.0001f)
        assertEquals(1f, aqiGaugeFraction(500, us = true), 0.0001f)
        assertEquals(0f, aqiGaugeFraction(-5, us = false), 0.0001f)
    }

    @Test
    fun precipBarsKeepUnknownAsGapAndClampKnown() {
        assertEquals(listOf(0f, 0.4f, null, 1f), precipBarFractions(listOf(0, 40, null, 140)))
    }

    @Test
    fun precipSummariesRequireCompleteData() {
        assertEquals(2.4, precipExpectedMm(listOf(1.0, 1.4))!!, 0.0001)
        assertNull(precipExpectedMm(listOf(1.0, null)))
        assertEquals(80, precipMaxProbability(listOf(10, 80, 40)))
        assertNull(precipMaxProbability(listOf(10, null)))
    }
}
