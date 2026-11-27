/*
 * Copyright (c) 2026 Proton AG
 * This file is part of Proton Pass.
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

package proton.android.pass.telemetry.impl.startup

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import org.junit.Before
import org.junit.Test
import proton.android.pass.account.fakes.FakeDeviceSettingsRepository
import proton.android.pass.account.fakes.telemetry.FakeIsTelemetryEnabled
import proton.android.pass.data.fakes.usecases.FakeObservePrimaryUserId
import proton.android.pass.domain.UserId
import proton.android.pass.preferences.FakeInternalSettingsRepository
import proton.android.pass.telemetry.api.GooglePlayInstallReferrer
import proton.android.pass.telemetry.api.MetaInstallReferrer
import proton.android.pass.telemetry.api.TelemetryGrowthInstallEvent
import proton.android.pass.telemetry.fakes.FakeAppInstallInfoProvider
import proton.android.pass.telemetry.fakes.FakeInstallReferrerProvider
import proton.android.pass.telemetry.fakes.FakeMetaInstallReferrerProvider
import proton.android.pass.telemetry.fakes.FakeTelemetryManager
import proton.android.pass.test.FixedClock

class TelemetryGrowthInstallEventSenderTest {

    private lateinit var observePrimaryUserId: FakeObservePrimaryUserId
    private lateinit var deviceSettingsRepository: FakeDeviceSettingsRepository
    private lateinit var isTelemetryEnabled: FakeIsTelemetryEnabled
    private lateinit var internalSettingsRepository: FakeInternalSettingsRepository
    private lateinit var appInstallInfoProvider: FakeAppInstallInfoProvider
    private lateinit var installReferrerProvider: FakeInstallReferrerProvider
    private lateinit var metaInstallReferrerProvider: FakeMetaInstallReferrerProvider
    private lateinit var telemetryManager: FakeTelemetryManager
    private lateinit var instance: TelemetryGrowthInstallEventSender

    @Before
    fun setup() {
        observePrimaryUserId = FakeObservePrimaryUserId().apply { emitUserId(UserId(USER_ID)) }
        deviceSettingsRepository = FakeDeviceSettingsRepository()
        isTelemetryEnabled = FakeIsTelemetryEnabled().apply { setEnabled(true) }
        internalSettingsRepository = FakeInternalSettingsRepository()
        appInstallInfoProvider = FakeAppInstallInfoProvider()
        installReferrerProvider = FakeInstallReferrerProvider().apply { setReferrer(GooglePlayInstallReferrer()) }
        metaInstallReferrerProvider = FakeMetaInstallReferrerProvider().apply { setReferrer(META_REFERRER) }
        telemetryManager = FakeTelemetryManager()
        instance = TelemetryGrowthInstallEventSender(
            observePrimaryUserId = observePrimaryUserId,
            deviceSettingsRepository = deviceSettingsRepository,
            isTelemetryEnabled = isTelemetryEnabled,
            internalSettingsRepository = internalSettingsRepository,
            appInstallInfoProvider = appInstallInfoProvider,
            installReferrerProvider = installReferrerProvider,
            metaInstallReferrerProvider = metaInstallReferrerProvider,
            telemetryManager = telemetryManager,
            clock = FixedClock(Instant.fromEpochMilliseconds(CURRENT_TIME_MS))
        )
    }

    @Test
    fun `sends install event with meta referrer when user exists and telemetry is enabled`() = runTest {
        startSender()

        assertThat(telemetryManager.getMemory()).containsExactly(
            TelemetryGrowthInstallEvent(
                metaEncryptedInstallReferrer = META_REFERRER.encryptedData,
                metaAttributionTimestampSeconds = META_REFERRER.attributionTimestampSeconds,
                metaIsClickThrough = META_REFERRER.isClickThrough
            )
        )
        assertThat(internalSettingsRepository.hasTelemetryGrowthInstallEventBeenSent().first()).isTrue()
    }

    @Test
    fun `does not query meta nor send install event without a primary user`() = runTest {
        observePrimaryUserId.emitUserId(null)

        startSender()

        assertNothingSent()
    }

    @Test
    fun `does not query meta nor send install event when device telemetry is disabled`() = runTest {
        deviceSettingsRepository.updateTelemetryEnabled(false)

        startSender()

        assertNothingSent()
    }

    @Test
    fun `does not query meta nor send install event when user telemetry is disabled`() = runTest {
        isTelemetryEnabled.setEnabled(false)

        startSender()

        assertNothingSent()
    }

    @Test
    fun `does not query meta nor send install event when already sent`() = runTest {
        internalSettingsRepository.setTelemetryGrowthInstallEventSent(true)

        startSender()

        assertThat(metaInstallReferrerProvider.queryCount).isEqualTo(0)
        assertThat(telemetryManager.getMemory()).isEmpty()
    }

    @Test
    fun `sends install event once user logs in`() = runTest {
        observePrimaryUserId.emitUserId(null)
        startSender()

        observePrimaryUserId.emitUserId(UserId(USER_ID))
        runCurrent()

        assertThat(telemetryManager.getMemory()).hasSize(1)
        assertThat(metaInstallReferrerProvider.queryCount).isEqualTo(1)
    }

    @Test
    fun `sends install event once when device telemetry is enabled later`() = runTest {
        deviceSettingsRepository.updateTelemetryEnabled(false)
        startSender()

        deviceSettingsRepository.updateTelemetryEnabled(true)
        runCurrent()
        deviceSettingsRepository.updateTelemetryEnabled(false)
        runCurrent()
        deviceSettingsRepository.updateTelemetryEnabled(true)
        runCurrent()

        assertThat(telemetryManager.getMemory()).hasSize(1)
        assertThat(metaInstallReferrerProvider.queryCount).isEqualTo(1)
    }

    @Test
    fun `survives install referrer failure without marking the install event as sent`() = runTest {
        installReferrerProvider.setException(IllegalStateException("referrer failure"))

        startSender()

        assertThat(telemetryManager.getMemory()).isEmpty()
        assertThat(internalSettingsRepository.hasTelemetryGrowthInstallEventBeenSent().first()).isFalse()

        installReferrerProvider.setException(null)
        deviceSettingsRepository.updateTelemetryEnabled(false)
        runCurrent()
        deviceSettingsRepository.updateTelemetryEnabled(true)
        runCurrent()

        assertThat(telemetryManager.getMemory()).hasSize(1)
        assertThat(internalSettingsRepository.hasTelemetryGrowthInstallEventBeenSent().first()).isTrue()
    }

    @Test
    fun `does not send install event and seeds sent flag when app was updated`() = runTest {
        appInstallInfoProvider.setFreshInstall(false)

        startSender()

        assertThat(metaInstallReferrerProvider.queryCount).isEqualTo(0)
        assertThat(telemetryManager.getMemory()).isEmpty()
        assertThat(internalSettingsRepository.hasTelemetryGrowthInstallEventBeenSent().first()).isTrue()
    }

    @Test
    fun `seeds sent flag on update even without a primary user or with telemetry disabled`() = runTest {
        appInstallInfoProvider.setFreshInstall(false)
        observePrimaryUserId.emitUserId(null)
        deviceSettingsRepository.updateTelemetryEnabled(false)

        startSender()

        assertThat(internalSettingsRepository.hasTelemetryGrowthInstallEventBeenSent().first()).isTrue()
    }

    @Test
    fun `does not send install event after logging in once seeded by an update`() = runTest {
        appInstallInfoProvider.setFreshInstall(false)
        observePrimaryUserId.emitUserId(null)
        startSender()

        observePrimaryUserId.emitUserId(UserId(USER_ID))
        runCurrent()

        assertThat(telemetryManager.getMemory()).isEmpty()
        assertThat(metaInstallReferrerProvider.queryCount).isEqualTo(0)
    }

    @Test
    fun `does not send install event nor seed sent flag when install info is unavailable`() = runTest {
        appInstallInfoProvider.setFreshInstall(null)

        startSender()

        assertThat(metaInstallReferrerProvider.queryCount).isEqualTo(0)
        assertThat(telemetryManager.getMemory()).isEmpty()
        assertThat(internalSettingsRepository.hasTelemetryGrowthInstallEventBeenSent().first()).isFalse()
    }

    private fun TestScope.startSender() {
        backgroundScope.launch { instance.start() }
        runCurrent()
    }

    private suspend fun assertNothingSent() {
        assertThat(metaInstallReferrerProvider.queryCount).isEqualTo(0)
        assertThat(telemetryManager.getMemory()).isEmpty()
        assertThat(internalSettingsRepository.hasTelemetryGrowthInstallEventBeenSent().first()).isFalse()
    }

    private companion object {
        private const val USER_ID = "user-id"
        private const val CURRENT_TIME_MS = 1_700_000_000_000L
        private val META_REFERRER = MetaInstallReferrer(
            encryptedData = "encrypted",
            attributionTimestampSeconds = 1_699_999_000L,
            isClickThrough = true
        )
    }
}
