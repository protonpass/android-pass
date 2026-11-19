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

package proton.android.pass.features.attachments.storagefull.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.jetbrains.annotations.VisibleForTesting
import proton.android.pass.appconfig.api.PROTON_ADMIN_UPGRADE_URL
import proton.android.pass.commonui.api.BrowserUtils.openWebsite
import proton.android.pass.commonui.api.bottomSheet
import proton.android.pass.features.attachments.storagefull.navigation.StorageFullNavigation
import proton.android.pass.features.attachments.storagefull.presentation.StorageFullClickAction
import proton.android.pass.features.attachments.storagefull.presentation.StorageFullState
import proton.android.pass.features.attachments.storagefull.presentation.StorageFullViewmodel
import proton.android.pass.features.attachments.storagefull.presentation.clickAction

@Composable
fun StorageFullBottomsheet(
    modifier: Modifier = Modifier,
    viewmodel: StorageFullViewmodel = hiltViewModel(),
    onNavigate: (StorageFullNavigation) -> Unit
) {
    val state by viewmodel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    StorageFullContent(
        modifier = modifier.bottomSheet(),
        state = state,
        onClick = {
            when (state) {
                StorageFullState.Loading -> {
                    // can not exist
                    openWebsite(context, UPGRADE_OVER_QUOTA)
                }
                is StorageFullState.Success -> {
                    when ((state as StorageFullState.Success).clickAction()) {
                        StorageFullClickAction.None -> Unit
                        StorageFullClickAction.InAppUpgrade -> onNavigate(StorageFullNavigation.Upgrade)
                        StorageFullClickAction.AdminWeb -> openWebsite(context, PROTON_ADMIN_UPGRADE_URL)
                        StorageFullClickAction.ConsumerWeb -> openWebsite(context, UPGRADE_OVER_QUOTA)
                    }
                }
            }
        }
    )
}

@VisibleForTesting
const val UPGRADE_OVER_QUOTA = "https://account.proton.me/pass/dashboard"
