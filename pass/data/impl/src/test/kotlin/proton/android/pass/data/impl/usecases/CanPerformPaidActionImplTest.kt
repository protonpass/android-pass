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

package proton.android.pass.data.impl.usecases

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import proton.android.pass.data.fakes.usecases.FakeObserveUserAccessData
import proton.android.pass.domain.UserAccessData
import proton.android.pass.test.domain.UserAccessDataTestFactory

internal class CanPerformPaidActionImplTest {

    private lateinit var observeUserAccessData: FakeObserveUserAccessData
    private lateinit var instance: CanPerformPaidActionImpl

    @Before
    fun setup() {
        observeUserAccessData = FakeObserveUserAccessData()
        instance = CanPerformPaidActionImpl(observeUserAccessData)
    }

    @Test
    fun `GIVEN custom fields enabled WHEN invoked THEN action is allowed`() = runTest {
        assertThat(resultFor(UserAccessDataTestFactory.create(customFields = true))).isTrue()
    }

    @Test
    fun `GIVEN custom fields disabled WHEN invoked THEN action is not allowed`() = runTest {
        assertThat(resultFor(UserAccessDataTestFactory.create(customFields = false))).isFalse()
    }

    @Test
    fun `GIVEN no access data WHEN invoked THEN action is not allowed`() = runTest {
        assertThat(resultFor(null)).isFalse()
    }

    private suspend fun resultFor(accessData: UserAccessData?): Boolean {
        observeUserAccessData.sendValue(accessData)
        return instance().first()
    }
}
