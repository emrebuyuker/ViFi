package com.salticusteam.vifi.feature.structuredexam

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import coil.ImageLoader
import com.salticusteam.vifi.core.data.repository.fake.SampleQuestions
import com.salticusteam.vifi.core.designsystem.theme.ViFiTheme
import com.salticusteam.vifi.core.model.QuestionFigure
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A question figure opens full screen from its card (4.3.0, iOS `StructuredExamUITests` figure cases). */
@RunWith(AndroidJUnit4::class)
class QuestionFigureViewerTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val question = SampleQuestions.questions()[2].copy(
        figures = listOf(QuestionFigure("a.png", 600, 400), QuestionFigure("b.png", 600, 400)),
    )
    private var shown = 0

    /** Draws a small figure into the cache and loads it like a downloaded one. */
    private fun localImages(): QuestionFigureImages {
        val file = File(context.cacheDir, "figure-test.png")
        val bitmap = Bitmap.createBitmap(600, 400, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).apply {
            drawColor(Color.WHITE)
            drawCircle(300f, 200f, 120f, Paint().apply { color = Color.BLACK })
        }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return QuestionFigureImages(ImageLoader(context)) { Uri.fromFile(file).toString() }
    }

    private fun show(images: QuestionFigureImages, restoration: StateRestorationTester? = null) {
        val content = @Composable {
            ViFiTheme {
                QuestionFigureHost(figureImages = images, onViewerShown = { shown++ }) { onOpenFigure ->
                    QuestionCard(
                        question = question,
                        isAnswerRevealed = false,
                        onToggleAnswer = {},
                        figureImages = images,
                        onOpenFigure = onOpenFigure,
                        modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                    )
                }
            }
        }
        restoration?.setContent(content) ?: composeRule.setContent(content)
    }

    private fun waitUntilOpenable(tag: String) = composeRule.waitUntil(TIMEOUT_MILLIS) {
        composeRule.onAllNodes(hasTestTag(tag) and hasContentDescription("Şekil", substring = true))
            .fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun aLoadedFigure_opensFullScreen_andCloses() {
        show(localImages())
        waitUntilOpenable("questions.figure.3.2")
        composeRule.onNodeWithTag("questions.figure.3.2").assertHasClickAction().assertContentDescriptionEquals("Şekil 2")

        composeRule.onNodeWithTag("questions.figure.3.2").performClick()

        composeRule.onNodeWithTag("questions.figureViewer.image").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Şekil 2").assertIsDisplayed()
        // The cards underneath are out of the screen reader's reach.
        composeRule.onNodeWithTag("questions.card.3").assertDoesNotExist()
        assertEquals(1, shown)

        composeRule.onNodeWithTag("questions.figureViewer.close").performClick()

        composeRule.onNodeWithTag("questions.figureViewer").assertDoesNotExist()
        composeRule.onNodeWithTag("questions.card.3").assertIsDisplayed()
    }

    @Test
    fun theSystemBack_closesTheFigure() {
        val images = localImages()
        var back: (() -> Unit)? = null
        composeRule.setContent {
            back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher?.let { it::onBackPressed }
            ViFiTheme {
                QuestionFigureHost(figureImages = images, onViewerShown = {}) { onOpenFigure ->
                    QuestionCard(question, false, {}, images, onOpenFigure = onOpenFigure)
                }
            }
        }
        waitUntilOpenable("questions.figure.3.1")
        composeRule.onNodeWithTag("questions.figure.3.1").performClick()
        composeRule.onNodeWithTag("questions.figureViewer").assertExists()

        composeRule.runOnUiThread { back?.invoke() }

        composeRule.onNodeWithTag("questions.figureViewer").assertDoesNotExist()
    }

    @Test
    fun theOpenFigure_survivesRecreation() {
        val restoration = StateRestorationTester(composeRule)
        show(localImages(), restoration)
        waitUntilOpenable("questions.figure.3.2")
        composeRule.onNodeWithTag("questions.figure.3.2").performClick()

        restoration.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithTag("questions.figureViewer.image").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Şekil 2").assertIsDisplayed()
    }

    @Test
    fun aFigureThatCannotLoad_doesNotOpen() {
        show(QuestionFigureImages.Unavailable)

        // Not a button of its own: it stays part of the question for TalkBack.
        composeRule.onNodeWithTag("questions.figure.3.1", useUnmergedTree = true).performClick()

        composeRule.onNodeWithTag("questions.figureViewer").assertDoesNotExist()
        composeRule.onAllNodes(hasContentDescription("Şekil 1")).fetchSemanticsNodes().let { assertEquals(0, it.size) }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
    }
}
