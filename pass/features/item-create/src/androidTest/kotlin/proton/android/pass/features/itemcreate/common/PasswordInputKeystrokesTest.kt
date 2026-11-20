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
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.text.TextRange
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import proton.android.pass.common.api.PasswordStrength
import proton.android.pass.commonui.api.PassTheme
import proton.android.pass.commonuimodels.api.passwords.PasswordChecksUiState
import proton.android.pass.features.itemcreate.login.PASSWORD_CONCEALED_LENGTH
import proton.android.pass.test.HiltComponentActivity
import kotlin.test.assertEquals

@HiltAndroidTest
class PasswordInputKeystrokesTest {

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule<HiltComponentActivity>()

    @Before
    fun setup() {
        hiltRule.inject()
    }

    @Test
    fun typingKeepsEveryKeystrokeWhenStateEchoesImmediately() {
        val model = FakePasswordModel(echoImmediately = true)
        setPasswordInput(model)

        typeCharacters(KEYSTROKES)

        assertEquals(KEYSTROKES, fieldText())
        assertEquals(KEYSTROKES, model.lastChange())
    }

    @Test
    fun typingKeepsEveryKeystrokeWhenAllEchoesArriveAfterTyping() {
        val model = FakePasswordModel(echoImmediately = false)
        setPasswordInput(model)

        typeCharacters(KEYSTROKES)
        deliverAllEchoes(model)

        assertEquals(KEYSTROKES, fieldText())
        assertEquals(KEYSTROKES, model.lastChange())
    }

    @Test
    fun typingKeepsEveryKeystrokeWhenStaleEchoArrivesBetweenKeystrokes() {
        val model = FakePasswordModel(echoImmediately = false)
        setPasswordInput(model)

        typeCharacters(KEYSTROKES_BEFORE_STALE_ECHO)
        deliverNextEcho(model)
        typeCharacters(KEYSTROKES_AFTER_STALE_ECHO)
        deliverAllEchoes(model)

        val expected = KEYSTROKES_BEFORE_STALE_ECHO + KEYSTROKES_AFTER_STALE_ECHO
        assertEquals(expected, fieldText())
        assertEquals(expected, model.lastChange())
    }

    @Test
    fun insertingMidTextKeepsTheCursorAfterTheInsertedCharacterWhenStateEchoesImmediately() {
        val model = FakePasswordModel(echoImmediately = true)
        setPasswordInput(model)
        typeCharacters(KEYSTROKES)
        placeCursor(MID_TEXT_CURSOR)

        insertText(INSERTED)

        assertEquals("abXcdef", fieldText())
        assertEquals(TextRange(MID_TEXT_CURSOR + 1), fieldSelection())
        assertEquals("abXcdef", model.lastChange())
    }

    @Test
    fun insertingMidTextKeepsTheCursorWhenEchoesArriveAfterTheInsert() {
        val model = FakePasswordModel(echoImmediately = false)
        setPasswordInput(model)
        typeCharacters(KEYSTROKES)
        deliverAllEchoes(model)
        placeCursor(MID_TEXT_CURSOR)

        insertText(INSERTED)
        deliverAllEchoes(model)

        assertEquals("abXcdef", fieldText())
        assertEquals(TextRange(MID_TEXT_CURSOR + 1), fieldSelection())
    }

    @Test
    fun generatedPasswordMovesTheCursorToTheEnd() {
        val model = FakePasswordModel(echoImmediately = true)
        setPasswordInput(model)
        typeCharacters(KEYSTROKES)
        placeCursor(MID_TEXT_CURSOR)

        composeTestRule.runOnIdle { model.generate(GENERATED) }
        composeTestRule.waitForIdle()

        assertEquals(GENERATED, fieldText())
        assertEquals(TextRange(GENERATED.length), fieldSelection())
    }

    @Test
    fun concealingKeepsPlaceholderOutOfTheModel() {
        val model = FakePasswordModel(echoImmediately = true)
        setPasswordInput(model)
        typeCharacters(KEYSTROKES)

        composeTestRule.runOnIdle { model.conceal() }
        composeTestRule.waitForIdle()

        assertEquals("\u2022".repeat(PASSWORD_CONCEALED_LENGTH), fieldText())
        assertEquals(KEYSTROKES, model.lastChange())
        assertEquals(KEYSTROKES_LENGTH, model.receivedChangesCount())
    }

    @Test
    fun revealingAfterConcealShowsRealPasswordWithoutEmitting() {
        val model = FakePasswordModel(echoImmediately = true)
        setPasswordInput(model)
        composeTestRule.runOnIdle { model.conceal() }
        composeTestRule.waitForIdle()

        composeTestRule.runOnIdle { model.reveal(SECRET) }
        composeTestRule.waitForIdle()

        assertEquals(SECRET, fieldText())
        assertEquals(0, model.receivedChangesCount())
    }

    @Test
    fun generatedPasswordWhileRevealedReplacesTextWithoutEmitting() {
        val model = FakePasswordModel(echoImmediately = true)
        setPasswordInput(model)
        typeCharacters(KEYSTROKES)
        val changesBefore = model.receivedChangesCount()

        composeTestRule.runOnIdle { model.generate(GENERATED) }
        composeTestRule.waitForIdle()

        assertEquals(GENERATED, fieldText())
        assertEquals(changesBefore, model.receivedChangesCount())
    }

    @Test
    fun clearButtonEmptiesFieldAndNotifiesModel() {
        val model = FakePasswordModel(echoImmediately = true)
        setPasswordInput(model)
        typeCharacters(KEYSTROKES)

        composeTestRule.onNode(hasClickAction().and(hasSetTextAction().not())).performClick()
        composeTestRule.waitForIdle()

        assertEquals("", fieldText())
        assertEquals("", model.lastChange())
    }

    private fun setPasswordInput(model: FakePasswordModel) {
        composeTestRule.setContent {
            PassTheme {
                PasswordInput(
                    value = model.hiddenState,
                    revision = model.revision,
                    passwordStrength = PasswordStrength.None,
                    passwordChecks = ALL_CHECKS_PASSED,
                    isPasswordChecksEnabled = false,
                    isEditAllowed = true,
                    onChange = model::onChange,
                    onFocus = {}
                )
            }
        }
    }

    private fun typeCharacters(text: String) {
        text.forEach { character ->
            composeTestRule.onNodeWithTag(PASSWORD_INPUT_TAG).performTextInput(character.toString())
        }
        composeTestRule.waitForIdle()
    }

    private fun deliverNextEcho(model: FakePasswordModel): Boolean {
        val delivered = composeTestRule.runOnIdle { model.deliverNextEcho() }
        composeTestRule.waitForIdle()
        return delivered
    }

    private fun deliverAllEchoes(model: FakePasswordModel) {
        while (deliverNextEcho(model)) {
            continue
        }
    }

    private fun placeCursor(position: Int) {
        composeTestRule.onNodeWithTag(PASSWORD_INPUT_TAG).performTextInputSelection(TextRange(position))
        composeTestRule.waitForIdle()
    }

    private fun insertText(text: String) {
        composeTestRule.onNodeWithTag(PASSWORD_INPUT_TAG).performTextInput(text)
        composeTestRule.waitForIdle()
    }

    private fun fieldSelection(): TextRange? = composeTestRule
        .onNodeWithTag(PASSWORD_INPUT_TAG)
        .fetchSemanticsNode()
        .config
        .getOrNull(SemanticsProperties.TextSelectionRange)

    private fun fieldText(): String = composeTestRule
        .onNodeWithTag(PASSWORD_INPUT_TAG)
        .fetchSemanticsNode()
        .config
        .getOrNull(SemanticsProperties.EditableText)
        ?.text
        .orEmpty()

    private class FakePasswordModel(private val echoImmediately: Boolean) {

        var hiddenState: UIHiddenState by mutableStateOf(revealed(EMPTY_TEXT))
            private set

        var revision: Int by mutableStateOf(0)
            private set

        private val pendingEchoes = ArrayDeque<String>()
        private val receivedChanges = mutableListOf<String>()

        fun onChange(text: String) {
            receivedChanges += text
            if (echoImmediately) {
                hiddenState = revealed(text)
            } else {
                pendingEchoes.addLast(text)
            }
        }

        fun deliverNextEcho(): Boolean {
            val next = pendingEchoes.removeFirstOrNull() ?: return false
            hiddenState = revealed(next)
            return true
        }

        fun receivedChangesCount(): Int = receivedChanges.size

        fun conceal() {
            hiddenState = UIHiddenState.Concealed(encrypted = EMPTY_TEXT)
        }

        fun reveal(text: String) {
            hiddenState = revealed(text)
        }

        fun generate(text: String) {
            hiddenState = revealed(text)
            revision += 1
        }

        fun lastChange(): String = receivedChanges.lastOrNull().orEmpty()

        private fun revealed(text: String) = UIHiddenState.Revealed(encrypted = text, clearText = text)
    }

    private companion object {
        const val EMPTY_TEXT = ""
        const val KEYSTROKES = "abcdef"
        const val SECRET = "secret"
        const val GENERATED = "generated"
        const val KEYSTROKES_LENGTH = 6
        const val INSERTED = "X"
        const val MID_TEXT_CURSOR = 2
        const val KEYSTROKES_BEFORE_STALE_ECHO = "abc"
        const val KEYSTROKES_AFTER_STALE_ECHO = "d"

        val ALL_CHECKS_PASSED = PasswordChecksUiState(
            hasMinLength = true,
            hasLowercase = true,
            hasUppercase = true,
            hasNoRepeatedCharacters = true,
            hasNoCommonPassword = true
        )
    }
}
