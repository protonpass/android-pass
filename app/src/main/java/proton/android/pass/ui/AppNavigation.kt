/*
 * Copyright (c) 2023-2026 Proton AG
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

import proton.android.pass.domain.UserId
import proton.android.pass.domain.features.PaidFeature

sealed interface AppNavigation {
    data object Upgrade : AppNavigation
    data object AdminUpgrade : AppNavigation
    data object Finish : AppNavigation
    data object Restart : AppNavigation
    data object PasswordManagement : AppNavigation
    data object RecoveryEmail : AppNavigation
    data object SecurityKeys : AppNavigation
    data object AddAccount : AppNavigation
    data object ForceSignOutAllUsers : AppNavigation

    @JvmInline
    value class UpsellFeature(val paidFeature: PaidFeature) : AppNavigation

    @JvmInline
    value class ForceSignOut(val userId: UserId) : AppNavigation

    @JvmInline
    value class SignIn(val userId: UserId) : AppNavigation

    @JvmInline
    value class SignOut(val userId: UserId) : AppNavigation

    @JvmInline
    value class RemoveAccount(val userId: UserId) : AppNavigation

    @JvmInline
    value class SwitchAccount(val userId: UserId) : AppNavigation
}
