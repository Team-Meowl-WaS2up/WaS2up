package com.meowl.was2up.appointment.ui

import com.meowl.was2up.R
import com.meowl.was2up.appointment.domain.AppointmentDetail
import com.meowl.was2up.appointment.domain.AppointmentPhase
import com.meowl.was2up.appointment.domain.Participant
import com.meowl.was2up.appointment.domain.ParticipantErrorCode
import com.meowl.was2up.appointment.domain.ParticipantRepository
import com.meowl.was2up.appointment.domain.UserSummary
import com.meowl.was2up.common.network.AppError
import com.meowl.was2up.common.ui.UiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class InviteViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private val host = Participant(1, "예슬", isHost = true, start = null, keywords = emptyList())
    private val friend = Participant(2, "은송", isHost = false, start = null, keywords = emptyList())
    private val appointment = detail(id = 7).copy(participants = listOf(host, friend))

    private class FakeParticipants(private val appointment: AppointmentDetail) : ParticipantRepository {
        var found: List<UserSummary> = emptyList()
        var failure: Exception? = null
        val queries = mutableListOf<String>()
        val invited = mutableListOf<Long>()
        val removed = mutableListOf<Long>()

        override suspend fun searchUsers(nickname: String): List<UserSummary> {
            queries += nickname
            failure?.let { throw it }
            return found
        }

        override suspend fun joinByCode(code: String): Long = error("not used")

        override suspend fun invite(appointmentId: Long, userId: Long): AppointmentDetail {
            failure?.let { throw it }
            invited += userId
            val added = Participant(userId, "친구$userId", isHost = false, start = null, keywords = emptyList())
            return appointment.copy(participants = appointment.participants + added)
        }

        override suspend fun removeParticipant(appointmentId: Long, userId: Long) {
            failure?.let { throw it }
            removed += userId
        }
    }

    private fun TestScope.viewModel(
        participants: FakeParticipants = FakeParticipants(appointment),
        repository: FakeDetailRepository = FakeDetailRepository(appointment),
    ): InviteViewModel = InviteViewModel(7, repository, participants).also { advanceUntilIdle() }

    private fun TestScope.type(vm: InviteViewModel, text: String) {
        vm.onQueryChange(text)
        advanceTimeBy(NICKNAME_SEARCH_DEBOUNCE_MS + 1)
        advanceUntilIdle()
    }

    @Test
    fun 입력을_멈추면_닉네임을_한_번만_검색하고_이미_참여한_사람을_알_수_있다() = runTest(dispatcher) {
        val participants = FakeParticipants(appointment).apply { found = listOf(UserSummary(2, "은송"), UserSummary(3, "송이")) }
        val vm = viewModel(participants)

        vm.onQueryChange("송")
        vm.onQueryChange("송이")
        type(vm, "송")

        assertEquals(listOf("송"), participants.queries)
        assertEquals(UiState.Success(participants.found), vm.uiState.value.results)
        assertEquals(setOf(1L, 2L), vm.uiState.value.participantIds)
    }

    @Test
    fun 검색어를_지우면_결과를_지우고_검색하지_않는다() = runTest(dispatcher) {
        val participants = FakeParticipants(appointment)
        val vm = viewModel(participants)

        type(vm, "  ")

        assertTrue(participants.queries.isEmpty())
        assertNull(vm.uiState.value.results)
    }

    @Test
    fun 찾는_사람이_없으면_빈_상태다() = runTest(dispatcher) {
        val vm = viewModel()

        type(vm, "없는사람")

        assertEquals(UiState.Empty, vm.uiState.value.results)
    }

    @Test
    fun 초대하면_참여자_목록에_바로_보인다() = runTest(dispatcher) {
        val participants = FakeParticipants(appointment)
        val vm = viewModel(participants)

        vm.invite(UserSummary(3, "송이"))
        advanceUntilIdle()

        assertEquals(listOf(3L), participants.invited)
        assertEquals(setOf(1L, 2L, 3L), vm.uiState.value.participantIds)
        assertTrue(vm.uiState.value.busyUserIds.isEmpty())
    }

    @Test
    fun 이미_참여한_사람이면_안내하고_참여자_목록을_새로_받는다() = runTest(dispatcher) {
        val participants = FakeParticipants(appointment).apply {
            failure = AppError(AppError.Kind.CONFLICT, code = ParticipantErrorCode.ALREADY_PARTICIPANT)
        }
        val repository = FakeDetailRepository(appointment)
        val vm = viewModel(participants, repository)

        vm.invite(UserSummary(2, "은송"))
        advanceUntilIdle()

        assertEquals(R.string.invite_already_participant, vm.uiState.value.errorRes)
        assertEquals(2, repository.requests)
    }

    @Test
    fun 내보내면_참여자_목록에서_빠진다() = runTest(dispatcher) {
        val participants = FakeParticipants(appointment)
        val vm = viewModel(participants)

        vm.remove(2)
        advanceUntilIdle()

        assertEquals(listOf(2L), participants.removed)
        assertEquals(setOf(1L), vm.uiState.value.participantIds)
    }

    @Test
    fun 주선자가_아니거나_지난_약속이면_초대할_수_없다() = runTest(dispatcher) {
        val notHost = viewModel(repository = FakeDetailRepository(appointment.copy(isHost = false)))
        val past = viewModel(repository = FakeDetailRepository(appointment.copy(phase = AppointmentPhase.PAST)))

        assertEquals(UiState.Error(R.string.invite_unavailable), notHost.uiState.value.appointment)
        assertEquals(UiState.Error(R.string.invite_unavailable), past.uiState.value.appointment)
    }
}
