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

package proton.android.pass.data.impl.usecases.capabilities

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import proton.android.pass.data.fakes.usecases.FakeObserveOrganizationSettings
import proton.android.pass.data.fakes.usecases.FakeObserveUserAccessData
import proton.android.pass.domain.ForceLockSeconds
import proton.android.pass.domain.OrganizationSettings
import proton.android.pass.domain.OrganizationShareMode
import proton.android.pass.domain.organizations.OrganizationAliasMode
import proton.android.pass.domain.organizations.OrganizationItemShareMode
import proton.android.pass.domain.organizations.OrganizationPasswordPolicy
import proton.android.pass.domain.organizations.OrganizationSecureLinkMode
import proton.android.pass.domain.organizations.OrganizationSharingPolicy
import proton.android.pass.domain.organizations.OrganizationVaultCreateMode
import proton.android.pass.domain.organizations.OrganizationVaultsPolicy
import proton.android.pass.test.domain.UserAccessDataTestFactory

internal class CanCreateSecureLinkImplTest {

    private lateinit var instance: CanCreateSecureLinkImpl

    private lateinit var observeOrganizationSettings: FakeObserveOrganizationSettings
    private lateinit var observeUserAccessData: FakeObserveUserAccessData

    @Before
    fun setup() {
        observeOrganizationSettings = FakeObserveOrganizationSettings()
        observeUserAccessData = FakeObserveUserAccessData()

        instance = CanCreateSecureLinkImpl(
            observeOrganizationSettings = observeOrganizationSettings,
            observeUserAccessData = observeUserAccessData
        )
    }

    @Test
    fun `pass basic user with public links allowed can create secure links`() = runTest {
        observeUserAccessData.sendValue(UserAccessDataTestFactory.basic(publicLinkCreationAllowed = true))

        assertThat(instance().first()).isTrue()
    }

    @Test
    fun `user with public links disallowed cannot create secure links`() = runTest {
        observeUserAccessData.sendValue(UserAccessDataTestFactory.basic(publicLinkCreationAllowed = false))

        assertThat(instance().first()).isFalse()
    }

    @Test
    fun `missing access data cannot create secure links`() = runTest {
        observeUserAccessData.sendValue(null)

        assertThat(instance().first()).isFalse()
    }

    @Test
    fun `organization with secure links enabled and public links allowed can create secure links`() = runTest {
        observeOrganizationSettings.emitValue(organization(OrganizationSecureLinkMode.Enabled))
        observeUserAccessData.sendValue(UserAccessDataTestFactory.create(publicLinkCreationAllowed = true))

        assertThat(instance().first()).isTrue()
    }

    @Test
    fun `organization with secure links disabled cannot create secure links`() = runTest {
        observeOrganizationSettings.emitValue(organization(OrganizationSecureLinkMode.Disabled))
        observeUserAccessData.sendValue(UserAccessDataTestFactory.create(publicLinkCreationAllowed = true))

        assertThat(instance().first()).isFalse()
    }

    @Test
    fun `organization with public links disallowed cannot create secure links`() = runTest {
        observeOrganizationSettings.emitValue(organization(OrganizationSecureLinkMode.Enabled))
        observeUserAccessData.sendValue(UserAccessDataTestFactory.create(publicLinkCreationAllowed = false))

        assertThat(instance().first()).isFalse()
    }

    private fun organization(secureLinkMode: OrganizationSecureLinkMode) = OrganizationSettings.Organization(
        canUpdate = false,
        shareMode = OrganizationShareMode.Unrestricted,
        forceLockSeconds = ForceLockSeconds.NotEnforced,
        passwordPolicy = OrganizationPasswordPolicy(),
        vaultsPolicy = OrganizationVaultsPolicy(vaultCreateMode = OrganizationVaultCreateMode.AllUsers),
        sharingPolicy = OrganizationSharingPolicy(
            itemShareMode = OrganizationItemShareMode.Enabled,
            secureLinkMode = secureLinkMode
        ),
        aliasMode = OrganizationAliasMode.AllowedForAllMembers
    )
}
