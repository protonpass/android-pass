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
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import proton.android.pass.appconfig.api.AppConfig
import proton.android.pass.appconfig.api.BuildEnv
import proton.android.pass.appconfig.api.BuildFlavor
import proton.android.pass.data.api.experiments.ExploreTabExperimentAssignment
import proton.android.pass.data.api.experiments.ExploreTabExperimentVariant
import proton.android.pass.data.fakes.usecases.FakeObservePrimaryUserId
import proton.android.pass.domain.UserId
import proton.android.pass.preferences.FakeFeatureFlagsPreferenceRepository
import proton.android.pass.preferences.FeatureFlag

class GetExploreTabExperimentVariantImplTest {

    private val ffRepo = FakeFeatureFlagsPreferenceRepository()
    private val primaryUserId = FakeObservePrimaryUserId()

    @Test
    fun `returns On when the flag is on`() = runTest {
        ffRepo.set<Boolean>(FeatureFlag.PASS_EXPLORE_TAB, true)
        primaryUserId.emitUserId(UserId("124"))

        val result = useCase(BuildFlavor.Play(BuildEnv.PROD))()

        assertThat(result)
            .isEqualTo(ExploreTabExperimentAssignment(UserId("124"), ExploreTabExperimentVariant.On))
        assertThat(ffRepo.getCachedInvocations).containsExactly(FeatureFlag.PASS_EXPLORE_TAB)
    }

    @Test
    fun `returns Off when the flag is off`() = runTest {
        ffRepo.set<Boolean>(FeatureFlag.PASS_EXPLORE_TAB, false)
        primaryUserId.emitUserId(UserId("124"))

        val result = useCase(BuildFlavor.Play(BuildEnv.PROD))()

        assertThat(result)
            .isEqualTo(ExploreTabExperimentAssignment(UserId("124"), ExploreTabExperimentVariant.Off))
    }

    @Test
    fun `returns null when the flag has not been fetched yet`() = runTest {
        primaryUserId.emitUserId(UserId("124"))

        val result = useCase(BuildFlavor.Play(BuildEnv.PROD))()

        assertThat(result).isNull()
        assertThat(ffRepo.refreshRemoteInvocations).containsExactly(UserId("124"))
    }

    @Test
    fun `does not refresh when the flag is already cached`() = runTest {
        ffRepo.set<Boolean>(FeatureFlag.PASS_EXPLORE_TAB, false)
        primaryUserId.emitUserId(UserId("124"))

        useCase(BuildFlavor.Play(BuildEnv.PROD))()

        assertThat(ffRepo.refreshRemoteInvocations).isEmpty()
    }

    @Test
    fun `returns null on Quest`() = runTest {
        ffRepo.set<Boolean>(FeatureFlag.PASS_EXPLORE_TAB, true)
        primaryUserId.emitUserId(UserId("124"))

        val result = useCase(BuildFlavor.Quest(BuildEnv.PROD))()

        assertThat(result).isNull()
        assertThat(ffRepo.getCachedInvocations).isEmpty()
    }

    @Test
    fun `waits for a primary user before resolving the flag`() = runTest {
        ffRepo.set<Boolean>(FeatureFlag.PASS_EXPLORE_TAB, true)

        val result = async { useCase(BuildFlavor.Play(BuildEnv.PROD))() }
        runCurrent()
        assertThat(result.isCompleted).isFalse()
        assertThat(ffRepo.getCachedInvocations).isEmpty()

        primaryUserId.emitUserId(null)
        runCurrent()
        assertThat(result.isCompleted).isFalse()

        primaryUserId.emitUserId(UserId("124"))
        assertThat(result.await())
            .isEqualTo(ExploreTabExperimentAssignment(UserId("124"), ExploreTabExperimentVariant.On))
    }

    private fun useCase(flavor: BuildFlavor) = GetExploreTabExperimentVariantImpl(
        featureFlagsRepository = ffRepo,
        observePrimaryUserId = primaryUserId,
        appConfig = appConfigWithFlavor(flavor)
    )

    private fun appConfigWithFlavor(buildFlavor: BuildFlavor): AppConfig = object : AppConfig {
        override val isDebug: Boolean = false
        override val applicationId: String = ""
        override val flavor: BuildFlavor = buildFlavor
        override val versionCode: Int = 0
        override val versionName: String = "0.0.0"
        override val host: String = ""
        override val humanVerificationHost: String = ""
        override val proxyToken: String? = null
        override val useDefaultPins: Boolean = true
        override val sentryDSN: String? = null
        override val accountSentryDSN: String? = null
        override val androidVersion: Int = 0
        override val allowScreenshotsDefaultValue: Boolean = true
        override val metaAppId: String? = null
    }
}
