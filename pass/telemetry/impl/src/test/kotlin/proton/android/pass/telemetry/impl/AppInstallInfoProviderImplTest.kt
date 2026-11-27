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

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AppInstallInfoProviderImplTest {

    @Test
    fun `identical timestamps are a fresh install`() {
        assertThat(isFreshInstall(INSTALL_TIME_MS, INSTALL_TIME_MS)).isTrue()
    }

    @Test
    fun `update within tolerance is a fresh install`() {
        assertThat(isFreshInstall(INSTALL_TIME_MS, INSTALL_TIME_MS + FRESH_INSTALL_TOLERANCE_MS)).isTrue()
    }

    @Test
    fun `update just beyond tolerance is not a fresh install`() {
        assertThat(isFreshInstall(INSTALL_TIME_MS, INSTALL_TIME_MS + FRESH_INSTALL_TOLERANCE_MS + 1)).isFalse()
    }

    @Test
    fun `update days later is not a fresh install`() {
        assertThat(isFreshInstall(INSTALL_TIME_MS, INSTALL_TIME_MS + ONE_DAY_MS)).isFalse()
    }

    private companion object {
        private const val INSTALL_TIME_MS = 1_700_000_000_000L
        private const val ONE_DAY_MS = 86_400_000L
    }
}
