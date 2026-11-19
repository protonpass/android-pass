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

package proton.android.pass.features.credentials.passkeys.selection.ui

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
import androidx.credentials.GetCredentialResponse
import androidx.credentials.GetPublicKeyCredentialOption
import androidx.credentials.PublicKeyCredential
import androidx.credentials.provider.BeginGetPublicKeyCredentialOption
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
import proton.android.pass.domain.ItemId
import proton.android.pass.domain.PasskeyId
import proton.android.pass.domain.PasskeyItem
import proton.android.pass.domain.ShareId
import proton.android.pass.domain.UserId
import proton.android.pass.features.credentials.R
import proton.android.pass.features.credentials.passkeys.selection.navigation.PasskeyCredentialSelectionNavEvent
import proton.android.pass.features.credentials.passkeys.selection.presentation.PasskeyCredentialSelectionEvent
import proton.android.pass.features.credentials.passkeys.selection.presentation.PasskeyCredentialSelectionRequest
import proton.android.pass.features.credentials.passkeys.selection.presentation.PasskeyCredentialSelectionState
import proton.android.pass.features.credentials.passkeys.selection.presentation.PasskeyCredentialSelectionViewModel
import proton.android.pass.features.credentials.shared.passkeys.domain.PasskeyRequestType
import proton.android.pass.features.credentials.shared.passkeys.events.PasskeyEntryRoute
import proton.android.pass.features.credentials.shared.passkeys.events.PasskeyLastStage
import proton.android.pass.features.credentials.shared.passkeys.events.PasskeyOperation
import proton.android.pass.features.credentials.shared.passkeys.events.PasskeyOperationOutcome
import proton.android.pass.features.credentials.shared.passkeys.search.PasskeyActivityOriginResolver
import proton.android.pass.log.api.PassLogger
import proton.android.pass.notifications.api.SnackbarDispatcher
import proton.android.pass.notifications.api.ToastManager
import javax.inject.Inject

@[AndroidEntryPoint RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)]
internal class PasskeyCredentialSelectionActivity : FragmentActivity() {

    @Inject
    internal lateinit var snackbarDispatcher: SnackbarDispatcher

    @Inject
    internal lateinit var passkeyActivityOriginResolver: PasskeyActivityOriginResolver

    @Inject
    internal lateinit var toastManager: ToastManager

    @Inject
    internal lateinit var appConfig: AppConfig

    private val viewModel: PasskeyCredentialSelectionViewModel by viewModels()

    private val frameworkBeginRequest by lazy { PendingIntentHandler.retrieveBeginGetCredentialRequest(intent) }
    private val frameworkGetRequest by lazy { PendingIntentHandler.retrieveProviderGetCredentialRequest(intent) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PassLogger.i(TAG, "onCreate invoked")

        startPasskeyOperationMetrics()

        lifecycleScope.launch {
            val request = getPasskeySelectionRequest()
            if (request == null) {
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
                        PasskeyCredentialSelectionState.NotReady -> Unit
                        PasskeyCredentialSelectionState.Close -> onCancelAuthRequest()
                        is PasskeyCredentialSelectionState.Ready -> setContent(state)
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

    private fun startPasskeyOperationMetrics() {
        when (intent.extras?.getString(EXTRAS_REQUEST_TYPE_KEY)) {
            PasskeyRequestType.SelectPasskey.name -> {
                viewModel.onOperationStarted(
                    PasskeyOperation.Select,
                    PasskeyEntryRoute.Picker,
                    frameworkBeginRequest?.callingAppInfo?.packageName,
                    frameworkBeginRequest?.callingAppInfo?.isOriginPopulated()
                )
            }

            PasskeyRequestType.UsePasskey.name -> {
                viewModel.onOperationStarted(
                    PasskeyOperation.Use,
                    PasskeyEntryRoute.DirectEntry,
                    frameworkGetRequest?.callingAppInfo?.packageName,
                    frameworkGetRequest?.callingAppInfo?.isOriginPopulated()
                )
            }

            else -> Unit
        }
    }

    private fun setContent(state: PasskeyCredentialSelectionState.Ready) {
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
                PasskeyCredentialSelectionScreen(
                    state = state,
                    onNavigate = { destination ->
                        onSelectionNavigate(
                            destination = destination,
                            state = state,
                            context = context,
                            onShowWarningReloadAppDialog = { showWarningReloadAppDialog = true }
                        )
                    },
                    onEvent = { event -> onSelectionEvent(event = event, state = state) }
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

    private fun onSelectionNavigate(
        destination: PasskeyCredentialSelectionNavEvent,
        state: PasskeyCredentialSelectionState.Ready,
        context: Context,
        onShowWarningReloadAppDialog: () -> Unit
    ) {
        when (destination) {
            PasskeyCredentialSelectionNavEvent.Cancel -> onCancelAuthRequest()
            is PasskeyCredentialSelectionNavEvent.ForceSignOut -> viewModel.onSignOut(destination.userId)
            is PasskeyCredentialSelectionNavEvent.SendResponse -> onProceedAuthRequest(destination.response)
            PasskeyCredentialSelectionNavEvent.Upgrade -> when (state.upgradeAction) {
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

    private fun onSelectionEvent(event: PasskeyCredentialSelectionEvent, state: PasskeyCredentialSelectionState.Ready) {
        when (event) {
            PasskeyCredentialSelectionEvent.OnAuthPerformed -> {
                viewModel.onAuthPerformed(request = state.request)
            }

            is PasskeyCredentialSelectionEvent.OnItemSelected -> {
                viewModel.onItemSelected(
                    itemUiModel = event.itemUiModel,
                    origin = state.request.requestOrigin,
                    request = state.request.requestJson,
                    clientDataHash = state.request.clientDataHash
                )
            }

            is PasskeyCredentialSelectionEvent.OnPasskeySelected -> {
                viewModel.onPasskeySelected(
                    passkey = event.passkey,
                    origin = state.request.requestOrigin,
                    request = state.request.requestJson,
                    clientDataHash = state.request.clientDataHash
                )
            }

            PasskeyCredentialSelectionEvent.OnSelectScreenShown -> {
                viewModel.onScreenShown()
            }

            is PasskeyCredentialSelectionEvent.OnEventConsumed -> {
                viewModel.onConsumeEvent(event = event.event)
            }
        }
    }

    private suspend fun getPasskeySelectionRequest(): PasskeyCredentialSelectionRequest? =
        intent.extras?.let { extrasBundle ->
            when (extrasBundle.getString(EXTRAS_REQUEST_TYPE_KEY)) {
                PasskeyRequestType.SelectPasskey.name -> createPasskeySelectRequest()
                PasskeyRequestType.UsePasskey.name -> createPasskeyUseRequest(extrasBundle)
                else -> {
                    PassLogger.w(TAG, "Unknown passkey selection request type")
                    return null
                }
            }
        }

    @Suppress("ReturnCount")
    private suspend fun createPasskeySelectRequest(): PasskeyCredentialSelectionRequest? {
        val beginRequest = frameworkBeginRequest
            ?: run {
                PassLogger.w(TAG, "Passkey selection request does not contain BeginGetCredentialRequest")
                return null
            }

        val callingAppInfo = beginRequest.callingAppInfo ?: run {
            PassLogger.w(TAG, "Passkey selection request does not contain callingAppInfo")
            return null
        }

        val options = beginRequest
            .beginGetCredentialOptions
            .firstOrNull { it is BeginGetPublicKeyCredentialOption }
            ?.let { it as BeginGetPublicKeyCredentialOption }
            ?: run {
                PassLogger.w(
                    TAG,
                    "Passkey selection request does not contain BeginGetPublicKeyCredentialOption"
                )
                return null
            }

        val requestOrigin = passkeyActivityOriginResolver.resolve(
            callingAppInfo = callingAppInfo,
            requestJson = options.requestJson
        ) ?: run {
            PassLogger.w(TAG, "Passkey selection request: origin validation failed")
            viewModel.onOperationFinished(PasskeyOperationOutcome.OriginRejected, PasskeyLastStage.Origin)
            toastManager.showToast(R.string.passkey_credential_selection_toast_origin_validation_failed)
            return null
        }

        return PasskeyCredentialSelectionRequest.Select(
            requestJson = options.requestJson,
            requestOrigin = requestOrigin,
            clientDataHash = options.clientDataHash
        )
    }

    @Suppress("ReturnCount")
    private suspend fun createPasskeyUseRequest(extrasBundle: Bundle): PasskeyCredentialSelectionRequest? {
        val providerRequest = frameworkGetRequest
            ?: run {
                PassLogger.w(TAG, "Passkey usage request does not contain ProviderGetCredentialRequest")
                return null
            }

        val options = providerRequest
            .credentialOptions
            .firstOrNull { it is GetPublicKeyCredentialOption }
            ?.let { it as GetPublicKeyCredentialOption }
            ?: run {
                PassLogger.w(
                    TAG,
                    "Passkey usage request does not contain GetPublicKeyCredentialOption"
                )
                return null
            }

        val requestOrigin = passkeyActivityOriginResolver.resolve(
            callingAppInfo = providerRequest.callingAppInfo,
            requestJson = options.requestJson
        ) ?: run {
            PassLogger.w(TAG, "Passkey usage request: origin validation failed")
            viewModel.onOperationFinished(PasskeyOperationOutcome.OriginRejected, PasskeyLastStage.Origin)
            toastManager.showToast(R.string.passkey_credential_usage_toast_origin_validation_failed)
            return null
        }

        val userId = extrasBundle.getString(EXTRAS_USER_ID)?.let(::UserId) ?: run {
            PassLogger.w(TAG, "Passkey usage request does not contain UserId")
            return null
        }

        val shareId = extrasBundle.getString(EXTRAS_SHARE_ID)?.let(::ShareId) ?: run {
            PassLogger.w(TAG, "Passkey usage request does not contain ShareId")
            return null
        }

        val itemId = extrasBundle.getString(EXTRAS_ITEM_ID)?.let(::ItemId) ?: run {
            PassLogger.w(TAG, "Passkey usage request does not contain ItemId")
            return null
        }

        val passKeyId = extrasBundle.getString(EXTRAS_PASSKEY_ID)?.let(::PasskeyId) ?: run {
            PassLogger.w(TAG, "Passkey usage request does not contain PasskeyId")
            return null
        }

        return PasskeyCredentialSelectionRequest.Use(
            requestJson = options.requestJson,
            requestOrigin = requestOrigin,
            clientDataHash = options.clientDataHash,
            userId = userId,
            shareId = shareId,
            itemId = itemId,
            passkeyId = passKeyId
        )
    }

    private fun onCancelAuthRequest() {
        viewModel.onUserCancelled()

        setResult(RESULT_CANCELED)

        finish()
    }

    private fun onProceedAuthRequest(authResponseJson: String) {
        PublicKeyCredential(authenticationResponseJson = authResponseJson)
            .let(::GetCredentialResponse)
            .also { getCredentialResponse ->
                val responseIntent = Intent()

                PendingIntentHandler.setGetCredentialResponse(
                    intent = responseIntent,
                    response = getCredentialResponse
                )

                viewModel.onResultHandedToFramework()

                setResult(RESULT_OK, responseIntent)

                finish()
            }
    }

    internal companion object {

        private const val TAG = "PasskeyCredentialSelectionActivity"

        private const val EXTRAS_REQUEST_TYPE_KEY = "REQUEST_TYPE"
        private const val EXTRAS_USER_ID = "USER_ID"
        private const val EXTRAS_SHARE_ID = "SHARE_ID"
        private const val EXTRAS_ITEM_ID = "ITEM_ID_ID"
        private const val EXTRAS_PASSKEY_ID = "PASSKEY_ID"

        internal fun createPasskeyCredentialIntent(context: Context, passkeyItem: PasskeyItem): Intent = Intent(
            context,
            PasskeyCredentialSelectionActivity::class.java
        ).apply {
            setPackage(context.packageName)

            putExtra(EXTRAS_REQUEST_TYPE_KEY, PasskeyRequestType.UsePasskey.name)
            putExtra(EXTRAS_USER_ID, passkeyItem.userId.id)
            putExtra(EXTRAS_SHARE_ID, passkeyItem.shareId.id)
            putExtra(EXTRAS_ITEM_ID, passkeyItem.itemId.id)
            putExtra(EXTRAS_PASSKEY_ID, passkeyItem.passkey.id.value)
        }

        internal fun createPasskeyCredentialIntent(context: Context): Intent = Intent(
            context,
            PasskeyCredentialSelectionActivity::class.java
        ).apply {
            setPackage(context.packageName)

            putExtra(EXTRAS_REQUEST_TYPE_KEY, PasskeyRequestType.SelectPasskey.name)
        }

    }

}
