package com.meowl.was2up.appointment.ui

import com.meowl.was2up.R
import com.meowl.was2up.appointment.domain.APPOINTMENT_TITLE_MAX_LENGTH
import com.meowl.was2up.appointment.domain.AppointmentErrorCode
import com.meowl.was2up.appointment.domain.AppointmentPhase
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class AppointmentEditViewModelTest {

    /** 서울 기준 2026-12-09 12:00. */
    private val clock = Clock.fixed(Instant.parse("2026-12-09T03:00:00Z"), ZoneOffset.UTC)
    private val editRepository = FakeEditRepository()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun create() = AppointmentEditViewModel(null, FakeDetailRepository(null), editRepository, clock)

    private fun edit(repository: FakeDetailRepository = FakeDetailRepository(detail(id = 7))) =
        AppointmentEditViewModel(7, repository, editRepository, clock)

    @Test
    fun 새_약속은_내일_저녁_7시로_시작한다() {
        val state = create().uiState.value

        assertFalse(state.isEdit)
        assertEquals(LocalDate.of(2026, 12, 10), state.date)
        assertEquals(LocalTime.of(19, 0), state.time)
        assertFalse(state.canSave)
    }

    @Test
    fun 이름과_시각을_정해_만들면_서울_시각을_UTC로_보내고_새_약속_ID를_돌려준다() {
        val viewModel = create()
        viewModel.onTitleChange("  기말 끝나고 저녁 ")
        viewModel.onTimeChange(LocalTime.of(18, 30))

        viewModel.save()

        assertEquals("기말 끝나고 저녁" to Instant.parse("2026-12-10T09:30:00Z"), editRepository.created)
        assertEquals(AppointmentEditResult.Created(42), viewModel.uiState.value.result)
    }

    @Test
    fun 지금보다_앞의_시각이면_저장하지_않고_안내한다() {
        val viewModel = create()
        viewModel.onTitleChange("점심")
        viewModel.onDateChange(LocalDate.of(2026, 12, 9))
        viewModel.onTimeChange(LocalTime.of(11, 0))

        viewModel.save()

        assertTrue(viewModel.uiState.value.isPastTime)
        assertTrue(editRepository.calls.isEmpty())
    }

    @Test
    fun 이름은_최대_길이까지만_받는다() {
        val viewModel = create()

        viewModel.onTitleChange("가".repeat(APPOINTMENT_TITLE_MAX_LENGTH + 5))

        assertEquals(APPOINTMENT_TITLE_MAX_LENGTH, viewModel.uiState.value.title.length)
    }

    @Test
    fun 수정_모드는_기존_이름과_서울_시각을_채운다() {
        val state = edit().uiState.value

        assertTrue(state.isEdit)
        assertEquals(UiState.Success(Unit), state.form)
        assertEquals("저녁", state.title)
        assertEquals(LocalDate.of(2026, 12, 14), state.date)
        assertEquals(LocalTime.of(19, 0), state.time)
    }

    @Test
    fun 수정하면_같은_약속을_고치고_화면을_닫는다() {
        val viewModel = edit()
        viewModel.onTitleChange("송년회")

        viewModel.save()

        assertEquals(Triple(7L, "송년회", Instant.parse("2026-12-14T10:00:00Z")), editRepository.updated)
        assertEquals(AppointmentEditResult.Updated, viewModel.uiState.value.result)
    }

    @Test
    fun 주선자가_아니거나_지난_약속은_고칠_수_없다() {
        val notHost = edit(FakeDetailRepository(detail(id = 7, isHost = false)))
        val past = edit(FakeDetailRepository(detail(id = 7, phase = AppointmentPhase.PAST)))

        assertEquals(UiState.Error(R.string.appointment_edit_unavailable), notHost.uiState.value.form)
        assertEquals(UiState.Error(R.string.appointment_edit_unavailable), past.uiState.value.form)
    }

    @Test
    fun 없는_약속이면_찾을_수_없다고_보인다() {
        val viewModel = edit(FakeDetailRepository(null))

        assertEquals(UiState.Error(R.string.appointment_not_found), viewModel.uiState.value.form)
    }

    @Test
    fun 약속을_취소하면_화면을_닫는다() {
        val viewModel = edit()

        viewModel.cancelAppointment()

        assertEquals(listOf("cancel 7"), editRepository.calls)
        assertEquals(AppointmentEditResult.Canceled, viewModel.uiState.value.result)
    }

    @Test
    fun 이미_취소된_약속이면_전용_문구를_보인다() {
        val viewModel = edit()
        editRepository.failure = AppError(AppError.Kind.CONFLICT, code = AppointmentErrorCode.CANCELED)

        viewModel.save()

        val state = viewModel.uiState.value
        assertEquals(R.string.appointment_already_canceled, state.errorRes)
        assertFalse(state.isSubmitting)
        assertNull(state.result)
    }

    @Test
    fun 네트워크_오류면_연결_확인_문구를_보이고_입력은_그대로_둔다() {
        val viewModel = create()
        viewModel.onTitleChange("저녁")
        editRepository.failure = IOException()

        viewModel.save()

        assertEquals(R.string.common_error_network, viewModel.uiState.value.errorRes)
        assertEquals("저녁", viewModel.uiState.value.title)
    }
}
