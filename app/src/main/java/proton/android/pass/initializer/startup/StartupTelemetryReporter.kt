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

package proton.android.pass.initializer.startup

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import proton.android.pass.common.api.AppDispatchers
import proton.android.pass.common.api.safeRunCatching
import proton.android.pass.log.api.PassLogger
import proton.android.pass.telemetry.api.TelemetryManager
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Sends the events of every [StartupTelemetryEventProvider] once per process, the first time [start]
 * is called. `App` calls it when `MainActivity` is created, the same screen that used to own the
 * app view model, so a process started in the background (autofill service, WorkManager, a
 * notification) or only used through the autofill or login activities does not count as an app
 * start, and a recreated activity does not repeat the events. The scope lives as long as the process.
 */
@Singleton
class StartupTelemetryReporter @Inject constructor(
    private val providers: Set<@JvmSuppressWildcards StartupTelemetryEventProvider>,
    private val telemetryManager: TelemetryManager,
    appDispatchers: AppDispatchers
) {

    private val scope = CoroutineScope(appDispatchers.io + SupervisorJob())

    private val started = AtomicBoolean(false)

    fun start() {
        if (!started.compareAndSet(false, true)) return
        providers.forEach { provider ->
            scope.launch {
                safeRunCatching { provider.provide()?.let(telemetryManager::sendEvent) }
                    .onFailure {
                        PassLogger.w(TAG, "Startup telemetry provider failed: ${provider::class.java.simpleName}")
                        PassLogger.w(TAG, it)
                    }
            }
        }
    }

    private companion object {
        private const val TAG = "StartupTelemetryReporter"
    }
}
