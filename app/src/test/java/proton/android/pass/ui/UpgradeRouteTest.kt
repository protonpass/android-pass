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

package proton.android.pass.ui

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Test
import proton.android.pass.data.api.usecases.UpgradeAction

class UpgradeRouteTest {

    @Test
    fun `admin goes to the web upgrade page regardless of payment support`() {
        assertThat(resolveUpgradeRoute(UpgradeAction.AdminWeb, supportPayment = true))
            .isEqualTo(UpgradeRoute.AdminWeb)
        assertThat(resolveUpgradeRoute(UpgradeAction.AdminWeb, supportPayment = false))
            .isEqualTo(UpgradeRoute.AdminWeb)
    }

    @Test
    fun `member is told to contact the admin regardless of payment support`() {
        assertThat(resolveUpgradeRoute(UpgradeAction.ContactAdmin, supportPayment = true))
            .isEqualTo(UpgradeRoute.ContactAdmin)
        assertThat(resolveUpgradeRoute(UpgradeAction.ContactAdmin, supportPayment = false))
            .isEqualTo(UpgradeRoute.ContactAdmin)
    }

    @Test
    fun `in-app upgrade opens the in-app upsell when payments are supported`() {
        assertThat(resolveUpgradeRoute(UpgradeAction.InApp, supportPayment = true))
            .isEqualTo(UpgradeRoute.InAppUpsell)
    }

    @Test
    fun `in-app and none fall back when payments are not supported`() {
        assertThat(resolveUpgradeRoute(UpgradeAction.InApp, supportPayment = false))
            .isEqualTo(UpgradeRoute.Fallback)
        assertThat(resolveUpgradeRoute(UpgradeAction.None, supportPayment = false))
            .isEqualTo(UpgradeRoute.Fallback)
    }

    @Test
    fun `second tap while the route is resolving is ignored`() = runTest {
        val launcher = UpgradeRouteLauncher()
        val gate = CompletableDeferred<Unit>()
        var routed = 0

        launcher.launch(this) {
            gate.await()
            routed++
        }
        launcher.launch(this) { routed++ }
        gate.complete(Unit)
        advanceUntilIdle()

        assertThat(routed).isEqualTo(1)
    }

    @Test
    fun `tap after the previous route finished is handled`() = runTest {
        val launcher = UpgradeRouteLauncher()
        var routed = 0

        launcher.launch(this) { routed++ }
        advanceUntilIdle()
        launcher.launch(this) { routed++ }
        advanceUntilIdle()

        assertThat(routed).isEqualTo(2)
    }
}
