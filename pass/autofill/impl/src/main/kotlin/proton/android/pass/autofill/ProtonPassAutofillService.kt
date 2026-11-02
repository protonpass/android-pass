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

package proton.android.pass.autofill

import android.os.CancellationSignal
import android.service.autofill.AutofillService
import android.service.autofill.FillCallback
import android.service.autofill.FillRequest
import android.service.autofill.SaveCallback
import android.service.autofill.SaveRequest
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import proton.android.pass.autofill.autofillhealth.service.AutofillHealthMonitor
import proton.android.pass.autofill.autofillhealth.troubleshooting.data.AutofillWorkingBrowsersStore
import proton.android.pass.autofill.debug.AutofillDebugSaver
import proton.android.pass.autofill.telemetry.AutofillRequestMetrics
import proton.android.pass.common.api.AppDispatchers
import proton.android.pass.data.api.usecases.GetPrimaryUserId
import proton.android.pass.log.api.PassLogger
import proton.android.pass.preferences.FeatureFlag
import proton.android.pass.preferences.FeatureFlagsPreferencesRepository
import proton.android.pass.preferences.UserPreferencesRepository
import proton.android.pass.preferences.settings.AutosavePreference
import proton.android.pass.telemetry.api.TelemetryManager
import javax.inject.Inject

@AndroidEntryPoint
class ProtonPassAutofillService : AutofillService() {

    @Inject
    lateinit var autofillServiceManager: AutofillServiceManager

    @Inject
    lateinit var telemetryManager: TelemetryManager

    @Inject
    lateinit var getPrimaryUserId: GetPrimaryUserId

    @Inject
    lateinit var thirdPartyModeProvider: ThirdPartyModeProvider

    @Inject
    lateinit var ffRepo: FeatureFlagsPreferencesRepository

    @Inject
    lateinit var userPreferencesRepository: UserPreferencesRepository

    @Inject
    lateinit var healthMonitor: AutofillHealthMonitor

    @Inject
    lateinit var workingBrowsersStore: AutofillWorkingBrowsersStore

    @Inject
    lateinit var appDispatchers: AppDispatchers

    private val serviceScope by lazy { CoroutineScope(appDispatchers.main + SupervisorJob()) }

    @Volatile
    private var isDebugMode: Boolean = false

    override fun onCreate() {
        super.onCreate()
        serviceScope.launch {
            ffRepo.get<Boolean>(FeatureFlag.AUTOFILL_DEBUG_MODE)
                .collect {
                    if (it) {
                        healthMonitor.recordCreate()
                    }
                    isDebugMode = it
                }
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onConnected() {
        super.onConnected()
        PassLogger.i(TAG, "Autofill service connected")
        if (isDebugMode) {
            PassLogger.i(TAG, "Starting health monitor")
            healthMonitor.recordConnect()
        }
    }

    override fun onDisconnected() {
        PassLogger.i(TAG, "Autofill service disconnected")
        if (isDebugMode) {
            healthMonitor.recordDisconnect()
        }
        super.onDisconnected()
    }

    override fun onFillRequest(
        request: FillRequest,
        cancellationSignal: CancellationSignal,
        callback: FillCallback
    ) {
        // Sampling and the clock must be fixed before the blocking preference reads below.
        val metrics = AutofillRequestMetrics.start(telemetryManager)
        val requestFlags: List<RequestFlags> = RequestFlags.fromValue(request.flags)
        if (requestFlags.isNotEmpty()) {
            PassLogger.i(TAG, "onFillRequest request flags: $requestFlags")
        }

        request.fillContexts.lastOrNull()?.structure?.activityComponent?.packageName
            ?.let { packageName -> workingBrowsersStore.recordWorkingBrowser(packageName) }

        val isDebugModeEnabled = runBlocking {
            ffRepo.get<Boolean>(FeatureFlag.AUTOFILL_DEBUG_MODE).first()
        }
        isDebugMode = isDebugModeEnabled

        if (isDebugModeEnabled) {
            runBlocking {
                AutofillDebugSaver.save(this@ProtonPassAutofillService, request, appDispatchers)
            }
        }

        val autofillDisplayPreference = runBlocking {
            userPreferencesRepository.getAutofillDisplayPreference().first()
        }

        val isAutosaveEnabled = runBlocking {
            userPreferencesRepository.observeAutosavePreference().first()
        } == AutosavePreference.Enabled

        AutoFillHandler.handleAutofill(
            context = this@ProtonPassAutofillService,
            request = request,
            callback = callback,
            cancellationSignal = cancellationSignal,
            autofillServiceManager = autofillServiceManager,
            telemetryManager = telemetryManager,
            getPrimaryUserId = getPrimaryUserId,
            thirdPartyModeProvider = thirdPartyModeProvider,
            healthMonitor = if (isDebugModeEnabled) healthMonitor else null,
            autofillDisplayPreference = autofillDisplayPreference,
            isAutosaveEnabled = isAutosaveEnabled,
            appDispatchers = appDispatchers,
            metrics = metrics
        )
    }

    override fun onSaveRequest(request: SaveRequest, callback: SaveCallback) {
        AutoSaveHandler.handleOnSave(this, request, callback)
    }

    companion object {
        private const val TAG = "ProtonPassAutofillService"
    }
}
