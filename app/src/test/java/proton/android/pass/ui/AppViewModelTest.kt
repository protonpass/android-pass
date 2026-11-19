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
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import proton.android.pass.appconfig.fakes.FakeAppConfig
import proton.android.pass.autofill.fakes.FakeAutofillManager
import proton.android.pass.biometry.FakeNeedsBiometricAuth
import proton.android.pass.data.api.usecases.ObserveShouldShowExploreTab
import proton.android.pass.data.api.usecases.ObserveUpgradeInfo
import proton.android.pass.data.api.usecases.UpgradeAction
import proton.android.pass.data.api.usecases.UpgradeInfo
import proton.android.pass.data.api.usecases.UpsellAudience
import proton.android.pass.data.api.usecases.inappmessages.ObserveDeliverableBannerInAppMessages
import proton.android.pass.data.fakes.usecases.FakeObserveReadyAccounts
import proton.android.pass.data.fakes.usecases.FakeObserveUpgradeInfo
import proton.android.pass.data.fakes.usecases.FakeReconcileAppLock
import proton.android.pass.data.fakes.usecases.FakeSeedAppLockStore
import proton.android.pass.data.fakes.usecases.inappmessages.FakeChangeInAppMessageStatus
import proton.android.pass.data.fakes.usecases.simplelogin.FakeObserveSimpleLoginSyncStatus
import proton.android.pass.domain.PlanType
import proton.android.pass.domain.UserId
import proton.android.pass.domain.inappmessages.InAppMessage
import proton.android.pass.network.fakes.FakeNetworkMonitor
import proton.android.pass.notifications.fakes.FakeNotificationManager
import proton.android.pass.notifications.fakes.FakeSnackbarDispatcher
import proton.android.pass.preferences.FakeFeatureFlagsPreferenceRepository
import proton.android.pass.preferences.FakePreferenceRepository
import proton.android.pass.searchoptions.fakes.FakeHomeSearchOptionsRepository
import proton.android.pass.telemetry.fakes.FakeTelemetryManager
import proton.android.pass.test.MainDispatcherRule
import proton.android.pass.ui.launcher.FakeInAppUpdatesManager

class AppViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var observeUpgradeInfo: FakeObserveUpgradeInfo
    private lateinit var snackbarDispatcher: FakeSnackbarDispatcher
    private lateinit var networkMonitor: FakeNetworkMonitor
    private val showExplore = MutableStateFlow(false)

    @Before
    fun setup() {
        observeUpgradeInfo = FakeObserveUpgradeInfo()
        snackbarDispatcher = FakeSnackbarDispatcher()
        networkMonitor = FakeNetworkMonitor()
    }

    @Test
    fun `admin audience yields admin web upgrade action`() = runTest {
        setUpgradeInfo(audience = UpsellAudience.Admin)

        assertThat(viewModel().awaitUpgradeAction()).isEqualTo(UpgradeAction.AdminWeb)
    }

    @Test
    fun `member audience yields contact admin upgrade action`() = runTest {
        setUpgradeInfo(audience = UpsellAudience.Member)

        assertThat(viewModel().awaitUpgradeAction()).isEqualTo(UpgradeAction.ContactAdmin)
    }

    @Test
    fun `consumer with upgrade available yields in-app upgrade action`() = runTest {
        setUpgradeInfo(upgradeAvailable = true)

        assertThat(viewModel().awaitUpgradeAction()).isEqualTo(UpgradeAction.InApp)
    }

    @Test
    fun `no upgrade path yields none upgrade action`() = runTest {
        setUpgradeInfo()

        assertThat(viewModel().awaitUpgradeAction()).isEqualTo(UpgradeAction.None)
    }

    @Test
    fun `upgrade action follows audience changes between calls`() = runTest {
        setUpgradeInfo(audience = UpsellAudience.Member)
        val instance = viewModel()
        assertThat(instance.awaitUpgradeAction()).isEqualTo(UpgradeAction.ContactAdmin)

        setUpgradeInfo(audience = UpsellAudience.Admin)

        assertThat(instance.awaitUpgradeAction()).isEqualTo(UpgradeAction.AdminWeb)
    }

    @Test
    fun `awaiting upgrade action suspends until the first real upgrade info`() = runTest {
        val gate = CompletableDeferred<UpgradeInfo>()
        val instance = viewModel(FlowObserveUpgradeInfo(flow { emit(gate.await()) }))

        val pending = async { instance.awaitUpgradeAction() }
        runCurrent()
        assertThat(pending.isCompleted).isFalse()

        gate.complete(FakeObserveUpgradeInfo.DEFAULT.copy(upsellAudience = UpsellAudience.Admin))

        assertThat(pending.await()).isEqualTo(UpgradeAction.AdminWeb)
    }

    @Test
    fun `awaiting upgrade action skips the loading placeholder plan`() = runTest {
        val loading = FakeObserveUpgradeInfo.DEFAULT.copy(
            plan = FakeObserveUpgradeInfo.DEFAULT.plan.copy(planType = PlanType.Unknown()),
            isUpgradeAvailable = false
        )
        val real = FakeObserveUpgradeInfo.DEFAULT.copy(upsellAudience = UpsellAudience.Member)
        val instance = viewModel(FlowObserveUpgradeInfo(flowOf(loading, real)))

        assertThat(instance.awaitUpgradeAction()).isEqualTo(UpgradeAction.ContactAdmin)
    }

    @Test
    fun `awaiting upgrade action falls back to in-app when upgrade info fails`() = runTest {
        val instance = viewModel(ThrowingObserveUpgradeInfo())

        assertThat(instance.awaitUpgradeAction()).isEqualTo(UpgradeAction.InApp)
    }

    @Test
    fun `awaiting upgrade action falls back to in-app when upgrade info never arrives`() = runTest {
        val instance = viewModel(FlowObserveUpgradeInfo(flow { awaitCancellation() }))

        assertThat(instance.awaitUpgradeAction()).isEqualTo(UpgradeAction.InApp)
    }

    private fun setUpgradeInfo(audience: UpsellAudience = UpsellAudience.None, upgradeAvailable: Boolean = false) {
        observeUpgradeInfo.setResult(
            FakeObserveUpgradeInfo.DEFAULT.copy(
                isUpgradeAvailable = upgradeAvailable,
                upsellAudience = audience
            )
        )
    }

    private fun viewModel(upgradeInfo: ObserveUpgradeInfo = observeUpgradeInfo) = AppViewModel(
        snackbarDispatcher = snackbarDispatcher,
        needsBiometricAuth = FakeNeedsBiometricAuth(),
        reconcileAppLock = FakeReconcileAppLock(),
        seedAppLockStore = FakeSeedAppLockStore(),
        inAppUpdatesManager = FakeInAppUpdatesManager(),
        changeInAppMessageStatus = FakeChangeInAppMessageStatus(),
        telemetryManager = FakeTelemetryManager(),
        autofillManager = FakeAutofillManager(),
        preferencesRepository = FakePreferenceRepository(),
        appConfig = FakeAppConfig(),
        observeReadyAccounts = FakeObserveReadyAccounts(),
        networkMonitor = networkMonitor,
        notificationManager = FakeNotificationManager(),
        observeDeliverableBannerInAppMessages = NoBanners,
        observeSimpleLoginSyncStatus = FakeObserveSimpleLoginSyncStatus(),
        observeShouldShowExploreTab = object : ObserveShouldShowExploreTab {
            override fun invoke(): Flow<Boolean> = showExplore
        },
        observeUpgradeInfo = upgradeInfo,
        homeSearchOptionsRepository = FakeHomeSearchOptionsRepository(),
        featureFlagsPreferencesRepository = FakeFeatureFlagsPreferenceRepository()
    )

    private class ThrowingObserveUpgradeInfo : ObserveUpgradeInfo {
        override fun invoke(userId: UserId?): Flow<UpgradeInfo> = flow {
            throw IllegalStateException("upgrade info unavailable")
        }
    }

    private class FlowObserveUpgradeInfo(private val upgradeInfo: Flow<UpgradeInfo>) : ObserveUpgradeInfo {
        override fun invoke(userId: UserId?): Flow<UpgradeInfo> = upgradeInfo
    }

    private object NoBanners : ObserveDeliverableBannerInAppMessages {
        override fun invoke(userId: UserId?, refresh: Boolean): Flow<List<InAppMessage.Remote.Banner>> =
            MutableStateFlow(emptyList())
    }
}
