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

package proton.android.pass.features.auth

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
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextLayoutResult
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import proton.android.pass.common.api.None
import proton.android.pass.commonui.api.PassTheme
import proton.android.pass.test.HiltComponentActivity

@HiltAndroidTest
class AuthScreenMasterPasswordFormTest {

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule<HiltComponentActivity>()

    private var state by mutableStateOf(AuthStateContent.default(address = None))
    private val events = mutableListOf<AuthUiEvent>()
    private var submitted = 0

    @Test
    fun aHiddenPasswordIsRenderedAsBulletsAndFlaggedAsAPassword() {
        state = state.copy(password = PASSWORD, isPasswordVisible = false)
        show()

        assertEquals(MASK.toString().repeat(PASSWORD.length), renderedText())
        assertTrue(SemanticsProperties.Password in fieldNode().config)
        assertTrue(PASSWORD !in renderedText().orEmpty())
    }

    @Test
    fun aVisiblePasswordShowsItsText() {
        state = state.copy(password = PASSWORD, isPasswordVisible = true)
        show()

        assertEquals(PASSWORD, fieldText())
        assertEquals(PASSWORD, renderedText())
    }

    @Test
    fun typingForwardsThePasswordUpdate() {
        show()

        field().performTextInput("abc")
        composeTestRule.waitForIdle()

        assertEquals(AuthUiEvent.OnPasswordUpdate("abc"), events.last())
    }

    @Test
    fun theEyeButtonRequestsTheOppositeVisibility() {
        state = state.copy(isPasswordVisible = false)
        show()

        composeTestRule
            .onNodeWithContentDescription(
                composeTestRule.activity.getString(R.string.auth_action_reveal_password)
            )
            .performClick()
        composeTestRule.waitForIdle()

        assertEquals(AuthUiEvent.OnTogglePasswordVisibility(true), events.last())
    }

    @Test
    fun theImeDoneActionSubmits() {
        state = state.copy(password = PASSWORD)
        show()

        field().performImeAction()
        composeTestRule.waitForIdle()

        assertEquals(1, submitted)
    }

    private fun show() {
        composeTestRule.setContent {
            PassTheme {
                AuthScreenMasterPasswordForm(
                    state = state,
                    onEvent = { events.add(it) },
                    onSubmit = { submitted++ }
                )
            }
        }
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

    private companion object {
        const val PASSWORD = "hunter2-pass"
        const val MASK = '•'
    }
}
