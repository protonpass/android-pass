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
package proton.android.pass.features.credentials.shared.passkeys.search

import com.google.common.truth.Truth.assertThat
import proton.android.pass.features.credentials.shared.telemetry.PasskeyOptionResult
import kotlin.test.Test

internal class PasskeySearchResultTest {

    @Test
    internal fun `WHEN request json is invalid THEN the option result is invalid_request_json`() {
        assertThat(PasskeySearchResult.InvalidRequestJson.toOptionResult())
            .isEqualTo(PasskeyOptionResult.InvalidRequestJson)
    }

    @Test
    internal fun `WHEN origin is rejected THEN the option result is origin_rejected`() {
        assertThat(PasskeySearchResult.OriginRejected.toOptionResult())
            .isEqualTo(PasskeyOptionResult.OriginRejected)
    }

}
