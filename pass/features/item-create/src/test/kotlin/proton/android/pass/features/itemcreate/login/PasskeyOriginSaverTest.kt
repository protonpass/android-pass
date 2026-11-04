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

package proton.android.pass.features.itemcreate.login

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import proton.android.pass.domain.ByteArrayWrapper
import proton.android.pass.passkeys.api.PasskeyOrigin

internal class PasskeyOriginSaverTest {

    private val appOrigin = PasskeyOrigin.AndroidApp(
        packageName = "com.example.app",
        signingCertificateSha256 = ByteArrayWrapper(ByteArray(32) { it.toByte() }),
        rpId = "example.com"
    )

    @Test
    internal fun `web origin round-trips under the plain key`() {
        val origin = PasskeyOrigin.Web("https://example.com")

        val saved = PasskeyOriginSaver.save(KEY, origin)

        assertThat(saved).containsExactly(KEY, "https://example.com")
        assertThat(PasskeyOriginSaver.restore(KEY, saved)).isEqualTo(origin)
    }

    @Test
    internal fun `android app origin round-trips with package name and signing certificate`() {
        val saved = PasskeyOriginSaver.save(KEY, appOrigin)

        assertThat(saved).doesNotContainKey(KEY)
        assertThat(PasskeyOriginSaver.restore(KEY, saved)).isEqualTo(appOrigin)
    }

    @Test
    internal fun `partially restored android app origin is dropped instead of falling back to web`() {
        val saved = PasskeyOriginSaver.save(KEY, appOrigin)

        saved.keys.forEach { missingKey ->
            val partial = saved - missingKey + (KEY to "https://example.com")

            assertThat(PasskeyOriginSaver.restore(KEY, partial)).isNull()
        }
    }

    @Test
    internal fun `nothing saved restores no origin`() {
        assertThat(PasskeyOriginSaver.save(KEY, null)).isEmpty()
        assertThat(PasskeyOriginSaver.restore(KEY, emptyMap())).isNull()
    }

    private companion object {
        private const val KEY = "origin"
    }
}
