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

package proton.android.pass.telemetry.impl

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import proton.android.pass.log.api.PassLogger
import proton.android.pass.telemetry.api.AppInstallInfoProvider
import javax.inject.Inject
import kotlin.math.abs
import kotlin.time.Duration.Companion.seconds

class AppInstallInfoProviderImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : AppInstallInfoProvider {

    override fun isFreshInstall(): Boolean? = runCatching {
        val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
        isFreshInstall(packageInfo.firstInstallTime, packageInfo.lastUpdateTime)
    }.getOrElse {
        PassLogger.w(TAG, "Error reading package install times")
        PassLogger.w(TAG, it)
        null
    }

    private companion object {
        private const val TAG = "AppInstallInfoProviderImpl"
    }
}

internal val FRESH_INSTALL_TOLERANCE_MS = 5.seconds.inWholeMilliseconds

internal fun isFreshInstall(firstInstallTimeMs: Long, lastUpdateTimeMs: Long): Boolean =
    abs(lastUpdateTimeMs - firstInstallTimeMs) <= FRESH_INSTALL_TOLERANCE_MS
