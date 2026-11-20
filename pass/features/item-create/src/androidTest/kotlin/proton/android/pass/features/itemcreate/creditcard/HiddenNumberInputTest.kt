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

package proton.android.pass.features.itemcreate.creditcard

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
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextLayoutResult
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Rule
import org.junit.Test
import proton.android.pass.commonui.api.PassTheme
import proton.android.pass.features.itemcreate.common.UIHiddenState
import proton.android.pass.features.itemcreate.login.PASSWORD_CONCEALED_LENGTH
import proton.android.pass.test.HiltComponentActivity
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import me.proton.core.presentation.R as CoreR

@HiltAndroidTest
class HiddenNumberInputTest {

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule<HiltComponentActivity>()

    private var hidden: UIHiddenState by mutableStateOf(UIHiddenState.Empty(""))
    private val changes = mutableListOf<String>()

    @Test
    fun aConcealedValueIsRenderedAsBulletsAndFlaggedAsAPassword() {
        hidden = UIHiddenState.Concealed("")
        show()

        assertEquals(MASK.toString().repeat(PASSWORD_CONCEALED_LENGTH), renderedText())
        assertTrue(SemanticsProperties.Password in fieldNode().config)
        assertTrue(changes.isEmpty())
    }

    @Test
    fun aConcealedValueDoesNotExposeTheNumber() {
        hidden = UIHiddenState.Concealed("")
        show()

        assertTrue(NUMBER !in renderedText().orEmpty())
        assertTrue(NUMBER !in fieldText())
    }

    @Test
    fun aRevealedValueShowsItsDigitsAndStaysFlaggedAsAPassword() {
        hidden = UIHiddenState.Revealed("", NUMBER)
        show()

        assertEquals(NUMBER, fieldText())
        assertEquals(NUMBER, renderedText())
        assertTrue(SemanticsProperties.Password in fieldNode().config)
    }

    @Test
    fun anEmptyValueIsFlaggedAsAPasswordAndShowsNoText() {
        show()

        assertEquals("", fieldText())
        assertTrue(SemanticsProperties.Password in fieldNode().config)
    }

    @Test
    fun typingDigitsIsForwardedToTheCaller() {
        show { hidden = UIHiddenState.Revealed("", it) }

        field().performTextInput("1234")
        composeTestRule.waitForIdle()

        assertEquals("1234", changes.last())
        assertEquals("1234", fieldText())
    }

    private fun show(onChange: (String) -> Unit = {}) {
        composeTestRule.setContent {
            PassTheme {
                HiddenNumberInput(
                    value = hidden,
                    enabled = true,
                    label = "label",
                    placeholder = "placeholder",
                    icon = CoreR.drawable.ic_proton_grid_3,
                    onChange = {
                        changes.add(it)
                        onChange(it)
                    },
                    onFocusChange = {}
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
        const val NUMBER = "4111111111111111"
        const val MASK = '•'
    }
}
