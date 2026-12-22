package com.storescore.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.storescore.app.ui.screens.Catalog
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The real activity, before Android 13, where the app has to change its own language. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [32], qualifiers = "en-w411dp-h891dp-xhdpi")
class MainActivityTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    @Before fun catalog() = Catalog.warmUp()

    @Test fun `choosing Hebrew turns the whole app around at once, and English turns it back`() {
        rule.onNodeWithText("What kind of business?").assertIsDisplayed()
        rule.onNode(hasText("עברית") and hasClickAction()).performClick()
        rule.onNodeWithText("איזה עסק יש לך?").assertIsDisplayed()
        assertEquals(LayoutDirection.Rtl, rule.onNodeWithText("איזה עסק יש לך?").fetchSemanticsNode().layoutInfo.layoutDirection)
        rule.onNode(hasText("English") and hasClickAction()).performClick()
        rule.onNodeWithText("What kind of business?").assertIsDisplayed()
        assertEquals(LayoutDirection.Ltr, rule.onNodeWithText("What kind of business?").fetchSemanticsNode().layoutInfo.layoutDirection)
    }
}
