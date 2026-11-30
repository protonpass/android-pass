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

package proton.android.pass.features.itemcreate.common.customfields

import androidx.compose.material3.Surface
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.test.platform.app.InstrumentationRegistry
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import proton.android.pass.commonui.api.PassTheme
import proton.android.pass.composecomponents.impl.utils.passItemColors
import proton.android.pass.domain.items.ItemCategory
import proton.android.pass.features.itemcreate.R
import proton.android.pass.features.itemcreate.common.UICustomFieldContent
import proton.android.pass.test.HiltComponentActivity
import kotlin.test.assertEquals
import proton.android.pass.composecomponents.impl.R as ComposeComponentsR

@HiltAndroidTest
class DateCustomFieldEntryTest {

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val rule = createAndroidComposeRule<HiltComponentActivity>()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private var clicks = 0
    private var optionsClicks = 0
    private var changes = mutableListOf<String>()

    @Before
    fun setup() {
        hiltRule.inject()
    }

    private fun setContent(value: Long?) {
        rule.setContent {
            PassTheme {
                Surface {
                    DateCustomFieldEntry(
                        content = UICustomFieldContent.Date(label = LABEL, value = value),
                        index = 0,
                        isLoading = false,
                        onClick = { clicks++ },
                        onChange = { changes.add(it) },
                        onFocusChange = { _, _ -> },
                        onOptionsClick = { optionsClicks++ },
                        showLeadingIcon = true,
                        passItemColors = passItemColors(ItemCategory.Unknown)
                    )
                }
            }
        }
    }

    @Test
    fun clickingTheLabelTriggersOnClick() {
        setContent(value = null)

        rule.onNodeWithText(LABEL, useUnmergedTree = true).performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun touchingTheCenterTriggersOnClick() {
        setContent(value = null)

        rule.onNodeWithText(LABEL, useUnmergedTree = true).performTouchInput { click(center) }

        assertEquals(1, clicks)
    }

    @Test
    fun clickingTheOptionsButtonDoesNotTriggerOnClick() {
        setContent(value = null)

        rule.onNode(hasContentDescription(context.getString(R.string.custom_field_options_content_description)))
            .performClick()

        assertEquals(1, optionsClicks)
        assertEquals(0, clicks)
    }

    @Test
    fun clickingTheClearButtonClearsWithoutTriggeringOnClick() {
        setContent(value = DATE_MILLIS)

        rule.onNode(
            hasContentDescription(context.getString(ComposeComponentsR.string.small_cross_icon_content_description))
        ).performClick()

        assertEquals(listOf(""), changes)
        assertEquals(0, clicks)
    }

    @Test
    fun theFieldIsStillFoundByLabelText() {
        setContent(value = null)

        rule.onNode(hasText(LABEL), useUnmergedTree = true).assertExists()
    }

    private companion object {
        const val LABEL = "Custom label"
        const val DATE_MILLIS = 1_710_150_000_000L
    }
}
