/*
 * Copyright (c) 2024-2026 Proton AG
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

package proton.android.pass.passkeys.impl

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import proton.android.pass.commonrust.MobileWebauthnClientFetcher
import proton.android.pass.commonrust.PasskeyManagerInterface
import proton.android.pass.passkeys.api.AuthenticateWithPasskey
import proton.android.pass.passkeys.api.CanDeviceSupportPasskeys
import proton.android.pass.passkeys.api.FetchWebauthnRelatedOrigins
import proton.android.pass.passkeys.api.GeneratePasskey
import proton.android.pass.passkeys.api.ParseCreatePasskeyRequest
import javax.inject.Singleton
import proton.android.pass.commonrust.PasskeyManager as RustPasskeyManager

@[Module InstallIn(SingletonComponent::class)]
abstract class PasskeyBindsModule {

    @Binds
    abstract fun bindGeneratePasskey(impl: GeneratePasskeyImpl): GeneratePasskey

    @Binds
    abstract fun bindAuthenticateWithPasskey(impl: AuthenticateWithPasskeyImpl): AuthenticateWithPasskey

    @Binds
    abstract fun bindParseCreatePasskeyRequest(impl: ParseCreatePasskeyRequestImpl): ParseCreatePasskeyRequest

    @Binds
    abstract fun bindCanDeviceSupportPasskeys(impl: CanDeviceSupportPasskeysImpl): CanDeviceSupportPasskeys

    @Binds
    abstract fun bindGetPasskeyCreationData(impl: GetPasskeyCreationDataImpl): GetPasskeyCreationData

    @Binds
    internal abstract fun bindFetchWebauthnRelatedOrigins(
        impl: FetchWebauthnRelatedOriginsImpl
    ): FetchWebauthnRelatedOrigins

    @Binds
    internal abstract fun bindWebauthnFetcher(impl: WebauthnRelatedOriginsFetcher): MobileWebauthnClientFetcher

    @Binds
    abstract fun bindPasskeyManager(impl: RustPasskeyManager): PasskeyManagerInterface
}

@[Module InstallIn(SingletonComponent::class)]
object PasskeyModule {

    @[Provides Singleton]
    fun providePasskeyManager(fetcher: MobileWebauthnClientFetcher): RustPasskeyManager =
        RustPasskeyManager().apply { registerWebauthnFetcher(fetcher) }
}
