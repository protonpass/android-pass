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

package proton.android.pass.autofill.heuristics

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import proton.android.pass.autofill.BaseAutofillTest
import proton.android.pass.autofill.TestAutofillId
import proton.android.pass.autofill.entities.AutofillNode
import proton.android.pass.autofill.entities.InputTypeValue
import proton.android.pass.common.api.None
import proton.android.pass.common.api.Option
import proton.android.pass.common.api.toOption

class NodeExtractorOriginTest : BaseAutofillTest() {

    @Test
    fun `does not backfill the url of a field without domain in a browser`() {
        val fields = NodeExtractor().extract(pageWithAttackerFieldWithoutDomain(), FIREFOX).fields

        val attacker = fields.first { it.id == TestAutofillId(ATTACKER_PASSWORD) }
        assertThat(attacker.url).isNull()
        assertThat(attacker.origin).isNull()

        val victimFields = fields.filter { it.id != TestAutofillId(ATTACKER_PASSWORD) }
        assertThat(victimFields.map { it.url }.toSet()).containsExactly(VICTIM)
    }

    @Test
    fun `focused field without domain in a browser does not get the victim url`() {
        val fields = NodeExtractor().extract(pageWithAttackerFieldWithoutDomain(focused = true), FIREFOX).fields

        val focusedCluster = NodeClusterer.cluster(fields).focused()

        assertThat(focusedCluster.fields().map { it.id })
            .containsExactly(TestAutofillId(ATTACKER_PASSWORD))
        assertThat(focusedCluster.url()).isNull()
    }

    @Test
    fun `still backfills the url in a browser when no field has an origin`() {
        val page = node(
            id = ROOT,
            children = listOf(
                node(id = URL_SIBLING, url = VICTIM.toOption()),
                node(id = ATTACKER_FRAME, children = listOf(input(ATTACKER_PASSWORD, "password")))
            )
        )

        val fields = NodeExtractor().extract(page, FIREFOX).fields

        assertThat(fields.map { it.origin }.toSet()).containsExactly(null)
        assertThat(fields.map { it.url }.toSet()).containsExactly(VICTIM)
    }

    @Test
    fun `records the origin before the detected url backfill`() {
        val fields = NodeExtractor().extract(pageWithAttackerFieldWithoutDomain()).fields

        val attacker = fields.first { it.id == TestAutofillId(ATTACKER_PASSWORD) }
        assertThat(attacker.url).isEqualTo(VICTIM)
        assertThat(attacker.origin).isNull()

        val victimFields = fields.filter { it.id != TestAutofillId(ATTACKER_PASSWORD) }
        assertThat(victimFields).hasSize(2)
        assertThat(victimFields.map { it.origin }.toSet()).containsExactly(VICTIM)
    }

    @Test
    fun `does not cluster a field without domain with the victim login`() {
        val fields = NodeExtractor().extract(pageWithAttackerFieldWithoutDomain()).fields

        val clusters = NodeClusterer.cluster(fields)

        val victimCluster = clusters.single { cluster ->
            cluster.fields().any { it.id == TestAutofillId(VICTIM_USERNAME) }
        }
        assertThat(victimCluster).isInstanceOf(NodeCluster.Login.UsernameAndPassword::class.java)
        assertThat(victimCluster.fields().map { it.id }).containsExactly(
            TestAutofillId(VICTIM_USERNAME),
            TestAutofillId(VICTIM_PASSWORD)
        )
        assertThat(clusters.flatMap { it.fields() }.map { it.id })
            .contains(TestAutofillId(ATTACKER_PASSWORD))
    }

    private fun pageWithAttackerFieldWithoutDomain(focused: Boolean = false): AutofillNode = node(
        id = ROOT,
        children = listOf(
            node(
                id = VICTIM_FRAME,
                url = VICTIM.toOption(),
                children = listOf(
                    input(VICTIM_USERNAME, "username"),
                    input(VICTIM_PASSWORD, "password")
                )
            ),
            node(
                id = ATTACKER_FRAME,
                children = listOf(input(ATTACKER_PASSWORD, "password", focused))
            )
        )
    )

    private fun input(
        id: Int,
        hint: String,
        focused: Boolean = false
    ) = node(
        id = id,
        className = "android.widget.EditText",
        important = true,
        focused = focused,
        hints = listOf(hint)
    )

    private fun node(
        id: Int,
        className: String = "android.view.View",
        important: Boolean = false,
        focused: Boolean = false,
        hints: List<String> = emptyList(),
        url: Option<String> = None,
        children: List<AutofillNode> = emptyList()
    ) = AutofillNode(
        id = TestAutofillId(id),
        className = className,
        isImportantForAutofill = important,
        text = null,
        isFocused = focused,
        autofillValue = null,
        inputType = InputTypeValue(0),
        autofillHints = hints,
        htmlAttributes = emptyList(),
        children = children,
        url = url,
        hintKeywordList = emptyList()
    )

    private companion object {
        const val VICTIM = "https://victim.test"
        const val FIREFOX = "org.mozilla.firefox"
        const val ROOT = 1
        const val URL_SIBLING = 2
        const val VICTIM_FRAME = 10
        const val VICTIM_USERNAME = 11
        const val VICTIM_PASSWORD = 12
        const val ATTACKER_FRAME = 20
        const val ATTACKER_PASSWORD = 21
    }
}
