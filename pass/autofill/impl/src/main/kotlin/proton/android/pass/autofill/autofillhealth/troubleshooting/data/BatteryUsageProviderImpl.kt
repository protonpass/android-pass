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

package proton.android.pass.autofill.autofillhealth.troubleshooting.data

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class BatteryUsageProviderImpl @Inject constructor(
    @param:ApplicationContext private val context: Context
) : BatteryUsageProvider {

    override fun getBatteryUsage(): BatteryUsage? {
        val powerManager = context.getSystemService(PowerManager::class.java) ?: return null
        val isUnrestricted = runCatching {
            powerManager.isIgnoringBatteryOptimizations(context.packageName)
        }.getOrNull() ?: return null
        if (isUnrestricted) return BatteryUsage.Unrestricted

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return BatteryUsage.Optimized
        val activityManager = context.getSystemService(ActivityManager::class.java) ?: return null
        val isRestricted = runCatching { activityManager.isBackgroundRestricted }.getOrNull() ?: return null
        return if (isRestricted) BatteryUsage.Restricted else BatteryUsage.Optimized
    }

    override fun isBatterySaverOn(): Boolean? {
        val powerManager = context.getSystemService(PowerManager::class.java) ?: return null
        return runCatching { powerManager.isPowerSaveMode }.getOrNull()
    }
}
