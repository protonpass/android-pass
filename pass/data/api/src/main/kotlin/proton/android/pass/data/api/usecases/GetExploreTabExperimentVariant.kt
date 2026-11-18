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

package proton.android.pass.data.api.usecases

import proton.android.pass.data.api.experiments.ExploreTabExperimentAssignment

interface GetExploreTabExperimentVariant {
    /**
     * Waits for a primary user, resolves it once, and returns it with the state of their Explore
     * tab flag, so the caller reports the variant for the same user it was read for. Returns null
     * when the experiment does not apply (Quest flavor) or when the flag has not been fetched yet,
     * so a default is never reported as a real value. It only suspends the caller, so run it off
     * the UI path.
     */
    suspend operator fun invoke(): ExploreTabExperimentAssignment?
}
