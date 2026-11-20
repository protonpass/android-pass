/*
 * Copyright (c) 2026 Proton AG
 * This file is part of Proton AG and Proton Pass.
 *
 * Proton Pass is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Proton Pass is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with Proton Pass.  If not, see <https://www.gnu.org/licenses/>.
 */

package proton.android.pass.features.itemcreate.identity

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Rule
import org.junit.Test
import proton.android.pass.commonui.api.PassTheme
import proton.android.pass.features.itemcreate.common.UIHiddenState
import proton.android.pass.features.itemcreate.identity.ui.inputfields.SocialSecurityNumberInput
import proton.android.pass.features.itemcreate.login.SSN_CONCEALED_LENGTH
import proton.android.pass.test.HiltComponentActivity
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@HiltAndroidTest
class SocialSecurityNumberInputTest {

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule<HiltComponentActivity>()

    private val changes = mutableListOf<String>()
    private var secret = ""
    private var focused = false
    private var hidden by mutableStateOf<UIHiddenState>(UIHiddenState.Empty(""))

    @Test
    fun insertMidTextKeepsTheCursorAfterTheInsertedCharacter() {
        show()
        typeAbcdAndPlaceCursorAfterB()

        field().performTextInput("X")
        composeTestRule.waitForIdle()

        assertEquals("abXcd", fieldText())
        assertEquals(TextRange(3), fieldSelection())
        assertEquals("abXcd", changes.last())
    }

    @Test
    fun cursorStaysPutAfterTheEchoSettleWindowHasPassed() {
        show()
        typeAbcdAndPlaceCursorAfterB()
        field().performTextInput("X")
        composeTestRule.waitForIdle()

        Thread.sleep(SETTLE_WAIT_MILLIS)
        composeTestRule.waitForIdle()

        assertEquals("abXcd", fieldText())
        assertEquals(TextRange(3), fieldSelection())
    }

    @Test
    fun aConcealedValueExposesOnlyThePlaceholderAndForwardsNoChange() {
        secret = SECRET
        hidden = UIHiddenState.Concealed("")
        show()

        assertEquals("x".repeat(SSN_CONCEALED_LENGTH), fieldText())
        assertTrue(SECRET !in fieldText())
        assertTrue(changes.isEmpty())
    }

    @Test
    fun aConcealedValueIsRenderedAsBullets() {
        secret = SECRET
        hidden = UIHiddenState.Concealed("")
        show()

        assertEquals(MASK.toString().repeat(SSN_CONCEALED_LENGTH), renderedText())
    }

    @Test
    fun aConcealedValueIsFlaggedAsAPassword() {
        secret = SECRET
        hidden = UIHiddenState.Concealed("")
        show()

        assertTrue(fieldIsPassword())
    }

    @Test
    fun anEmptyValueIsFlaggedAsAPassword() {
        show()

        assertTrue(fieldIsPassword())
    }

    @Test
    fun aRevealedValueStaysFlaggedAsAPasswordWhileItIsReadable() {
        secret = SECRET
        hidden = UIHiddenState.Concealed("")
        show()

        field().performClick()
        composeTestRule.waitForIdle()

        assertEquals(SECRET, fieldText())
        assertTrue(fieldIsPassword())
    }

    @Test
    fun focusingAConcealedValueRevealsItAndTypingKeepsTheCursor() {
        secret = SECRET
        hidden = UIHiddenState.Concealed("")
        show()

        field().performClick()
        composeTestRule.waitForIdle()

        assertEquals(SECRET, fieldText())
        assertEquals(TextRange(SECRET.length), fieldSelection())
        assertTrue(changes.isEmpty())

        field().performTextInputSelection(TextRange(2))
        composeTestRule.waitForIdle()
        field().performTextInput("X")
        composeTestRule.waitForIdle()

        assertEquals("12X3456789", fieldText())
        assertEquals(TextRange(3), fieldSelection())
    }

    private fun show() {
        composeTestRule.setContent {
            PassTheme {
                SocialSecurityNumberInput(
                    value = hidden,
                    enabled = true,
                    onChange = {
                        changes.add(it)
                        secret = it
                        hidden = project()
                    },
                    onFocusChange = {
                        focused = it
                        hidden = project()
                    }
                )
            }
        }
    }

    private fun project(): UIHiddenState = when {
        secret.isBlank() -> UIHiddenState.Empty("")
        focused -> UIHiddenState.Revealed("", secret)
        else -> UIHiddenState.Concealed("")
    }

    private fun typeAbcdAndPlaceCursorAfterB() {
        field().performTextInput("abcd")
        composeTestRule.waitForIdle()
        field().performTextInputSelection(TextRange(2))
        composeTestRule.waitForIdle()
    }

    private fun field(): SemanticsNodeInteraction = composeTestRule.onAllNodes(hasSetTextAction())[0]

    private fun fieldNode(): SemanticsNode = field().fetchSemanticsNode()

    private fun fieldText(): String = fieldNode()
        .config
        .getOrNull(SemanticsProperties.EditableText)
        ?.text
        .orEmpty()

    private fun renderedText(): String? {
        val layouts = mutableListOf<TextLayoutResult>()
        fieldNode().config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
        return layouts.firstOrNull()?.layoutInput?.text?.text
    }

    private fun fieldIsPassword(): Boolean = SemanticsProperties.Password in fieldNode().config

    private fun fieldSelection(): TextRange? = fieldNode()
        .config
        .getOrNull(SemanticsProperties.TextSelectionRange)

    private companion object {
        const val SECRET = "123456789"
        const val MASK = '•'
        const val SETTLE_WAIT_MILLIS = 1300L
    }
}
