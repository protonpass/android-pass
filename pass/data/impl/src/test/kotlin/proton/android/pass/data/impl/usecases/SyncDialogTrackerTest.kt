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

package proton.android.pass.data.impl.usecases

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test
import proton.android.pass.domain.UserId

internal class SyncDialogTrackerTest {

    private val tracker = SyncDialogTracker()

    @Test
    fun `forced sync is waiting only while its block runs`() = runTest {
        var waitingInside = false

        tracker.trackForcedSync(USER_ID, showsDialog = true) {
            waitingInside = tracker.hasForcedSyncWaiting(USER_ID)
        }

        assertThat(waitingInside).isTrue()
        assertThat(tracker.hasForcedSyncWaiting(USER_ID)).isFalse()
    }

    @Test
    fun `forced sync stops waiting when its block throws`() = runTest {
        runCatching {
            tracker.trackForcedSync(USER_ID, showsDialog = true) { error("boom") }
        }

        assertThat(tracker.hasForcedSyncWaiting(USER_ID)).isFalse()
    }

    @Test
    fun `forced sync that does not show the dialog is not counted`() = runTest {
        var waitingInside = true

        tracker.trackForcedSync(USER_ID, showsDialog = false) {
            waitingInside = tracker.hasForcedSyncWaiting(USER_ID)
        }

        assertThat(waitingInside).isFalse()
    }

    @Test
    fun `nested forced syncs keep waiting until the last one ends`() = runTest {
        var waitingAfterInner = false

        tracker.trackForcedSync(USER_ID, showsDialog = true) {
            tracker.trackForcedSync(USER_ID, showsDialog = true) { }
            waitingAfterInner = tracker.hasForcedSyncWaiting(USER_ID)
        }

        assertThat(waitingAfterInner).isTrue()
        assertThat(tracker.hasForcedSyncWaiting(USER_ID)).isFalse()
    }

    @Test
    fun `waiting forced sync of one user does not affect another`() = runTest {
        var otherUserWaiting = true

        tracker.trackForcedSync(USER_ID, showsDialog = true) {
            otherUserWaiting = tracker.hasForcedSyncWaiting(OTHER_USER_ID)
        }

        assertThat(otherUserWaiting).isFalse()
    }

    @Test
    fun `first sync can be claimed only once per user`() {
        assertThat(tracker.claimFirstSync(USER_ID)).isTrue()
        assertThat(tracker.claimFirstSync(USER_ID)).isFalse()
    }

    @Test
    fun `first sync is claimed independently for each user`() {
        assertThat(tracker.claimFirstSync(USER_ID)).isTrue()
        assertThat(tracker.claimFirstSync(OTHER_USER_ID)).isTrue()
    }

    private companion object {
        private val USER_ID = UserId("test-user-id")
        private val OTHER_USER_ID = UserId("other-user-id")
    }
}
