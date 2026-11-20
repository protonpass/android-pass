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

package proton.android.pass.features.itemcreate.dialogs.customfield

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import proton.android.pass.commonui.fakes.FakeSavedStateHandleProvider
import proton.android.pass.domain.CustomFieldType
import proton.android.pass.features.itemcreate.common.CustomFieldDraftRepositoryImpl
import proton.android.pass.features.itemcreate.common.customsection.CustomSectionIndexNavArgId
import proton.android.pass.test.MainDispatcherRule

internal class CustomFieldNameViewModelTest {

    @get:Rule
    val dispatcherRule = MainDispatcherRule()

    private val viewModel = CustomFieldNameViewModel(
        customFieldDraftRepository = CustomFieldDraftRepositoryImpl(),
        savedStateHandleProvider = FakeSavedStateHandleProvider().apply {
            get()[CustomFieldTypeNavArgId.key] = CustomFieldType.Text.name
            get()[CustomSectionIndexNavArgId.key] = -1
        }
    )

    @Test
    fun `onNameChanged strips line breaks instead of rejecting the input`() = runTest {
        viewModel.state.test {
            viewModel.onNameChanged("ab\ncd")

            var item = awaitItem()
            while (item.value.isEmpty()) item = awaitItem()

            assertThat(item.value).isEqualTo("abcd")
            cancelAndIgnoreRemainingEvents()
        }
    }
}
