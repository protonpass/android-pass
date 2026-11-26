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

import android.app.assist.AssistStructure.WindowNode
import android.content.Context
import android.os.Build
import android.os.CancellationSignal
import android.service.autofill.Dataset
import android.service.autofill.FillCallback
import android.service.autofill.FillRequest
import android.service.autofill.FillResponse
import android.view.Display
import androidx.annotation.ChecksSdkIntAtLeast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import proton.android.pass.autofill.Utils.getWindowNodes
import proton.android.pass.autofill.entities.AssistInfo
import proton.android.pass.autofill.entities.AutofillData
import proton.android.pass.autofill.extensions.BrowserVerification
import proton.android.pass.autofill.extensions.addSaveInfo
import proton.android.pass.autofill.extensions.isBrowser
import proton.android.pass.autofill.extensions.verifyBrowser
import proton.android.pass.autofill.heuristics.NodeCluster
import proton.android.pass.autofill.heuristics.NodeClusterer
import proton.android.pass.autofill.heuristics.NodeExtractor
import proton.android.pass.autofill.heuristics.focused
import proton.android.pass.autofill.autofillhealth.model.AutofillHealthEventType
import proton.android.pass.autofill.autofillhealth.service.AutofillHealthMonitor
import proton.android.pass.common.api.AppDispatchers
import proton.android.pass.common.api.None
import proton.android.pass.common.api.Option
import proton.android.pass.common.api.some
import proton.android.pass.common.api.toOption
import proton.android.pass.commonui.api.AndroidUtils
import proton.android.pass.data.api.usecases.GetPrimaryUserId
import proton.android.pass.domain.entity.AppName
import proton.android.pass.domain.entity.PackageInfo
import proton.android.pass.domain.entity.PackageName
import proton.android.pass.log.api.PassLogger
import proton.android.pass.preferences.AutofillDisplayPreference
import proton.android.pass.autofill.telemetry.AutofillRequestMetrics
import proton.android.pass.autofill.telemetry.RequestOutcome
import proton.android.pass.autofill.telemetry.RequestStage
import proton.android.pass.signingcertificates.SigningCertificateFingerprints
import proton.android.pass.telemetry.api.TelemetryManager

object AutoFillHandler {

    private const val TAG = "AutoFillHandler"

    @Suppress("LongParameterList")
    fun handleAutofill(
        context: Context,
        request: FillRequest,
        callback: FillCallback,
        cancellationSignal: CancellationSignal,
        autofillServiceManager: AutofillServiceManager,
        telemetryManager: TelemetryManager,
        getPrimaryUserId: GetPrimaryUserId,
        thirdPartyModeProvider: ThirdPartyModeProvider,
        autofillDisplayPreference: AutofillDisplayPreference,
        isAutosaveEnabled: Boolean,
        healthMonitor: AutofillHealthMonitor? = null,
        appDispatchers: AppDispatchers,
        metrics: AutofillRequestMetrics
    ) {
        val flags = RequestFlags.fromValue(request.flags)
        metrics.recordRequest(
            packageName = Utils.getApplicationPackageName(request.fillContexts),
            compatRequest = flags.contains(RequestFlags.FLAG_COMPATIBILITY_MODE_REQUEST),
            manualRequest = flags.contains(RequestFlags.FLAG_MANUAL_REQUEST),
            inlinePresent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                request.inlineSuggestionsRequest != null
            } else {
                null
            }
        )
        val windowNode = getWindowNodes(request.fillContexts).lastOrNull()
        if (windowNode?.rootViewNode == null) {
            PassLogger.i(TAG, "No window node found")
            metrics.finish(RequestOutcome.NoStructure)
            callback.onSuccess(null)
            return
        }

        val handler = CoroutineExceptionHandler { _, exception ->
            PassLogger.w(TAG, "Error handling autofill")
            PassLogger.w(TAG, exception)
            healthMonitor?.recordFillRequest(
                packageName = Utils.getApplicationPackageName(request.fillContexts),
                type = AutofillHealthEventType.FILL_REQUEST_ERROR
            )
            metrics.finish(RequestOutcome.InternalError)
            callback.onSuccess(null)
        }
        val job = CoroutineScope(appDispatchers.io).launch(handler) {
            val response = searchAndFill(
                context = context,
                windowNode = windowNode,
                request = request,
                autofillServiceManager = autofillServiceManager,
                telemetryManager = telemetryManager,
                getPrimaryUserId = getPrimaryUserId,
                thirdPartyModeProvider = thirdPartyModeProvider,
                healthMonitor = healthMonitor,
                autofillDisplayPreference = autofillDisplayPreference,
                isAutosaveEnabled = isAutosaveEnabled,
                metrics = metrics
            )

            callback.onSuccess(response.value())
        }
        // Cancellation never reaches the exception handler, so it is recorded on completion. finish() is a
        // no-op when a terminal outcome was already recorded.
        job.invokeOnCompletion { cause ->
            if (cause != null) {
                metrics.finish(
                    if (cause is CancellationException) RequestOutcome.Cancelled else RequestOutcome.InternalError
                )
            }
        }

        cancellationSignal.setOnCancelListener {
            job.cancel()
        }
    }

    @Suppress("LongParameterList", "LongMethod")
    private suspend fun searchAndFill(
        context: Context,
        windowNode: WindowNode,
        request: FillRequest,
        autofillServiceManager: AutofillServiceManager,
        telemetryManager: TelemetryManager,
        getPrimaryUserId: GetPrimaryUserId,
        thirdPartyModeProvider: ThirdPartyModeProvider,
        autofillDisplayPreference: AutofillDisplayPreference,
        isAutosaveEnabled: Boolean,
        healthMonitor: AutofillHealthMonitor? = null,
        metrics: AutofillRequestMetrics
    ): Option<FillResponse> {
        val applicationPackageName = PackageName(Utils.getApplicationPackageName(request.fillContexts))
        val shouldAutofill = shouldAutofill(
            context = context,
            getPrimaryUserId = getPrimaryUserId,
            request = request,
            windowNode = windowNode,
            packageName = applicationPackageName.value,
            thirdPartyModeProvider = thirdPartyModeProvider,
            metrics = metrics
        )
        val assistInfo = when (shouldAutofill) {
            is ShouldAutofillResult.No -> {
                PassLogger.i(TAG, "Should not autofill, reason: ${shouldAutofill.reason}")
                healthMonitor?.recordFillRequest(
                    packageName = applicationPackageName.value,
                    type = AutofillHealthEventType.FILL_REQUEST_SKIPPED,
                    details = shouldAutofill.reason
                )
                metrics.finish(shouldAutofill.outcome)
                return None
            }

            is ShouldAutofillResult.Yes -> {
                PassLogger.i(TAG, "Should autofill")
                shouldAutofill.assistInfo
            }
        }

        val packageInfo = PackageInfo(
            packageName = applicationPackageName,
            appName = AndroidUtils.getApplicationName(context, applicationPackageName.value).value()
                ?.let { appName -> AppName(appName) }
                ?: AppName(applicationPackageName.value),
            hashes = SigningCertificateFingerprints.of(
                context = context,
                packageName = applicationPackageName.value
            )
        )

        val hasUrl = assistInfo.url.isNotEmpty()

        val browserVerification = packageInfo.verifyBrowser(
            allowedFingerprints = BrowserSigningCertificateAllowlist.get(context, applicationPackageName.value)
        )
        val isDangerousAutofill = browserVerification != BrowserVerification.VERIFIED && hasUrl
        val isUnverifiedBrowser = browserVerification == BrowserVerification.UNVERIFIED

        val autofillData = AutofillData(assistInfo, packageInfo, isDangerousAutofill, isUnverifiedBrowser)
        val windowDisplayId = getWindowDisplayId(windowNode)
        PassLogger.i(TAG, "Window displayId: $windowDisplayId")
        val usedInlinePath = autofillDisplayPreference == AutofillDisplayPreference.Inline &&
            hasSupportForInlineSuggestions(request, windowDisplayId)
        metrics.reachedStage(RequestStage.Matching)
        val datasetList = if (usedInlinePath) {
            request.inlineSuggestionsRequest?.let {
                autofillServiceManager.createSuggestedItemsDatasetList(
                    autofillData = autofillData,
                    inlineSuggestionsRequest = it,
                    onOfferedItemsCount = metrics::recordOfferedItems
                )
            } ?: emptyList()
        } else {
            autofillServiceManager.createMenuPresentationDataset(
                autofillData = autofillData,
                onOfferedItemsCount = metrics::recordOfferedItems
            )
        }

        val webDomain = assistInfo.url.value()?.takeIf { it.isNotBlank() }
        if (datasetList.isEmpty()) {
            metrics.finish(RequestOutcome.NoMatchingItems)
            healthMonitor?.recordFillRequest(
                packageName = applicationPackageName.value,
                type = AutofillHealthEventType.FILL_REQUEST_NONE,
                webDomain = webDomain
            )
        } else {
            healthMonitor?.recordFillRequest(
                packageName = applicationPackageName.value,
                type = if (usedInlinePath) {
                    AutofillHealthEventType.FILL_REQUEST_INLINE
                } else {
                    AutofillHealthEventType.FILL_REQUEST_MENU
                },
                webDomain = webDomain
            )
        }

        metrics.reachedStage(RequestStage.Response)
        val response = generateResponse(
            datasetList = datasetList,
            packageName = applicationPackageName,
            assistInfo = assistInfo,
            request = request,
            telemetryManager = telemetryManager,
            thirdPartyModeProvider = thirdPartyModeProvider,
            isAutosaveEnabled = isAutosaveEnabled
        )
        metrics.finish(if (response.value() != null) RequestOutcome.ResponseReady else RequestOutcome.Cancelled)
        return response
    }

    @Suppress("LongParameterList")
    private suspend fun generateResponse(
        datasetList: List<Dataset>,
        packageName: PackageName,
        assistInfo: AssistInfo,
        request: FillRequest,
        telemetryManager: TelemetryManager,
        thirdPartyModeProvider: ThirdPartyModeProvider,
        isAutosaveEnabled: Boolean
    ): Option<FillResponse> {
        if (datasetList.isEmpty()) {
            PassLogger.i(TAG, "No dataset found")
            return None
        }

        val responseBuilder = FillResponse.Builder()
        datasetList.forEach { responseBuilder.addDataset(it) }

        if (isAutosaveEnabled) {
            responseBuilder.addSaveInfo(
                request = request,
                cluster = assistInfo.cluster,
                packageName = packageName,
                thirdPartyModeProvider = thirdPartyModeProvider
            )
        }

        return if (!currentCoroutineContext().isActive) {
            PassLogger.i(TAG, "Job was cancelled")
            None
        } else {
            val event = AutofillDisplayed(
                source = AutofillTriggerSource.Source,
                eventItemType = assistInfo.cluster.eventItemType(),
                app = packageName
            )
            telemetryManager.sendEvent(event)
            responseBuilder.build().some()
        }
    }

    @Suppress("ReturnCount", "LongParameterList")
    private suspend fun shouldAutofill(
        context: Context,
        getPrimaryUserId: GetPrimaryUserId,
        request: FillRequest,
        windowNode: WindowNode,
        packageName: String,
        thirdPartyModeProvider: ThirdPartyModeProvider,
        metrics: AutofillRequestMetrics
    ): ShouldAutofillResult {
        if (isSelfAutofill(context, packageName)) {
            return ShouldAutofillResult.No("Do not self autofill", RequestOutcome.PolicyBlocked)
        }

        if (getPrimaryUserId() == null) {
            return ShouldAutofillResult.No("No user found", RequestOutcome.AccountUnavailable)
        }

        val requestFlags: List<RequestFlags> = RequestFlags.fromValue(request.flags)
        val extractionResult = NodeExtractor(requestFlags).extract(
            windowNode.rootViewNode,
            packageName
        )
        if (extractionResult.fields.isEmpty()) {
            if (PackageName(value = packageName).isBrowser() &&
                !thirdPartyModeProvider.isThirdPartyModeEnabled(browserPackage = packageName)
            ) {
                PassLogger.i(TAG, "isThirdPartyModeEnabled is not activated for : $packageName")
            }
            metrics.recordFields(0)
            return ShouldAutofillResult.No("No fields found", RequestOutcome.NoFields)
        }
        metrics.recordFields(extractionResult.fields.size)
        PassLogger.d(TAG, "Fields found: ${extractionResult.fields.map { it.type }.joinToString()}")

        val clusteredNodes = NodeClusterer.cluster(extractionResult.fields)
        PassLogger.d(TAG, "Clusters found: ${clusteredNodes.joinToString()}")

        val focusedCluster = clusteredNodes.focused()
        metrics.recordClusters(
            count = clusteredNodes.size,
            focused = focusedCluster != NodeCluster.Empty,
            urlResolved = !focusedCluster.url().isNullOrBlank()
        )

        if (focusedCluster == NodeCluster.Empty) {
            return if (clusteredNodes.size > 1) {
                val type = clusteredNodes.firstOrNull()?.type()
                ShouldAutofillResult.No(
                    "Cluster of type: $type found, but not focused",
                    RequestOutcome.NoFocusedCluster
                )
            } else {
                ShouldAutofillResult.No("No clusters found", RequestOutcome.NoFocusedCluster)
            }
        }

        val assistInfo = AssistInfo(
            cluster = focusedCluster,
            url = focusedCluster.url().toOption()
        )

        return ShouldAutofillResult.Yes(assistInfo)
    }

    @ChecksSdkIntAtLeast(api = Build.VERSION_CODES.R)
    private fun hasSupportForInlineSuggestions(request: FillRequest, windowDisplayId: Int): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (windowDisplayId != Display.DEFAULT_DISPLAY) {
                PassLogger.i(
                    TAG,
                    "Inline suggestions disabled on non-default display ($windowDisplayId)"
                )
                return false
            }
            request.inlineSuggestionsRequest?.let {
                val maxSuggestion = it.maxSuggestionCount
                val specCount = it.inlinePresentationSpecs.count()
                maxSuggestion > 0 && specCount > 0
            } == true
        } else {
            false
        }
    }

    private fun getWindowDisplayId(windowNode: WindowNode): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        windowNode.displayId
    } else {
        Display.DEFAULT_DISPLAY
    }

    private fun isSelfAutofill(context: Context, packageName: String): Boolean {
        val autofillService = context.packageName
        return autofillService == packageName
    }

    sealed interface ShouldAutofillResult {
        data class No(val reason: String, val outcome: RequestOutcome) : ShouldAutofillResult
        data class Yes(val assistInfo: AssistInfo) : ShouldAutofillResult
    }
}
