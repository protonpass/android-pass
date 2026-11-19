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

package proton.android.pass.features.security.center.home.presentation

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import proton.android.pass.common.api.LoadingResult
import proton.android.pass.domain.PlanType
import proton.android.pass.domain.breach.Breach
import proton.android.pass.test.domain.UserAccessDataTestFactory
import proton.android.pass.test.domain.plans.PlanTestFactory

internal class SecurityCenterHomeStateTest {

    @Test
    fun `basic plan with every monitor flag off gates compromised passwords`() {
        val state = state(planType = basicPlanType())

        assertThat(state.isCompromisedPasswordsPaidFeature).isTrue()
    }

    @Test
    fun `basic plan with every monitor flag off shows the dark web upsell`() {
        val state = state(planType = basicPlanType())

        assertThat(state.darkWebMonitoring)
            .isEqualTo(SecurityCenterHomeDarkWebMonitoring.FreeNoDataBreaches)
    }

    @Test
    fun `paid plan with monitor flags on does not gate compromised passwords or dark web`() {
        val state = state(
            planType = basicPlanType(),
            monitorCompromisedPasswords = true,
            monitorDarkWeb = true
        )

        assertThat(state.isCompromisedPasswordsPaidFeature).isFalse()
        assertThat(state.darkWebMonitoring)
            .isEqualTo(SecurityCenterHomeDarkWebMonitoring.PaidNoDataBreaches)
    }

    @Test
    fun `compromised passwords flag is independent from the dark web flag`() {
        val state = state(
            planType = basicPlanType(),
            monitorCompromisedPasswords = true,
            monitorDarkWeb = false
        )

        assertThat(state.isCompromisedPasswordsPaidFeature).isFalse()
        assertThat(state.darkWebMonitoring)
            .isEqualTo(SecurityCenterHomeDarkWebMonitoring.FreeNoDataBreaches)
    }

    @Test
    fun `free plan stays gated even when monitor flags are on`() {
        val state = state(
            planType = PlanType.Free("free", "Proton Free"),
            monitorCompromisedPasswords = true,
            monitorDarkWeb = true
        )

        assertThat(state.isCompromisedPasswordsPaidFeature).isTrue()
        assertThat(state.darkWebMonitoring)
            .isEqualTo(SecurityCenterHomeDarkWebMonitoring.FreeNoDataBreaches)
    }

    @Test
    fun `basic plan does not gate reused passwords`() {
        val state = state(planType = basicPlanType())

        assertThat(state.isReusedPasswordsPaidFeature).isFalse()
    }

    @Test
    fun `reused passwords flag off gates reused passwords`() {
        val state = state(planType = basicPlanType(), monitorReusedPasswords = false)

        assertThat(state.isReusedPasswordsPaidFeature).isTrue()
    }

    @Test
    fun `free plan does not gate reused passwords while the flag is on`() {
        val state = state(planType = PlanType.Free("free", "Proton Free"))

        assertThat(state.isReusedPasswordsPaidFeature).isFalse()
    }

    @Test
    fun `initial state does not gate reused passwords`() {
        assertThat(SecurityCenterHomeState.Initial.isReusedPasswordsPaidFeature).isFalse()
    }

    @Test
    fun `initial state is gated while plan and access data load`() {
        val state = SecurityCenterHomeState.Initial

        assertThat(state.isCompromisedPasswordsPaidFeature).isTrue()
        assertThat(state.darkWebMonitoring).isEqualTo(SecurityCenterHomeDarkWebMonitoring.FreeLoading)
    }

    @Test
    fun `state exposes the inactive 2fa flag`() {
        val state = state(
            planType = basicPlanType(),
            monitorInactive2FA = true
        )

        assertThat(state.monitorInactive2FA).isTrue()
    }

    @Test
    fun `basic plan with inactive 2fa flag off gates missing 2fa`() {
        val state = state(planType = basicPlanType())

        assertThat(state.isMissing2faPaidFeature).isTrue()
    }

    @Test
    fun `paid plan with inactive 2fa flag on does not gate missing 2fa`() {
        val state = state(planType = basicPlanType(), monitorInactive2FA = true)

        assertThat(state.isMissing2faPaidFeature).isFalse()
    }

    @Test
    fun `free plan never gates missing 2fa whatever the flag`() {
        val planType = PlanType.Free("free", "Proton Free")

        assertThat(state(planType = planType, monitorInactive2FA = false).isMissing2faPaidFeature).isFalse()
        assertThat(state(planType = planType, monitorInactive2FA = true).isMissing2faPaidFeature).isFalse()
    }

    @Test
    fun `initial state does not gate missing 2fa`() {
        assertThat(SecurityCenterHomeState.Initial.isMissing2faPaidFeature).isFalse()
    }

    @Test
    fun `b2b upsell user on a paid plan gets sentinel as a paid feature`() {
        val state = state(planType = basicPlanType(), b2bUpsell = true)

        assertThat(state.isSentinelPaidFeature).isTrue()
    }

    @Test
    fun `b2b upsell user with sentinel already enabled keeps it as a toggle`() {
        val state = state(planType = basicPlanType(), b2bUpsell = true, isSentinelEnabled = true)

        assertThat(state.isSentinelPaidFeature).isFalse()
    }

    @Test
    fun `free plan with sentinel enabled stays a paid feature`() {
        val state = state(
            planType = PlanType.Free("free", "Proton Free"),
            b2bUpsell = true,
            isSentinelEnabled = true
        )

        assertThat(state.isSentinelPaidFeature).isTrue()
    }

    @Test
    fun `paid plan without b2b upsell keeps sentinel unlocked`() {
        val state = state(planType = basicPlanType(), b2bUpsell = false)

        assertThat(state.isSentinelPaidFeature).isFalse()
    }

    @Test
    fun `free plan keeps sentinel as a paid feature whatever the b2b upsell flag`() {
        val planType = PlanType.Free("free", "Proton Free")

        assertThat(state(planType = planType, b2bUpsell = false).isSentinelPaidFeature).isTrue()
        assertThat(state(planType = planType, b2bUpsell = true).isSentinelPaidFeature).isTrue()
    }

    @Test
    fun `initial state has sentinel as a paid feature`() {
        assertThat(SecurityCenterHomeState.Initial.isSentinelPaidFeature).isTrue()
    }

    @Test
    fun `basic plan sentinel upsell skips the sheet`() {
        val state = state(planType = basicPlanType(), b2bUpsell = true)

        assertThat(state.isSentinelUpsellDirect).isTrue()
    }

    @Test
    fun `b2b upsell user sentinel upsell skips the sheet`() {
        val state = state(planType = PlanType.Free("free", "Proton Free"), b2bUpsell = true)

        assertThat(state.isSentinelUpsellDirect).isTrue()
    }

    @Test
    fun `free consumer keeps the sentinel sheet`() {
        val state = state(planType = PlanType.Free("free", "Proton Free"), b2bUpsell = false)

        assertThat(state.isSentinelUpsellDirect).isFalse()
    }

    @Test
    fun `sentinel toggle never skips the sheet`() {
        val state = state(planType = basicPlanType(), b2bUpsell = false)

        assertThat(state.isSentinelUpsellDirect).isFalse()
    }

    private fun basicPlanType(): PlanType = PlanTestFactory.basic().planType

    private fun state(
        planType: PlanType,
        monitorDarkWeb: Boolean = false,
        monitorInactive2FA: Boolean = false,
        monitorCompromisedPasswords: Boolean = false,
        monitorReusedPasswords: Boolean = true,
        b2bUpsell: Boolean = false,
        isSentinelEnabled: Boolean = false
    ) = SecurityCenterHomeState(
        isSentinelEnabled = isSentinelEnabled,
        breachLoadingResult = LoadingResult.Success(
            Breach(0, emptyList(), emptyList(), emptyList(), emptyList())
        ),
        insecurePasswordsLoadingResult = LoadingResult.Loading,
        reusedPasswordsLoadingResult = LoadingResult.Loading,
        missing2faResult = LoadingResult.Loading,
        compromisedPasswordsLoadingResult = LoadingResult.Loading,
        excludedLoginItemsLoadingResult = LoadingResult.Loading,
        plan = PlanTestFactory.create(planType = planType),
        accessData = UserAccessDataTestFactory.create(
            monitorDarkWeb = monitorDarkWeb,
            monitorInactive2FA = monitorInactive2FA,
            monitorCompromisedPasswords = monitorCompromisedPasswords,
            monitorReusedPasswords = monitorReusedPasswords,
            b2bUpsell = b2bUpsell
        )
    )
}
