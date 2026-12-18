package com.example.recipebook

import android.graphics.Bitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class CookingScreenshotsTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun cookingWorkflowAndScreenshots() {
        val name = "Lemon tea ${System.currentTimeMillis() % 100000}"
        awaitText("+ Add Recipe")
        compose.onNodeWithText("+ Add Recipe").performClick()
        compose.onNodeWithText("Recipe name").performTextInput(name)
        compose.onNodeWithText("Ingredients").performTextInput("Tea, lemon")
        compose.onNodeWithText("Save Recipe").performScrollTo().performClick()
        awaitText("Search recipes")
        compose.onNodeWithText("Search recipes").performTextInput(name)
        awaitText(name)
        compose.onNodeWithText(name).performClick()
        awaitText("Start cooking session")
        detailScroll("Start cooking session")
        compose.onNodeWithText("Start cooking session").performClick()
        awaitText("1 / 3 · Preparing")
        detailScroll("1 / 3 · Preparing")
        screenshot("01-preparation.png")
        compose.onNodeWithTag("ingredient-0").performScrollTo().performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("1 of 2 ingredients ready").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("ingredient-1").performScrollTo().performClick()
        awaitText("2 of 2 ingredients ready")
        detailScroll("Begin cooking")
        compose.onNodeWithText("Begin cooking").assertIsEnabled().performClick()
        awaitText("2 / 3 · Cooking")
        detailScroll("2 / 3 · Cooking")
        compose.onNodeWithTag("ratingRow").performScrollToNode(hasText("4 ★"))
        compose.onNodeWithText("4 ★").performClick()
        screenshot("02-cooking.png")
        detailScroll("Finish & save to journal")
        compose.onNodeWithText("Finish & save to journal").performClick()
        detailScroll("Recipe history · 1 completed")
        compose.onNodeWithText("Recipe history · 1 completed").assertExists()
        detailScroll("‹ Back")
        compose.onNodeWithText("‹ Back").performClick()
        awaitText("Cooking journal")
        compose.onNodeWithText("Cooking journal").performClick()
        awaitText("Completed history")
        compose.onNodeWithTag("journalList").performScrollToNode(hasText(name))
        compose.onNodeWithText(name).assertExists()
        screenshot("03-journal.png")
    }

    private fun detailScroll(text: String) {
        compose.onNodeWithTag("detailList").performScrollToNode(hasText(text))
    }

    private fun awaitText(text: String) {
        compose.waitUntil(15000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun screenshot(name: String) {
        compose.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.waitForIdleSync()
        val bitmap = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
        val folder = File(instrumentation.targetContext.getExternalFilesDir(null), "screenshots")
        check(folder.exists() || folder.mkdirs())
        File(folder, name).outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        bitmap.recycle()
    }
}
