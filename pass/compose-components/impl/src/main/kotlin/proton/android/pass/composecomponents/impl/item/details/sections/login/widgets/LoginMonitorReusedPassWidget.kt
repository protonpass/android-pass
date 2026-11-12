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

package proton.android.pass.composecomponents.impl.item.details.sections.login.widgets

import me.proton.core.presentation.R as CoreR
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.Clock
import proton.android.pass.common.api.ellipsize
import proton.android.pass.commonui.api.PassTheme
import proton.android.pass.commonui.api.Spacing
import proton.android.pass.commonui.api.ThemePreviewProvider
import proton.android.pass.commonuimodels.api.ItemUiModel
import proton.android.pass.commonuimodels.api.items.LoginMonitorState
import proton.android.pass.composecomponents.impl.R
import proton.android.pass.composecomponents.impl.container.roundedContainer
import proton.android.pass.composecomponents.impl.item.details.PassItemDetailsUiEvent
import proton.android.pass.composecomponents.impl.item.icon.LoginIcon
import proton.android.pass.composecomponents.impl.text.Text
import proton.android.pass.domain.HiddenState
import proton.android.pass.domain.ItemContents
import proton.android.pass.domain.ItemId
import proton.android.pass.domain.ShareId
import proton.android.pass.domain.ShareType
import proton.android.pass.domain.UserId
import proton.android.pass.domain.iconWebsites

private const val REUSED_LOGIN_ITEM_ICON_SIZE = 16
private const val REUSED_LOGIN_ITEM_TITLE_MAX_LENGTH = 20

@Composable
internal fun LoginMonitorReusedPassWidget(
    modifier: Modifier = Modifier,
    reusedPasswordDisplayMode: LoginMonitorState.ReusedPasswordDisplayMode,
    reusedPasswordCount: Int,
    reusedPasswordItems: ImmutableList<ItemUiModel>,
    canLoadExternalImages: Boolean,
    onEvent: (PassItemDetailsUiEvent) -> Unit,
    isRestoreMode: Boolean = false,
    isPending: Boolean = false,
    canEdit: Boolean = true,
    onToggleExclude: () -> Unit
) {
    LoginMonitorWidget(
        modifier = modifier,
        title = stringResource(id = R.string.login_item_monitor_label_reused),
        iconResId = CoreR.drawable.ic_proton_key,
        titleColor = PassTheme.colors.noteInteractionNormMajor2,
        subtitle = pluralStringResource(
            id = R.plurals.login_item_monitor_widget_reused_pass_title,
            count = reusedPasswordCount,
            reusedPasswordCount
        ),
        subtitleColor = PassTheme.colors.textNorm,
        trailingAction = if (canEdit) {
            {
                MonitorCheckActionButton(
                    modifier = Modifier.align(Alignment.Top),
                    isRestoreMode = isRestoreMode,
                    isPending = isPending,
                    onClick = onToggleExclude
                )
            }
        } else null,
        additionalContent = {
            when (reusedPasswordDisplayMode) {
                LoginMonitorState.ReusedPasswordDisplayMode.Compact -> {
                    Text.CaptionMedium(
                        modifier = Modifier
                            .roundedContainer(
                                backgroundColor = PassTheme.colors.noteInteractionNormMinor1,
                                borderColor = PassTheme.colors.noteInteractionNormMinor1
                            )
                            .clickable { onEvent(PassItemDetailsUiEvent.OnShowReusedPasswords) }
                            .padding(
                                vertical = Spacing.small,
                                horizontal = Spacing.medium
                            ),
                        text = stringResource(id = R.string.action_see_all),
                        color = PassTheme.colors.noteInteractionNormMajor2
                    )
                }

                LoginMonitorState.ReusedPasswordDisplayMode.Expanded -> {
                    ReusedPasswordCarousel(
                        reusedPasswordItems = reusedPasswordItems,
                        canLoadExternalImages = canLoadExternalImages,
                        onEvent = onEvent
                    )
                }
            }
        }
    )
}

@Composable
private fun ReusedPasswordCarousel(
    modifier: Modifier = Modifier,
    reusedPasswordItems: ImmutableList<ItemUiModel>,
    canLoadExternalImages: Boolean,
    onEvent: (PassItemDetailsUiEvent) -> Unit
) {
    if (reusedPasswordItems.isNotEmpty()) {
        LazyRow(
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(space = Spacing.small)
        ) {
            items(
                items = reusedPasswordItems,
                key = { it.key }
            ) { reusedPasswordItem ->
                ReusedPasswordCarouselItem(
                    item = reusedPasswordItem,
                    canLoadExternalImages = canLoadExternalImages,
                    onClick = {
                        onEvent(
                            PassItemDetailsUiEvent.OnReusedPasswordItemClick(
                                shareId = reusedPasswordItem.shareId,
                                itemId = reusedPasswordItem.id
                            )
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun ReusedPasswordCarouselItem(
    modifier: Modifier = Modifier,
    item: ItemUiModel,
    canLoadExternalImages: Boolean,
    onClick: () -> Unit
) = with(item.contents as ItemContents.Login) {
    Row(
        modifier = modifier
            .roundedContainer(
                backgroundColor = PassTheme.colors.backgroundMedium,
                borderColor = Color.Transparent
            )
            .clickable(onClick = onClick)
            .padding(Spacing.small),
        horizontalArrangement = Arrangement.spacedBy(Spacing.small),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LoginIcon(
            modifier = Modifier.size(REUSED_LOGIN_ITEM_ICON_SIZE.dp),
            text = title,
            shape = PassTheme.shapes.squircleSmallShape,
            canLoadExternalImages = canLoadExternalImages,
            size = REUSED_LOGIN_ITEM_ICON_SIZE,
            favIconPadding = 2.dp,
            websites = iconWebsites,
            packageName = packageInfoSet.firstOrNull()?.packageName?.value,
            backgroundColor = PassTheme.colors.loginInteractionNormMinor2
        )

        Text.CaptionRegular(
            text = item.contents.title.ellipsize(REUSED_LOGIN_ITEM_TITLE_MAX_LENGTH)
        )
    }
}

@[Preview Composable Suppress("FunctionMaxLength")]
internal fun LoginMonitorReusedPassWCPreview(@PreviewParameter(ThemePreviewProvider::class) isDark: Boolean) {
    PassTheme(isDark = isDark) {
        Surface {
            LoginMonitorReusedPassWidget(
                reusedPasswordDisplayMode = LoginMonitorState.ReusedPasswordDisplayMode.Compact,
                reusedPasswordCount = 8,
                reusedPasswordItems = persistentListOf(),
                canLoadExternalImages = false,
                onEvent = {},
                onToggleExclude = {}
            )
        }
    }
}

@[Preview Composable Suppress("FunctionMaxLength")]
internal fun LoginMonitorReusedPassWEPreview(@PreviewParameter(ThemePreviewProvider::class) isDark: Boolean) {
    PassTheme(isDark = isDark) {
        Surface {
            LoginMonitorReusedPassWidget(
                reusedPasswordDisplayMode = LoginMonitorState.ReusedPasswordDisplayMode.Expanded,
                reusedPasswordCount = 1,
                reusedPasswordItems = persistentListOf(
                    ItemUiModel(
                        id = ItemId("123"),
                        userId = UserId("user-id"),
                        shareId = ShareId("345"),
                        contents = ItemContents.Login(
                            title = "Proton",
                            note = "",
                            itemEmail = "",
                            itemUsername = "",
                            password = HiddenState.Concealed(""),
                            urls = emptyList(),
                            packageInfoSet = emptySet(),
                            primaryTotp = HiddenState.Concealed(""),
                            customFields = emptyList(),
                            passkeys = emptyList(),
                            autofillUrls = emptyList()
                        ),
                        state = 0,
                        createTime = Clock.System.now(),
                        modificationTime = Clock.System.now(),
                        lastAutofillTime = Clock.System.now(),
                        isPinned = false,
                        pinTime = Clock.System.now(),
                        revision = 1,
                        shareCount = 0,
                        shareType = ShareType.Vault
                    )
                ),
                canLoadExternalImages = false,
                onEvent = {},
                onToggleExclude = {}
            )
        }
    }
}
