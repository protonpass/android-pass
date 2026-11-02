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

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import proton.android.pass.data.api.usecases.ReconcileAppLockResult
import proton.android.pass.data.fakes.usecases.FakeClearPin
import proton.android.pass.data.impl.fakes.FakeLocalAppLockTypeDataSource
import proton.android.pass.data.impl.local.AppLockTypeRecord
import proton.android.pass.preferences.AppLockState
import proton.android.pass.preferences.AppLockTimePreference
import proton.android.pass.preferences.AppLockTypePreference
import proton.android.pass.preferences.FakeInternalSettingsRepository
import proton.android.pass.preferences.FakePreferenceRepository
import kotlin.test.assertEquals

/**
 * Chains the real use cases for Password -> Biometrics -> Password and then the startup
 * reconcile, to check whether a relaunch can bring Biometrics back.
 */
class AppLockBiometricsToPasswordRoundTripTest {

    private val ds = FakeLocalAppLockTypeDataSource()
    private val repo = FakePreferenceRepository()
    private val setType = SetAppLockTypeImpl(ds, repo, FakeClearPin())
    private val setPasswordOnly = SetPasswordOnlyLockImpl(ds, repo, FakeClearPin())
    private val reconcile = ReconcileAppLockImpl(ds, repo, FakeInternalSettingsRepository())

    private suspend fun passwordOnlyThenBiometrics() {
        repo.setAppLockTimePreference(AppLockTimePreference.InOneMinute)
        setPasswordOnly().getOrThrow()
        reconcile()
        setType(AppLockTypePreference.Biometrics).getOrThrow()
        assertEquals(
            AppLockTypeRecord.Valid(AppLockTypePreference.Biometrics, AppLockTimePreference.InOneMinute),
            ds.read()
        )
    }

    @Test
    fun `switching biometrics back to password survives a relaunch`() = runTest {
        passwordOnlyThenBiometrics()

        setPasswordOnly().getOrThrow()
        val result = reconcile()

        assertEquals(ReconcileAppLockResult.Ok, result)
        assertEquals(
            AppLockTypeRecord.Absent,
            ds.read()
        )
        assertEquals(AppLockTypePreference.None, repo.getAppLockTypePreference().first())
        assertEquals(AppLockState.Enabled, repo.getAppLockState().first())
    }
}
