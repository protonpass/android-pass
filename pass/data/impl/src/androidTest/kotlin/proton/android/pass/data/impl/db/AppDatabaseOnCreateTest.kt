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

package proton.android.pass.data.impl.db

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppDatabaseOnCreateTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    fun setup() {
        context.deleteDatabase(TEST_DB_NAME)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(TEST_DB_NAME)
    }

    @Test
    fun onCreateMarksProvidedMigrationsAsExecuted() = runBlocking<Unit> {
        val database = AppDatabase.buildDatabase(
            context = context,
            dataMigrationNamesOnCreate = { listOf(ITEM_HAS_TOTP, ITEM_HAS_PASSKEY) },
            name = TEST_DB_NAME
        )

        val executed = try {
            database.dataMigrationDao().getExecutedMigrations().map { it.name }
        } finally {
            database.close()
        }

        assertThat(executed).containsExactly(ITEM_HAS_TOTP, ITEM_HAS_PASSKEY)
    }

    @Test
    fun onCreateDoesNotRunAgainWhenDatabaseAlreadyExists() = runBlocking<Unit> {
        AppDatabase.buildDatabase(
            context = context,
            dataMigrationNamesOnCreate = { listOf(ITEM_HAS_TOTP) },
            name = TEST_DB_NAME
        ).apply {
            dataMigrationDao().getExecutedMigrations()
            close()
        }

        val reopened = AppDatabase.buildDatabase(
            context = context,
            dataMigrationNamesOnCreate = { listOf(ITEM_HAS_TOTP, ITEM_HAS_PASSKEY) },
            name = TEST_DB_NAME
        )

        val executed = try {
            reopened.dataMigrationDao().getExecutedMigrations().map { it.name }
        } finally {
            reopened.close()
        }

        assertThat(executed).containsExactly(ITEM_HAS_TOTP)
    }

    private companion object {
        const val TEST_DB_NAME = "db-on-create-test"
        const val ITEM_HAS_TOTP = "item_has_totp"
        const val ITEM_HAS_PASSKEY = "item_has_passkey"
    }
}
