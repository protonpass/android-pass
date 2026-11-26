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

package proton.android.pass.autofill

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import proton.android.pass.autofill.entities.AssistField
import proton.android.pass.autofill.entities.FieldType
import proton.android.pass.autofill.heuristics.NodeCluster

class OfferedItemsCountTest {

    private val loginCluster = NodeCluster.Login.OnlyPassword(
        AssistField(
            id = newAutofillFieldId(),
            type = FieldType.Password,
            detectionType = null,
            value = null,
            text = null,
            isFocused = false,
            nodePath = emptyList(),
            url = null
        )
    )

    @Test
    fun `inline offers no items when only pin and open app fit`() {
        assertThat(AutofillServiceManager.offeredInlineItemsCount(maxSuggestionCount = 0, itemsSize = 5)).isEqualTo(0)
        assertThat(AutofillServiceManager.offeredInlineItemsCount(maxSuggestionCount = 1, itemsSize = 5)).isEqualTo(0)
        assertThat(AutofillServiceManager.offeredInlineItemsCount(maxSuggestionCount = 2, itemsSize = 1)).isEqualTo(0)
    }

    @Test
    fun `inline offers every item when there is room for all of them`() {
        assertThat(AutofillServiceManager.offeredInlineItemsCount(maxSuggestionCount = 6, itemsSize = 3)).isEqualTo(3)
        assertThat(AutofillServiceManager.offeredInlineItemsCount(maxSuggestionCount = 3, itemsSize = 0)).isEqualTo(0)
    }

    @Test
    fun `inline reserves two spots for pin and open app when items exceed the limit`() {
        assertThat(AutofillServiceManager.offeredInlineItemsCount(maxSuggestionCount = 3, itemsSize = 5)).isEqualTo(1)
        assertThat(AutofillServiceManager.offeredInlineItemsCount(maxSuggestionCount = 5, itemsSize = 5)).isEqualTo(3)
        assertThat(AutofillServiceManager.offeredInlineItemsCount(maxSuggestionCount = 5, itemsSize = 9)).isEqualTo(3)
    }

    @Test
    fun `inline early return reports zero when the request allows no suggestions`() {
        assertThat(AutofillServiceManager.inlineEarlyReturnOfferedCount(0, loginCluster)).isEqualTo(0)
        assertThat(AutofillServiceManager.inlineEarlyReturnOfferedCount(0, NodeCluster.Empty)).isEqualTo(0)
    }

    @Test
    fun `inline early return reports zero for an empty cluster`() {
        assertThat(AutofillServiceManager.inlineEarlyReturnOfferedCount(5, NodeCluster.Empty)).isEqualTo(0)
    }

    @Test
    fun `inline does not return early when suggestions are allowed and the cluster has fields`() {
        assertThat(AutofillServiceManager.inlineEarlyReturnOfferedCount(1, loginCluster)).isNull()
        assertThat(AutofillServiceManager.inlineEarlyReturnOfferedCount(5, loginCluster)).isNull()
    }

    @Test
    fun `menu offers at most two items`() {
        assertThat(AutofillServiceManager.offeredMenuItemsCount(0)).isEqualTo(0)
        assertThat(AutofillServiceManager.offeredMenuItemsCount(1)).isEqualTo(1)
        assertThat(AutofillServiceManager.offeredMenuItemsCount(7)).isEqualTo(2)
    }
}
