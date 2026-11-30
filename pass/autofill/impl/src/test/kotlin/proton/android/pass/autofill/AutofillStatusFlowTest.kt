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
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.test.runTest
import org.junit.Test
import proton.android.pass.autofill.api.AutofillStatus
import proton.android.pass.autofill.api.AutofillSupportedStatus
import proton.android.pass.autofill.api.AutofillSupportedStatus.Supported
import proton.android.pass.autofill.api.AutofillSupportedStatus.Unsupported
import kotlin.time.Duration.Companion.seconds

class AutofillStatusFlowTest {

    private val updateTime = 2.seconds

    @Test
    fun `emits unsupported when there is no platform`() = runTest {
        val status = autofillStatusFlow(null, updateTime).first()

        assertThat(status).isEqualTo(Unsupported)
    }

    @Test
    fun `emits unsupported when autofill is not supported`() = runTest {
        val platform = FakeAutofillPlatform(isAutofillSupported = false)

        val status = autofillStatusFlow(platform, updateTime).first()

        assertThat(status).isEqualTo(Unsupported)
    }

    @Test
    fun `emits enabled by our service`() = runTest {
        val platform = FakeAutofillPlatform(hasEnabledAutofillServicesBlock = { true })

        val status = autofillStatusFlow(platform, updateTime).first()

        assertThat(status).isEqualTo(Supported(AutofillStatus.EnabledByOurService))
    }

    @Test
    fun `emits enabled by other service`() = runTest {
        val platform = FakeAutofillPlatform(isEnabled = true)

        val status = autofillStatusFlow(platform, updateTime).first()

        assertThat(status).isEqualTo(Supported(AutofillStatus.EnabledByOtherService))
    }

    @Test
    fun `emits disabled`() = runTest {
        val platform = FakeAutofillPlatform()

        val status = autofillStatusFlow(platform, updateTime).first()

        assertThat(status).isEqualTo(Supported(AutofillStatus.Disabled))
    }

    @Test
    fun `emits unsupported when the platform call times out`() = runTest {
        val platform = FakeAutofillPlatform(hasEnabledAutofillServicesBlock = { awaitCancellation() })

        val status = autofillStatusFlow(platform, updateTime).first()

        assertThat(status).isEqualTo(Unsupported)
    }

    @Test
    fun `recovers on the next poll after the platform call times out`() = runTest {
        var calls = 0
        val platform = FakeAutofillPlatform(
            hasEnabledAutofillServicesBlock = {
                if (calls++ == 0) awaitCancellation() else true
            }
        )
        val statuses = mutableListOf<AutofillSupportedStatus>()

        autofillStatusFlow(platform, updateTime).take(2).collect { statuses.add(it) }

        assertThat(statuses).containsExactly(
            Unsupported,
            Supported(AutofillStatus.EnabledByOurService)
        ).inOrder()
    }

    @Test
    fun `slow collector longer than the timeout does not violate exception transparency`() = runTest {
        val platform = FakeAutofillPlatform(hasEnabledAutofillServicesBlock = { true })
        val statuses = mutableListOf<AutofillSupportedStatus>()

        autofillStatusFlow(platform, updateTime).take(2).collect {
            delay(updateTime * 2)
            statuses.add(it)
        }

        assertThat(statuses).containsExactly(
            Supported(AutofillStatus.EnabledByOurService),
            Supported(AutofillStatus.EnabledByOurService)
        )
    }
}
