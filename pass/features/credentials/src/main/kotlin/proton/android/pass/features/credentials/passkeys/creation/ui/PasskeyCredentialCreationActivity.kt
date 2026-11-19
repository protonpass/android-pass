/*
 * Copyright (c) 2025-2026 Proton AG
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

package proton.android.pass.features.credentials.passkeys.creation.ui

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.annotation.RequiresApi
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.credentials.CreatePublicKeyCredentialRequest
import androidx.credentials.CreatePublicKeyCredentialResponse
import androidx.credentials.provider.CallingAppInfo
import androidx.credentials.provider.PendingIntentHandler
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import proton.android.pass.appconfig.api.AppConfig
import proton.android.pass.appconfig.api.BuildFlavor.Companion.upgradeUrl
import proton.android.pass.appconfig.api.PROTON_ADMIN_UPGRADE_URL
import proton.android.pass.commonui.api.BrowserUtils
import proton.android.pass.commonui.api.PassTheme
import proton.android.pass.commonui.api.enableEdgeToEdgeProtonPass
import proton.android.pass.composecomponents.impl.dialogs.WarningReloadAppDialog
import proton.android.pass.composecomponents.impl.theme.isDark
import proton.android.pass.data.api.usecases.UpgradeAction
import proton.android.pass.features.credentials.R
import proton.android.pass.features.credentials.passkeys.creation.navigation.PasskeyCredentialCreationNavEvent
import proton.android.pass.features.credentials.passkeys.creation.presentation.PasskeyCredentialCreationEvent
import proton.android.pass.features.credentials.passkeys.creation.presentation.PasskeyCredentialCreationRequest
import proton.android.pass.features.credentials.passkeys.creation.presentation.PasskeyCredentialCreationState
import proton.android.pass.features.credentials.passkeys.creation.presentation.PasskeyCredentialCreationViewModel
import proton.android.pass.features.credentials.shared.passkeys.events.PasskeyLastStage
import proton.android.pass.features.credentials.shared.passkeys.events.PasskeyOperationOutcome
import proton.android.pass.features.credentials.shared.passkeys.search.PasskeyActivityOriginResolver
import proton.android.pass.log.api.PassLogger
import proton.android.pass.notifications.api.SnackbarDispatcher
import proton.android.pass.notifications.api.ToastManager
import proton.android.pass.passkeys.api.ParseCreatePasskeyRequest
import javax.inject.Inject

@[AndroidEntryPoint RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)]
internal class PasskeyCredentialCreationActivity : FragmentActivity() {

    @Inject
    internal lateinit var parseCreatePasskeyRequest: ParseCreatePasskeyRequest

    @Inject
    internal lateinit var passkeyActivityOriginResolver: PasskeyActivityOriginResolver

    @Inject
    internal lateinit var snackbarDispatcher: SnackbarDispatcher

    @Inject
    internal lateinit var toastManager: ToastManager

    @Inject
    internal lateinit var appConfig: AppConfig

    private val viewModel: PasskeyCredentialCreationViewModel by viewModels()

    private val providerRequest by lazy { PendingIntentHandler.retrieveProviderCreateCredentialRequest(intent) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        PassLogger.i(TAG, "onCreate invoked")

        viewModel.onOperationStarted(
            packageName = providerRequest?.callingAppInfo?.packageName,
            originPopulated = providerRequest?.callingAppInfo?.isOriginPopulated()
        )

        lifecycleScope.launch {
            val request = getPasskeyCredentialCreationRequest()
            if (request == null) {
                PassLogger.w(TAG, "Passkey creation request could not be resolved, closing")
                // No-op when the origin failure already recorded its own outcome.
                viewModel.onOperationFinished(
                    outcome = PasskeyOperationOutcome.InvalidRequest,
                    lastStage = PasskeyLastStage.RequestResolution
                )
            }

            viewModel.onUpdateRequest(request)
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.stateFlow.collectLatest { state ->
                    when (state) {
                        PasskeyCredentialCreationState.NotReady -> Unit
                        PasskeyCredentialCreationState.Close -> onCancelCreationRequest()
                        is PasskeyCredentialCreationState.Ready -> setContent(state)
                    }
                }
            }
        }
    }

    override fun onStop() {
        snackbarDispatcher.reset()

        super.onStop()
    }

    override fun onDestroy() {
        // Back press or any other finish without a recorded terminal outcome. No-op once one was recorded.
        if (isFinishing) viewModel.onUserCancelled()

        super.onDestroy()
    }

    private fun setContent(state: PasskeyCredentialCreationState.Ready) {
        enableEdgeToEdgeProtonPass()
        setContent {
            val context = LocalContext.current
            val isDark = isDark(state.themePreference)
            var showWarningReloadAppDialog by rememberSaveable { mutableStateOf(false) }
            LaunchedEffect(isDark) {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightNavigationBars = !isDark
                    isAppearanceLightStatusBars = !isDark
                }
            }
            PassTheme(isDark = isDark) {
                PasskeyCredentialCreationScreen(
                    state = state,
                    onNavigate = { destination ->
                        onCreationNavigate(
                            destination = destination,
                            state = state,
                            context = context,
                            onShowWarningReloadAppDialog = { showWarningReloadAppDialog = true }
                        )
                    },
                    onEvent = { event ->
                        when (event) {
                            is PasskeyCredentialCreationEvent.OnEventConsumed -> {
                                viewModel.onConsumeEvent(event = event.event)
                            }

                            is PasskeyCredentialCreationEvent.OnItemSelected -> {
                                viewModel.onItemSelected(itemUiModel = event.itemUiModel)
                            }

                            is PasskeyCredentialCreationEvent.OnItemSelectionConfirmed -> {
                                viewModel.onItemSelectionConfirmed(
                                    itemUiModel = event.itemUiModel,
                                    request = state.request
                                )
                            }
                        }
                    }
                )

                if (showWarningReloadAppDialog) {
                    WarningReloadAppDialog(
                        onOkClick = { reminderCheck ->
                            showWarningReloadAppDialog = false
                            if (reminderCheck) {
                                viewModel.doNotDisplayReloadAppWarningDialog()
                            }
                            openUpgradeWebsite(context)
                        },
                        onCancelClick = {
                            showWarningReloadAppDialog = false
                        }
                    )
                }
            }
        }
    }

    private fun onCreationNavigate(
        destination: PasskeyCredentialCreationNavEvent,
        state: PasskeyCredentialCreationState.Ready,
        context: Context,
        onShowWarningReloadAppDialog: () -> Unit
    ) {
        when (destination) {
            PasskeyCredentialCreationNavEvent.Cancel -> onCancelCreationRequest()
            is PasskeyCredentialCreationNavEvent.ForceSignOut -> {
                viewModel.onSignOut(userId = destination.userId)
            }

            is PasskeyCredentialCreationNavEvent.SendResponse -> {
                onProceedCreationRequest(registrationResponseJson = destination.response)
            }

            PasskeyCredentialCreationNavEvent.Upgrade -> when (state.upgradeAction) {
                UpgradeAction.AdminWeb -> BrowserUtils.openWebsite(
                    context = context,
                    website = PROTON_ADMIN_UPGRADE_URL
                )

                UpgradeAction.ContactAdmin -> viewModel.onContactAdmin()

                UpgradeAction.None, UpgradeAction.InApp -> if (state.canShowWarningReloadApp) {
                    onShowWarningReloadAppDialog()
                } else {
                    openUpgradeWebsite(context)
                }
            }
        }
    }

    private fun openUpgradeWebsite(context: Context) {
        BrowserUtils.openWebsite(
            context = context,
            website = appConfig.flavor.upgradeUrl()
        )
    }

    private fun extractCreationCallerContext(): CreationCallerContext? {
        val providerCreateCredentialRequest =
            providerRequest ?: run {
                PassLogger.w(TAG, "Passkey creation request does not contain ProviderCreateCredentialRequest")
                return null
            }

        val createPublicKeyCredentialRequest =
            providerCreateCredentialRequest.callingRequest as? CreatePublicKeyCredentialRequest ?: run {
                PassLogger.w(TAG, "Passkey creation request is not a CreatePublicKeyCredentialRequest")
                return null
            }

        return CreationCallerContext(
            callingAppInfo = providerCreateCredentialRequest.callingAppInfo,
            requestJson = createPublicKeyCredentialRequest.requestJson
        )
    }

    private suspend fun getPasskeyCredentialCreationRequest(): PasskeyCredentialCreationRequest? {
        val (callingAppInfo, requestJson) = extractCreationCallerContext() ?: return null

        val requestOrigin = passkeyActivityOriginResolver.resolve(
            callingAppInfo = callingAppInfo,
            requestJson = requestJson,
            isCreateRequest = true
        ) ?: run {
            PassLogger.w(TAG, "Passkey creation request: origin validation failed")
            viewModel.onOperationFinished(PasskeyOperationOutcome.OriginRejected, PasskeyLastStage.Origin)
            toastManager.showToast(R.string.passkey_credential_creation_toast_origin_validation_failed)
            return null
        }

        return runCatching { parseCreatePasskeyRequest(request = requestJson) }
            .fold(
                onSuccess = { createPasskeyRequestData ->
                    PassLogger.i(TAG, "Passkey creation request parsed, showing item selection")
                    PasskeyCredentialCreationRequest(
                        data = createPasskeyRequestData,
                        requestJson = requestJson,
                        requestOrigin = requestOrigin
                    )
                },
                onFailure = { error ->
                    PassLogger.w(TAG, "Error parsing Passkey credential creation request")
                    PassLogger.w(TAG, "Parse failure type=${error::class.java.simpleName}")
                    null
                }
            )
    }

    private data class CreationCallerContext(val callingAppInfo: CallingAppInfo, val requestJson: String)

    private fun onCancelCreationRequest() {
        PassLogger.i(TAG, "Passkey creation cancelled or closed")
        viewModel.onUserCancelled()

        setResult(RESULT_CANCELED)

        finish()
    }

    private fun onProceedCreationRequest(registrationResponseJson: String) {
        PassLogger.i(TAG, "Sending passkey creation response to the system")
        CreatePublicKeyCredentialResponse(registrationResponseJson = registrationResponseJson)
            .also {
                viewModel.onResponseSent()
            }
            .also { createCredentialResponse ->
                val responseIntent = Intent()

                PendingIntentHandler.setCreateCredentialResponse(
                    intent = responseIntent,
                    response = createCredentialResponse
                )

                setResult(RESULT_OK, responseIntent)

                finish()
            }
    }

    internal companion object {

        private const val TAG = "PasskeyCredentialCreationActivity"

    }

}
