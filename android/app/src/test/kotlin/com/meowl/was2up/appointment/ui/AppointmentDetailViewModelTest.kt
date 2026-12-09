package com.meowl.was2up.appointment.ui

import com.meowl.was2up.R
import com.meowl.was2up.appointment.domain.AppointmentErrorCode
import com.meowl.was2up.appointment.domain.AppointmentPhase
import com.meowl.was2up.appointment.domain.ParticipantErrorCode
import com.meowl.was2up.common.network.AppError
import com.meowl.was2up.common.ui.UiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class AppointmentDetailViewModelTest {

    private val editRepository = FakeEditRepository()
    private val participantRepository = FakeParticipantRepository()
    private val guestDetail = detail(
        isHost = false,
        participants = listOf(participant(7, isHost = true), participant(9, isMe = true)),
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun 돌아와서_새로_불러오면_고친_내용을_보인다() {
        val repository = FakeDetailRepository(detail(title = "저녁"))
        val viewModel = AppointmentDetailViewModel(1, repository, editRepository, participantRepository)

        repository.detail = detail(title = "송년회")
        viewModel.refresh()

        assertEquals(UiState.Success(detail(title = "송년회")), viewModel.uiState.value)
    }

    @Test
    fun 새로_불러오다_실패하면_오류를_보인다() {
        val repository = FakeDetailRepository(detail())
        val viewModel = AppointmentDetailViewModel(1, repository, editRepository, participantRepository)

        repository.failure = IOException()
        viewModel.refresh()

        assertEquals(UiState.Error(R.string.common_error_network), viewModel.uiState.value)
    }

    @Test
    fun 지난_약속을_삭제하면_삭제됨_상태가_되고_더_불러오지_않는다() {
        val repository = FakeDetailRepository(detail(phase = AppointmentPhase.PAST))
        val viewModel = AppointmentDetailViewModel(1, repository, editRepository, participantRepository)

        viewModel.delete()
        viewModel.refresh()

        assertEquals(listOf("delete 1"), editRepository.calls)
        assertTrue(viewModel.actionState.value.isClosed)
        assertEquals(1, repository.requests)
    }

    @Test
    fun 예정_약속이라_삭제할_수_없으면_먼저_취소하라고_안내한다() {
        val viewModel = AppointmentDetailViewModel(1, FakeDetailRepository(detail()), editRepository, participantRepository)
        editRepository.failure = AppError(AppError.Kind.CONFLICT, code = AppointmentErrorCode.NOT_DELETABLE)

        viewModel.delete()

        val state = viewModel.actionState.value
        assertEquals(R.string.appointment_not_deletable, state.errorRes)
        assertFalse(state.isClosed)
        assertFalse(state.isWorking)
    }

    @Test
    fun 참여자가_나가면_내_ID로_빠지고_화면을_닫는다() {
        val viewModel = AppointmentDetailViewModel(1, FakeDetailRepository(guestDetail), editRepository, participantRepository)

        viewModel.leave()

        assertEquals(listOf(1L to 9L), participantRepository.removed)
        assertTrue(viewModel.actionState.value.isClosed)
    }

    @Test
    fun 이미_빠진_참여자가_나가면_그대로_화면을_닫는다() {
        val viewModel = AppointmentDetailViewModel(1, FakeDetailRepository(guestDetail), editRepository, participantRepository)
        participantRepository.failure = AppError(AppError.Kind.NOT_FOUND, code = ParticipantErrorCode.PARTICIPANT_NOT_FOUND)

        viewModel.leave()

        assertTrue(viewModel.actionState.value.isClosed)
    }

    @Test
    fun 주선자라_나갈_수_없으면_취소하라고_안내한다() {
        val viewModel = AppointmentDetailViewModel(1, FakeDetailRepository(guestDetail), editRepository, participantRepository)
        participantRepository.failure = AppError(AppError.Kind.CONFLICT, code = ParticipantErrorCode.HOST_CANNOT_LEAVE)

        viewModel.leave()

        val state = viewModel.actionState.value
        assertEquals(R.string.appointment_host_cannot_leave, state.errorRes)
        assertFalse(state.isClosed)
        assertFalse(state.isWorking)
    }

    @Test
    fun 나가다_네트워크가_끊기면_공통_오류를_보인다() {
        val viewModel = AppointmentDetailViewModel(1, FakeDetailRepository(guestDetail), editRepository, participantRepository)
        participantRepository.failure = IOException()

        viewModel.leave()

        assertEquals(R.string.common_error_network, viewModel.actionState.value.errorRes)
        assertFalse(viewModel.actionState.value.isClosed)
    }
}
