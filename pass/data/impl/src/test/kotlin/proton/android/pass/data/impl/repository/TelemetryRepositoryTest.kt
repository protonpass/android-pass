/*
 * Copyright (c) 2023-2026 Proton AG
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

package proton.android.pass.data.impl.repository

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Clock
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import proton.android.pass.data.api.experiments.ExperimentEnrolled
import proton.android.pass.data.api.experiments.ExploreTabExperiment
import proton.android.pass.data.api.experiments.ExploreTabExperimentVariant
import proton.android.pass.data.fakes.usecases.FakeGetPrimaryUserId
import proton.android.pass.appconfig.fakes.FakeAppConfig
import proton.android.pass.data.fakes.usecases.FakeGetUserPlan
import proton.android.pass.data.impl.db.entities.TelemetryEntity
import proton.android.pass.data.impl.fakes.FakeIsTelemetryEnabled
import proton.android.pass.data.impl.fakes.FakeLocalTelemetryGrowthDataSource
import proton.android.pass.data.impl.fakes.FakeLocalTelemetryDataSource
import proton.android.pass.domain.UserId
import proton.android.pass.telemetry.fakes.FakeTelemetryGrowthDeviceInfoProvider
import proton.android.pass.data.impl.fakes.FakeRemoteTelemetryGrowthDataSource
import proton.android.pass.data.impl.fakes.FakeRemoteTelemetryDataSource
import proton.android.pass.data.impl.repositories.TelemetryRepositoryImpl
import proton.android.pass.data.impl.util.DimensionsSerializer
import proton.android.pass.domain.Plan
import proton.android.pass.domain.PlanLimit
import proton.android.pass.domain.PlanType
import proton.android.pass.preferences.FakeFeatureFlagsPreferenceRepository
import proton.android.pass.telemetry.api.TelemetryEvent
import proton.android.pass.telemetry.api.metrics.FlagGatedTelemetryEventNames
import proton.android.pass.test.FixedClock
import proton.android.pass.test.MainDispatcherRule

private data class TestDeferredEvent(
    val name: String,
    val dims: Map<String, String> = emptyMap()
) : TelemetryEvent.DeferredTelemetryEvent(name) {
    override fun dimensions(): Map<String, String> = dims
}

class TelemetryRepositoryTest {

    @get:Rule
    val dispatcher = MainDispatcherRule()

    private lateinit var instance: TelemetryRepositoryImpl
    private lateinit var getPrimaryUserId: FakeGetPrimaryUserId
    private lateinit var getUserPlan: FakeGetUserPlan
    private lateinit var localDataSource: FakeLocalTelemetryDataSource
    private lateinit var localTelemetryGrowthDataSource: FakeLocalTelemetryGrowthDataSource
    private lateinit var remoteDataSource: FakeRemoteTelemetryDataSource
    private lateinit var remoteTelemetryGrowthDataSource: FakeRemoteTelemetryGrowthDataSource
    private lateinit var clock: Clock
    private lateinit var telemetryEnabled: FakeIsTelemetryEnabled
    private lateinit var appConfig: FakeAppConfig
    private lateinit var telemetryGrowthDeviceInfoProvider: FakeTelemetryGrowthDeviceInfoProvider
    private lateinit var featureFlagsRepository: FakeFeatureFlagsPreferenceRepository

    @Before
    fun setup() {
        getPrimaryUserId = FakeGetPrimaryUserId()
        getUserPlan = FakeGetUserPlan()
        localDataSource = FakeLocalTelemetryDataSource()
        localTelemetryGrowthDataSource = FakeLocalTelemetryGrowthDataSource()
        remoteDataSource = FakeRemoteTelemetryDataSource()
        remoteTelemetryGrowthDataSource = FakeRemoteTelemetryGrowthDataSource()
        clock = FixedClock(Clock.System.now())
        telemetryEnabled = FakeIsTelemetryEnabled()
        appConfig = FakeAppConfig()
        telemetryGrowthDeviceInfoProvider = FakeTelemetryGrowthDeviceInfoProvider()
        featureFlagsRepository = FakeFeatureFlagsPreferenceRepository()

        instance = TelemetryRepositoryImpl(
            localDataSource = localDataSource,
            localTelemetryGrowthDataSource = localTelemetryGrowthDataSource,
            remoteDataSource = remoteDataSource,
            remoteTelemetryGrowthDataSource = remoteTelemetryGrowthDataSource,
            telemetryGrowthDeviceInfoProvider = telemetryGrowthDeviceInfoProvider,
            getPrimaryUserId = getPrimaryUserId,
            getUserPlan = getUserPlan,
            clock = clock,
            isTelemetryEnabled = telemetryEnabled,
            appConfig = appConfig,
            featureFlagsRepository = featureFlagsRepository
        )
    }

    @Test
    fun `store stores the correct values into local data source`() = runTest {
        // GIVEN
        val event = TestDeferredEvent(
            name = "testevent",
            dims = mapOf("some" to "dimension", "other" to "value")
        )
        val userId = "123"
        getPrimaryUserId.setResult(UserId(userId))

        // WHEN
        instance.storeEntry(event)

        // THEN
        val memory = localDataSource.getMemory()
        assertThat(memory.size).isEqualTo(1)

        val item = memory[0]
        assertThat(item.id).isEqualTo(0)
        assertThat(item.userId).isEqualTo(userId)
        assertThat(item.event).isEqualTo("testevent")
        assertThat(item.createTime).isEqualTo(clock.now().epochSeconds)

        val deserializedDimensions = DimensionsSerializer.deserialize(item.dimensions)
        assertThat(deserializedDimensions.size).isEqualTo(2)
        assertThat(deserializedDimensions["some"]!!.content).isEqualTo("dimension")
        assertThat(deserializedDimensions["other"]!!.content).isEqualTo("value")
    }

    @Test
    fun `enrollment event is stored once while an identical one is pending`() = runTest {
        getPrimaryUserId.setResult(UserId("123"))

        instance.storeEntry(ExperimentEnrolled(UserId("123"), ExploreTabExperimentVariant.On))
        instance.storeEntry(ExperimentEnrolled(UserId("123"), ExploreTabExperimentVariant.On))

        assertThat(localDataSource.getMemory()).hasSize(1)
    }

    @Test
    fun `enrollment event is stored when only other pending events exist for the user`() = runTest {
        getPrimaryUserId.setResult(UserId("123"))
        instance.storeEntry(TestDeferredEvent(name = "testevent", dims = mapOf("a" to "b")))

        instance.storeEntry(ExperimentEnrolled(UserId("123"), ExploreTabExperimentVariant.On))

        assertThat(localDataSource.getMemory()).hasSize(2)
    }

    @Test
    fun `enrollment event with another variant or user is stored`() = runTest {
        getPrimaryUserId.setResult(UserId("123"))
        instance.storeEntry(ExperimentEnrolled(UserId("123"), ExploreTabExperimentVariant.On))
        instance.storeEntry(ExperimentEnrolled(UserId("123"), ExploreTabExperimentVariant.Off))
        instance.storeEntry(ExperimentEnrolled(UserId("456"), ExploreTabExperimentVariant.On))

        assertThat(localDataSource.getMemory()).hasSize(3)
    }

    @Test
    fun `enrollment event is stored under the user it carries, not the current primary user`() = runTest {
        getPrimaryUserId.setResult(UserId("456"))

        instance.storeEntry(ExperimentEnrolled(UserId("123"), ExploreTabExperimentVariant.On))

        assertThat(localDataSource.getMemory().map { it.userId }).containsExactly("123")
    }

    @Test
    fun `enrollment event dedupe is checked against the user it carries`() = runTest {
        getPrimaryUserId.setResult(UserId("123"))
        instance.storeEntry(ExperimentEnrolled(UserId("123"), ExploreTabExperimentVariant.On))
        getPrimaryUserId.setResult(UserId("456"))

        instance.storeEntry(ExperimentEnrolled(UserId("123"), ExploreTabExperimentVariant.On))

        assertThat(localDataSource.getMemory()).hasSize(1)
    }

    @Test
    fun `other events are not deduplicated`() = runTest {
        getPrimaryUserId.setResult(UserId("123"))
        val event = TestDeferredEvent(name = "testevent", dims = mapOf("a" to "b"))

        instance.storeEntry(event)
        instance.storeEntry(event)

        assertThat(localDataSource.getMemory()).hasSize(2)
    }

    @Test
    fun `enrollment event is stored again after the pending ones are removed`() = runTest {
        val userId = UserId("123")
        getPrimaryUserId.setResult(userId)
        instance.storeEntry(ExperimentEnrolled(UserId("123"), ExploreTabExperimentVariant.On))
        localDataSource.removeInRange(userId, 0, 0)
        assertThat(localDataSource.getMemory()).isEmpty()

        instance.storeEntry(ExperimentEnrolled(UserId("123"), ExploreTabExperimentVariant.On))

        assertThat(localDataSource.getMemory()).hasSize(1)
    }

    @Test
    fun `sendEvents can work with empty results`() = runTest {
        val plan = PlanType.Paid.Plus("plan", "plan")
        val userId = UserId("123")
        getPrimaryUserId.setResult(userId)
        getUserPlan.setResult(userId = userId, value = Result.success(planWithType(plan)))

        instance.sendEvents()

        // THEN
        // Verify there are no sent elements
        val memory = remoteDataSource.getMemory()
        assertThat(memory.size).isEqualTo(0)
    }

    @Test
    fun `sendEvents sends the events`() = runTest {
        // GIVEN
        val plan = "theplan"
        val event = "testEvent"

        runSetup(TelemetryRepositoryImpl.MAX_EVENT_BATCH_SIZE + 1, "123", plan, event)
        remoteDataSource.setResult(Result.success(Unit))

        // WHEN
        instance.sendEvents()

        // THEN
        // Verify sent elements
        val memory = remoteDataSource.getMemory()
        assertThat(memory.size).isEqualTo(2)

        memory[0].eventInfo.forEach {
            assertThat(it.event).isEqualTo(event)
            assertThat(it.measurementGroup).isEqualTo(TelemetryRepositoryImpl.MEASUREMENT_GROUP)

            assertThat(it.dimensions[TelemetryRepositoryImpl.PLAN_NAME_KEY]!!.content)
                .isEqualTo(plan)
        }

        // Verify removals
        val operations = localDataSource.getOperationMemory()
        val removalOperations =
            operations.filterIsInstance<FakeLocalTelemetryDataSource.Operation.RemoveInRange>()
        assertThat(removalOperations.size).isEqualTo(2)

        assertThat(removalOperations[0].min).isEqualTo(0)
        assertThat(removalOperations[0].max).isEqualTo(TelemetryRepositoryImpl.MAX_EVENT_BATCH_SIZE - 1)

        assertThat(removalOperations[1].min).isEqualTo(TelemetryRepositoryImpl.MAX_EVENT_BATCH_SIZE)
        assertThat(removalOperations[1].max).isEqualTo(TelemetryRepositoryImpl.MAX_EVENT_BATCH_SIZE)
    }

    @Test
    fun `sendEvents does not send events if telemetry is disabled`() = runTest {
        // GIVEN
        val plan = "theplan"
        val event = "testEvent"

        runSetup(1, "123", plan, event)
        remoteDataSource.setResult(Result.success(Unit))
        telemetryEnabled.setValue(false)

        // WHEN
        instance.sendEvents()

        // THEN
        // Verify remote data source was not called
        val memory = remoteDataSource.getMemory()
        assertThat(memory).isEmpty()
    }

    @Test
    fun `if sending to remote has an error local events are not deleted`() = runTest {
        // GIVEN
        val plan = "theplan"
        val event = "testEvent"

        runSetup(TelemetryRepositoryImpl.MAX_EVENT_BATCH_SIZE + 1, "123", plan, event)
        remoteDataSource.setResult(Result.failure(IllegalStateException("test")))

        // WHEN
        instance.sendEvents()

        // THEN
        // Verify sent elements
        val memory = remoteDataSource.getMemory()
        assertThat(memory.size).isEqualTo(2) // All elements have been tried to be sent
        assertThat(memory[0].eventInfo.size).isEqualTo(TelemetryRepositoryImpl.MAX_EVENT_BATCH_SIZE)
        assertThat(memory[1].eventInfo.size).isEqualTo(1)

        // Verify removals
        val operations = localDataSource.getOperationMemory()
        val removalOperations = operations
            .filterIsInstance<FakeLocalTelemetryDataSource.Operation.RemoveInRange>()
        assertThat(removalOperations).isEmpty() // No removals should have been called
    }

    @Test
    fun `sendEvents leaves gated events out of the payload but removes them while the flag is off`() = runTest {
        val gated = FlagGatedTelemetryEventNames.AutofillRequestFinished.eventName
        runSetup(userId = "123", plan = "theplan", events = listOf("testEvent", gated, "testEvent"))
        remoteDataSource.setResult(Result.success(Unit))

        instance.sendEvents()

        val memory = remoteDataSource.getMemory()
        assertThat(memory.size).isEqualTo(1)
        assertThat(memory[0].eventInfo.map { it.event }).containsExactly("testEvent", "testEvent")
        assertThat(removals()).containsExactly(0L to 2L)
    }

    @Test
    fun `sendEvents does not call remote for a chunk with only gated events but removes it`() = runTest {
        val events = FlagGatedTelemetryEventNames.entries.map { it.eventName }
        runSetup(userId = "123", plan = "theplan", events = events)
        remoteDataSource.setResult(Result.success(Unit))

        instance.sendEvents()

        assertThat(remoteDataSource.getMemory()).isEmpty()
        assertThat(removals()).containsExactly(0L to events.size - 1L)
    }

    @Test
    fun `sendEvents sends gated events while their flag is on`() = runTest {
        val gatedEvent = FlagGatedTelemetryEventNames.PasskeyOperationFinished
        val gated = gatedEvent.eventName
        runSetup(userId = "123", plan = "theplan", events = listOf("testEvent", gated))
        remoteDataSource.setResult(Result.success(Unit))
        featureFlagsRepository.set(gatedEvent.flag, true)

        instance.sendEvents()

        val memory = remoteDataSource.getMemory()
        assertThat(memory.size).isEqualTo(1)
        assertThat(memory[0].eventInfo.map { it.event }).containsExactly("testEvent", gated)
        assertThat(removals()).containsExactly(0L to 1L)
    }

    @Test
    fun `sendEvents reads each gating flag once per upload from cache only`() = runTest {
        val events = FlagGatedTelemetryEventNames.entries.map { it.eventName } + "testEvent"
        runSetup(userId = "123", plan = "theplan", events = events)
        remoteDataSource.setResult(Result.success(Unit))

        instance.sendEvents()

        assertThat(featureFlagsRepository.getCachedInvocations)
            .containsExactlyElementsIn(FlagGatedTelemetryEventNames.entries.map { it.flag }.distinct())
        assertThat(featureFlagsRepository.awaitResolvedInvocations).isEmpty()
        assertThat(featureFlagsRepository.refreshRemoteInvocations).isEmpty()
    }

    @Test
    fun `gated events are kept locally when sending the rest of the chunk fails`() = runTest {
        val gated = FlagGatedTelemetryEventNames.CredentialManagerRequestFinished.eventName
        runSetup(userId = "123", plan = "theplan", events = listOf("testEvent", gated))
        remoteDataSource.setResult(Result.failure(IllegalStateException("test")))

        instance.sendEvents()

        assertThat(removals()).isEmpty()
    }

    private fun removals(): List<Pair<Long, Long>> = localDataSource.getOperationMemory()
        .filterIsInstance<FakeLocalTelemetryDataSource.Operation.RemoveInRange>()
        .map { it.min to it.max }

    private suspend fun runSetup(
        userId: String,
        plan: String,
        events: List<String>
    ) {
        getPrimaryUserId.setResult(UserId(userId))
        getUserPlan.setResult(
            userId = UserId(userId),
            value = Result.success(planWithType(PlanType.Paid.Plus(plan, plan)))
        )

        events.forEachIndexed { idx, event ->
            localDataSource.store(
                TelemetryEntity(
                    id = idx.toLong(),
                    userId = userId,
                    event = event,
                    dimensions = "{}",
                    createTime = clock.now().epochSeconds
                )
            )
        }
    }

    @Test
    fun `enrollment event is sent to the user actions group with the variant`() = runTest {
        runSetup(
            1, "123", "theplan", ExploreTabExperiment.ENROLLED_EVENT,
            dimensions = """{"${ExploreTabExperiment.VARIANT_DIMENSION}":"off"}"""
        )
        remoteDataSource.setResult(Result.success(Unit))

        instance.sendEvents()

        val sent = remoteDataSource.getMemory().flatMap { it.eventInfo }
        assertThat(sent).hasSize(1)
        assertThat(sent[0].measurementGroup).isEqualTo(TelemetryRepositoryImpl.MEASUREMENT_GROUP)
        assertThat(sent[0].dimensions[ExploreTabExperiment.VARIANT_DIMENSION]!!.content).isEqualTo("off")
        assertThat(sent[0].dimensions[TelemetryRepositoryImpl.PLAN_NAME_KEY]!!.content).isEqualTo("theplan")
    }

    @Test
    fun `explore events are sent once to the user actions group`() = runTest {
        runSetup(1, "124", "theplan", "pass_explore.display_home")
        remoteDataSource.setResult(Result.success(Unit))

        instance.sendEvents()

        val sent = remoteDataSource.getMemory().flatMap { it.eventInfo }
        assertThat(sent).hasSize(1)
        assertThat(sent[0].measurementGroup).isEqualTo(TelemetryRepositoryImpl.MEASUREMENT_GROUP)
        assertThat(sent[0].dimensions.keys).containsExactly(TelemetryRepositoryImpl.PLAN_NAME_KEY)
    }

    private suspend fun runSetup(
        numItems: Int,
        userId: String,
        plan: String,
        event: String,
        dimensions: String = "{}"
    ) {
        getPrimaryUserId.setResult(UserId(userId))
        getUserPlan.setResult(
            userId = UserId(userId),
            value = Result.success(planWithType(PlanType.Paid.Plus(plan, plan)))
        )

        repeat(numItems) { idx ->
            localDataSource.store(
                TelemetryEntity(
                    id = idx.toLong(),
                    userId = userId,
                    event = event,
                    dimensions = dimensions,
                    createTime = clock.now().epochSeconds
                )
            )
        }
    }

    private fun planWithType(planType: PlanType) = Plan(
        planType = planType,
        hideUpgrade = false,
        vaultLimit = PlanLimit.Unlimited,
        aliasLimit = PlanLimit.Unlimited,
        totpLimit = PlanLimit.Unlimited,
        updatedAt = Clock.System.now().epochSeconds
    )
}
