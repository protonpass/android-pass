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

package proton.android.pass.features.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.Checkbox
import androidx.compose.material.CheckboxDefaults
import androidx.compose.material.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import me.proton.core.compose.component.ProtonDialogTitle
import proton.android.pass.commonui.api.PassTheme
import proton.android.pass.commonui.api.Spacing
import proton.android.pass.commonui.api.ThemePreviewProvider
import proton.android.pass.composecomponents.impl.dialogs.DialogCancelConfirmSection
import proton.android.pass.composecomponents.impl.text.Text

@Composable
internal fun NotificationPermissionDialogContent(
    dontAskAgain: Boolean,
    onDontAskAgainChange: (Boolean) -> Unit,
    onDiscard: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(
            horizontal = Spacing.mediumLarge,
            vertical = Spacing.medium
        ),
        verticalArrangement = Arrangement.spacedBy(Spacing.mediumSmall)
    ) {
        ProtonDialogTitle(
            title = stringResource(R.string.notification_permission_dialog_title)
        )

        Text.Body1Regular(
            text = stringResource(R.string.notification_permission_dialog_message)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onDontAskAgainChange(!dontAskAgain) },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                colors = CheckboxDefaults.colors(
                    checkedColor = PassTheme.colors.interactionNormMajor1,
                    checkmarkColor = PassTheme.colors.textInvert
                ),
                checked = dontAskAgain,
                onCheckedChange = onDontAskAgainChange
            )
            Text.Body1Regular(
                text = stringResource(R.string.notification_permission_dialog_dont_ask_again)
            )
        }

        DialogCancelConfirmSection(
            color = PassTheme.colors.interactionNormMajor2,
            cancelText = stringResource(R.string.notification_permission_dialog_cancel),
            confirmText = stringResource(R.string.notification_permission_dialog_open_settings),
            onDismiss = onDiscard,
            onConfirm = onOpenSettings
        )
    }
}

@Preview
@Composable
internal fun NotificationPermissionDialogPreview(@PreviewParameter(ThemePreviewProvider::class) isDark: Boolean) {
    PassTheme(isDark = isDark) {
        Surface {
            NotificationPermissionDialogContent(
                dontAskAgain = true,
                onDontAskAgainChange = {},
                onDiscard = {},
                onOpenSettings = {}
            )
        }
    }
}
