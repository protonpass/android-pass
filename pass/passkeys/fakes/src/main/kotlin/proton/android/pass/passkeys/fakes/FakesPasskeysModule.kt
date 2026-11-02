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

package proton.android.pass.passkeys.fakes

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import proton.android.pass.passkeys.api.AuthenticateWithPasskey
import proton.android.pass.passkeys.api.CanDeviceSupportPasskeys
import proton.android.pass.passkeys.api.FetchWebauthnRelatedOrigins
import proton.android.pass.passkeys.api.GeneratePasskey
import proton.android.pass.passkeys.api.ParseCreatePasskeyRequest

@Module
@InstallIn(SingletonComponent::class)
abstract class FakesPasskeysModule {

    @Binds
    abstract fun bindAuthenticateWithPasskey(impl: FakeAuthenticateWithPasskey): AuthenticateWithPasskey

    @Binds
    abstract fun bindGeneratePasskey(impl: FakeGeneratePasskey): GeneratePasskey

    @Binds
    abstract fun bindParseCreatePasskeyRequest(impl: FakeParseCreatePasskeyRequest): ParseCreatePasskeyRequest

    @Binds
    abstract fun bindCheckPasskeySupport(impl: FakeCanDeviceSupportPasskeys): CanDeviceSupportPasskeys

    @Binds
    abstract fun bindFetchWebauthnRelatedOrigins(impl: FakeFetchWebauthnRelatedOrigins): FetchWebauthnRelatedOrigins
}

