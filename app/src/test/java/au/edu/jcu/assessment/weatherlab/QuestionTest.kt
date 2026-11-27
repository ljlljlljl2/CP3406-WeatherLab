package au.edu.jcu.assessment.weatherlab

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuestionTest {
    @Test fun comparisonUsesTheSelectedMetric() {
        val (singapore, townsville) = sampleReadings
        assertEquals(Answer.SECOND, Question(Metric.WIND, singapore, townsville).correct)
        assertEquals(Answer.FIRST, Question(Metric.HUMIDITY, singapore, townsville).correct)
    }

    @Test fun equalDisplayedValuesAreATie() {
        val singapore = sampleReadings[0].copy(temperature = 29.01)
        val townsville = sampleReadings[1].copy(temperature = 29.02)
        assertEquals(Answer.TIE, Question(Metric.TEMPERATURE, singapore, townsville).correct)
    }

    @Test fun explanationUsesTheVisibleUnits() {
        val (singapore, townsville) = sampleReadings
        assertTrue(Question(Metric.WIND, singapore, townsville).explanation().contains("19.0 km/h"))
    }
}
