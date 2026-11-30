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

package proton.android.pass.autofill

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeout
import proton.android.pass.autofill.api.AutofillStatus
import proton.android.pass.autofill.api.AutofillSupportedStatus
import proton.android.pass.autofill.api.AutofillSupportedStatus.Supported
import proton.android.pass.autofill.api.AutofillSupportedStatus.Unsupported
import proton.android.pass.log.api.PassLogger
import kotlin.time.Duration

internal interface AutofillPlatform {
    val isAutofillSupported: Boolean
    val isEnabled: Boolean
    suspend fun hasEnabledAutofillServices(): Boolean
}

internal fun autofillStatusFlow(platform: AutofillPlatform?, updateTime: Duration): Flow<AutofillSupportedStatus> =
    flow {
        when {
            platform == null -> {
                PassLogger.d(TAG, "AutofillManager is null")
                emit(Unsupported)
            }

            !platform.isAutofillSupported -> {
                PassLogger.d(TAG, "Autofill is not supported")
                emit(Unsupported)
            }

            else -> while (currentCoroutineContext().isActive) {
                val status = runCatching {
                    withTimeout(updateTime.inWholeMilliseconds) {
                        if (platform.hasEnabledAutofillServices()) {
                            Supported(AutofillStatus.EnabledByOurService)
                        } else if (platform.isEnabled) {
                            Supported(AutofillStatus.EnabledByOtherService)
                        } else {
                            Supported(AutofillStatus.Disabled)
                        }
                    }
                }.getOrElse {
                    PassLogger.d(TAG, it, "Exception while retrieving hasEnabledAutofillServices")
                    Unsupported
                }
                emit(status)
                delay(updateTime.inWholeMilliseconds)
            }
        }
    }

private const val TAG = "AutofillStatusFlow"
