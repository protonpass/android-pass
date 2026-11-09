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

import proton.android.pass.telemetry.api.TelemetryEvent

/**
 * A telemetry event that is sent once per process start. Providers are collected with a Hilt
 * multibinding (`@Binds @IntoSet`) and run by [StartupTelemetryReporter], each in its own
 * coroutine, so a provider that has to wait for something does not delay the others.
 */
fun interface StartupTelemetryEventProvider {

    /**
     * Suspends until the event is ready. Returns null when nothing has to be reported.
     */
    suspend fun provide(): TelemetryEvent?
}
