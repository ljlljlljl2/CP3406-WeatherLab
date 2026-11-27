package au.edu.jcu.assessment.weatherlab

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LabTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun learnerCanAnswerAnOfflineQuestionAndNavigateToSettings() {
        compose.onNodeWithText("Wind speed").performClick()
        compose.onNodeWithText("Which city has faster wind?").assertIsDisplayed()
        compose.onNode(hasText("Townsville") and hasClickAction()).performClick()
        compose.onNodeWithText("Correct").assertExists()
        compose.onNodeWithText("Settings").performClick()
        compose.onNodeWithText("Save progress on this device").assertExists()
    }

    @Test fun roomAggregatesAttemptsIgnoresDuplicateAndClearsHistory() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, LabDatabase::class.java).build()
        try {
            val dao = db.progress()
            val result = Attempt("round-1", Metric.WIND.name, true)
            dao.insert(result)
            dao.insert(result)
            dao.insert(Attempt("round-2", Metric.WIND.name, false))
            assertEquals(listOf(TopicStats(Metric.WIND.name, 2, 1)), dao.stats().first())
            dao.clear()
            assertTrue(dao.stats().first().isEmpty())
        } finally {
            db.close()
        }
    }
}
