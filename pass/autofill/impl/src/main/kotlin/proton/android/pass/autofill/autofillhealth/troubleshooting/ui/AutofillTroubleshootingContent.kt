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

package proton.android.pass.autofill.autofillhealth.troubleshooting.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Scaffold
import androidx.compose.material.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import proton.android.pass.autofill.autofillhealth.troubleshooting.data.BatteryUsage
import proton.android.pass.autofill.autofillhealth.troubleshooting.data.BrowserAutofillCoverage
import proton.android.pass.autofill.autofillhealth.troubleshooting.data.BrowserInfo
import proton.android.pass.autofill.autofillhealth.troubleshooting.presentation.AutofillHealthVerdict
import proton.android.pass.autofill.autofillhealth.troubleshooting.presentation.AutofillHealthVerdictResolver
import proton.android.pass.autofill.autofillhealth.troubleshooting.presentation.AutofillServiceStatus
import proton.android.pass.autofill.autofillhealth.troubleshooting.presentation.AutofillTroubleshootingState
import proton.android.pass.autofill.autofillhealth.troubleshooting.presentation.batteryNeedsAttention
import proton.android.pass.autofill.autofillhealth.troubleshooting.ui.composables.AutofillServiceSection
import proton.android.pass.autofill.autofillhealth.troubleshooting.ui.composables.BatteryUsageSection
import proton.android.pass.autofill.autofillhealth.troubleshooting.ui.composables.BrowsersSection
import proton.android.pass.autofill.autofillhealth.troubleshooting.ui.composables.HealthVerdictRow
import proton.android.pass.autofill.autofillhealth.troubleshooting.ui.composables.InlineSuggestionsRow
import proton.android.pass.autofill.autofillhealth.troubleshooting.ui.composables.TroubleshootingCard
import proton.android.pass.autofill.service.R
import proton.android.pass.commonui.api.PassTheme
import proton.android.pass.commonui.api.Spacing
import proton.android.pass.commonui.api.ThemePairPreviewProvider
import proton.android.pass.composecomponents.impl.buttons.PassCircleButton
import proton.android.pass.composecomponents.impl.text.Text
import proton.android.pass.composecomponents.impl.topbar.PassExtendedTopBar

@Composable
internal fun AutofillTroubleshootingContent(
    state: AutofillTroubleshootingState,
    onEvent: (AutofillTroubleshootingUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val isServiceEnabled = state.serviceStatus == AutofillServiceStatus.EnabledByOurService

    Scaffold(
        modifier = modifier.systemBarsPadding(),
        topBar = {
            PassExtendedTopBar(
                title = stringResource(R.string.autofill_troubleshooting_title),
                onUpClick = { onEvent(AutofillTroubleshootingUiEvent.OnBack) }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.medium)
                    .padding(bottom = Spacing.medium),
                verticalArrangement = Arrangement.spacedBy(Spacing.medium)
            ) {
                Text.Body3Weak(stringResource(R.string.autofill_troubleshooting_subtitle))

                val verdict = AutofillHealthVerdictResolver.resolve(state)
                val showVerdict = verdict == AutofillHealthVerdict.AllGood ||
                    verdict == AutofillHealthVerdict.NeedsAttention
                val showService = state.serviceStatus != AutofillServiceStatus.Loading
                val showBrowsers = isServiceEnabled && state.installedBrowsers.isNotEmpty()
                val showInlineInfo = isServiceEnabled &&
                    state.supportsInlineSuggestions &&
                    !state.isInlineSuggestionsEnabled

                if (showVerdict) {
                    TroubleshootingCard {
                        HealthVerdictRow(verdict = verdict)
                    }
                }

                if (showService) {
                    TroubleshootingCard {
                        AutofillServiceSection(
                            status = state.serviceStatus,
                            onEnableClick = { onEvent(AutofillTroubleshootingUiEvent.OnEnableAutofill) },
                            conflictingServiceLabel = state.conflictingServiceLabel
                        )
                    }
                }

                state.batteryUsage?.takeIf { isServiceEnabled }?.let { batteryUsage ->
                    TroubleshootingCard {
                        BatteryUsageSection(
                            batteryUsage = batteryUsage,
                            needsAttention = batteryNeedsAttention(batteryUsage, state.isBatterySaverOn),
                            onOpenSettingsClick = { onEvent(AutofillTroubleshootingUiEvent.OnOpenBatterySettings) }
                        )
                    }
                }

                if (showBrowsers) {
                    BrowsersSection(
                        browsers = state.installedBrowsers,
                        onOpenBrowser = { browser ->
                            onEvent(AutofillTroubleshootingUiEvent.OnOpenBrowser(browser))
                        }
                    )
                }

                if (showInlineInfo) {
                    TroubleshootingCard {
                        InlineSuggestionsRow()
                    }
                }
            }

            if (isServiceEnabled) {
                Column(
                    modifier = Modifier
                        .padding(horizontal = Spacing.medium)
                        .padding(top = Spacing.medium, bottom = Spacing.large),
                    verticalArrangement = Arrangement.spacedBy(Spacing.medium)
                ) {
                    PassCircleButton(
                        text = stringResource(R.string.autofill_troubleshooting_share_diagnostics),
                        backgroundColor = PassTheme.colors.interactionNormMinor1,
                        textColor = PassTheme.colors.interactionNormMajor2,
                        onClick = { onEvent(AutofillTroubleshootingUiEvent.OnShareDiagnostics) }
                    )

                    PassCircleButton(
                        text = stringResource(R.string.autofill_troubleshooting_open_diagnostics),
                        backgroundColor = PassTheme.colors.backgroundStrong,
                        textColor = PassTheme.colors.textNorm,
                        onClick = { onEvent(AutofillTroubleshootingUiEvent.OnOpenDiagnostics) }
                    )
                }
            }
        }
    }
}

private val previewBrowsers = listOf(
    BrowserInfo(
        packageName = "com.android.chrome",
        label = "Chrome",
        coverage = BrowserAutofillCoverage.NeedsSetup,
        canOpenAutofillSettings = true
    ),
    BrowserInfo(
        packageName = "com.brave.browser",
        label = "Brave",
        coverage = BrowserAutofillCoverage.Ready,
        canOpenAutofillSettings = true
    ),
    BrowserInfo(
        packageName = "org.mozilla.firefox",
        label = "Firefox",
        coverage = BrowserAutofillCoverage.NeedsSetup
    )
)

internal class AutofillTroubleshootingPreviewProvider :
    PreviewParameterProvider<AutofillTroubleshootingState> {

    private val enabled = AutofillTroubleshootingState(
        serviceStatus = AutofillServiceStatus.EnabledByOurService,
        installedBrowsers = previewBrowsers,
        supportsInlineSuggestions = true,
        isInlineSuggestionsEnabled = false,
        batteryUsage = BatteryUsage.Optimized,
        isBatterySaverOn = true
    )

    private val enabledBatterySaverOff = enabled.copy(isBatterySaverOn = false)

    private val notEnabled = AutofillTroubleshootingState(
        serviceStatus = AutofillServiceStatus.NotDefault,
        installedBrowsers = previewBrowsers,
        supportsInlineSuggestions = true,
        isInlineSuggestionsEnabled = false,
        conflictingServiceLabel = "Google"
    )

    override val values: Sequence<AutofillTroubleshootingState> =
        sequenceOf(enabled, enabledBatterySaverOff, notEnabled)
}

internal class ThemedAutofillTroubleshootingPreviewProvider :
    ThemePairPreviewProvider<AutofillTroubleshootingState>(AutofillTroubleshootingPreviewProvider())

@Preview
@Composable
internal fun AutofillTroubleshootingContentPreview(
    @PreviewParameter(ThemedAutofillTroubleshootingPreviewProvider::class)
    input: Pair<Boolean, AutofillTroubleshootingState>
) {
    PassTheme(isDark = input.first) {
        Surface {
            AutofillTroubleshootingContent(state = input.second, onEvent = {})
        }
    }
}
