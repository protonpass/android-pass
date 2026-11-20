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

package proton.android.pass.features.itemcreate.common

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
import proton.android.pass.composecomponents.impl.utils.passItemColors
import proton.android.pass.domain.items.ItemCategory
import proton.android.pass.features.itemcreate.common.customfields.HiddenCustomFieldEntry
import proton.android.pass.features.itemcreate.custom.createupdate.ui.PrivateKeyInput
import proton.android.pass.features.itemcreate.login.PASSWORD_CONCEALED_LENGTH
import proton.android.pass.test.HiltComponentActivity
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@HiltAndroidTest
class HiddenInputsTest {

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule<HiltComponentActivity>()

    private var hidden: UIHiddenState by mutableStateOf(UIHiddenState.Empty(""))
    private val changes = mutableListOf<String>()

    @Test
    fun aConcealedPrivateKeyIsRenderedAsBulletsAndFlaggedAsAPassword() {
        hidden = UIHiddenState.Concealed("")
        show()

        assertEquals(MASK.toString().repeat(PASSWORD_CONCEALED_LENGTH), renderedText())
        assertTrue(SemanticsProperties.Password in fieldNode().config)
    }

    @Test
    fun aRevealedPrivateKeyKeepsItsLineBreaksAndIsNotFlaggedAsAPassword() {
        hidden = UIHiddenState.Revealed("", KEY)
        show()

        assertEquals(KEY, fieldText())
        assertEquals(KEY, renderedText())
        assertFalse(SemanticsProperties.Password in fieldNode().config)
    }

    @Test
    fun typingLineBreaksIntoThePrivateKeyIsKept() {
        show { hidden = UIHiddenState.Revealed("", it) }

        field().performTextInput("line1\nline2")
        composeTestRule.waitForIdle()

        assertEquals("line1\nline2", changes.last())
    }

    @Test
    fun aConcealedCustomFieldIsRenderedAsBulletsAndFlaggedAsAPassword() {
        hidden = UIHiddenState.Concealed("")
        showCustomField()

        assertEquals(MASK.toString().repeat(PASSWORD_CONCEALED_LENGTH), renderedText())
        assertTrue(SemanticsProperties.Password in fieldNode().config)
    }

    @Test
    fun aRevealedCustomFieldShowsItsTextAndIsNotFlaggedAsAPassword() {
        hidden = UIHiddenState.Revealed("", "secret")
        showCustomField()

        assertEquals("secret", fieldText())
        assertEquals("secret", renderedText())
        assertFalse(SemanticsProperties.Password in fieldNode().config)
    }

    private fun showCustomField() {
        composeTestRule.setContent {
            PassTheme {
                HiddenCustomFieldEntry(
                    content = UICustomFieldContent.Hidden(label = "label", value = hidden),
                    canEdit = true,
                    onChange = { changes.add(it) },
                    onFocusChange = { _, _ -> },
                    onOptionsClick = {},
                    index = 0,
                    showLeadingIcon = true,
                    passItemColors = passItemColors(ItemCategory.Login)
                )
            }
        }
    }

    private fun show(onChange: (String) -> Unit = {}) {
        composeTestRule.setContent {
            PassTheme {
                PrivateKeyInput(
                    content = hidden,
                    isEditAllowed = true,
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
        const val KEY = "-----BEGIN-----\nabc\n-----END-----"
        const val MASK = '•'
    }
}
