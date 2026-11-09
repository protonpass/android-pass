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

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import org.junit.Test
import proton.android.pass.common.fakes.FakeAppDispatchers
import proton.android.pass.telemetry.api.TelemetryEvent
import proton.android.pass.telemetry.api.TelemetryManager

class StartupTelemetryReporterTest {

    private val telemetryManager = RecordingTelemetryManager()

    private fun reporter(vararg providers: StartupTelemetryEventProvider) = StartupTelemetryReporter(
        providers = providers.toSet(),
        telemetryManager = telemetryManager,
        appDispatchers = FakeAppDispatchers()
    )

    @Test
    fun `start sends the event of every provider and skips the ones with nothing to report`() {
        reporter(
            provider(StartupEvent("a")),
            provider(null),
            provider(StartupEvent("b"))
        ).start()

        assertThat(telemetryManager.events.map { (it as StartupEvent).name })
            .containsExactly("a", "b")
    }

    @Test
    fun `start sends nothing when the only provider returns null`() {
        reporter(provider(null)).start()

        assertThat(telemetryManager.events).isEmpty()
    }

    @Test
    fun `start sends the events only once`() {
        val reporter = reporter(provider(StartupEvent("a")))

        reporter.start()
        reporter.start()

        assertThat(telemetryManager.events).hasSize(1)
    }

    @Test
    fun `a provider that fails does not stop the others`() {
        reporter(
            StartupTelemetryEventProvider { error("boom") },
            provider(StartupEvent("b"))
        ).start()

        assertThat(telemetryManager.events.map { (it as StartupEvent).name }).containsExactly("b")
    }

    @Test
    fun `a provider that is still waiting does not delay the others`() {
        val pending = CompletableDeferred<TelemetryEvent?>()
        reporter(
            StartupTelemetryEventProvider { pending.await() },
            provider(StartupEvent("b"))
        ).start()

        assertThat(telemetryManager.events.map { (it as StartupEvent).name }).containsExactly("b")

        pending.complete(StartupEvent("a"))

        assertThat(telemetryManager.events.map { (it as StartupEvent).name })
            .containsExactly("b", "a")
    }

    private fun provider(event: TelemetryEvent?) = StartupTelemetryEventProvider { event }

    private data class StartupEvent(val name: String) :
        TelemetryEvent.DeferredTelemetryEvent(name) {
        override fun dimensions(): Map<String, String> = emptyMap()
    }

    private class RecordingTelemetryManager : TelemetryManager {
        val events = mutableListOf<TelemetryEvent>()

        override fun sendEvent(event: TelemetryEvent) {
            events.add(event)
        }

        override suspend fun startListening(onSubscribed: () -> Unit, onPerformed: () -> Unit) = Unit
    }
}
