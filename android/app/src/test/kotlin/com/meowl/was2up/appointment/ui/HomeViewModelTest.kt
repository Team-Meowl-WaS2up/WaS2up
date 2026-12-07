package com.meowl.was2up.appointment.ui

import com.meowl.was2up.R
import com.meowl.was2up.appointment.NOW
import com.meowl.was2up.appointment.appointment
import com.meowl.was2up.appointment.domain.Appointment
import com.meowl.was2up.appointment.domain.AppointmentRepository
import com.meowl.was2up.appointment.domain.AppointmentStatus
import com.meowl.was2up.common.ui.UiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.time.Clock
import java.time.Duration
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    private val clock = Clock.fixed(NOW, ZoneOffset.UTC)

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun 예정_탭은_다가오는_약속만_가까운_순으로_보인다() {
        val viewModel = HomeViewModel(
            FakeRepository(
                appointment(id = 1, startsIn = Duration.ofDays(5)),
                appointment(id = 2, startsIn = Duration.ofDays(-1)),
                appointment(id = 3, startsIn = Duration.ofDays(2)),
                appointment(id = 4, startsIn = Duration.ofDays(3), status = AppointmentStatus.CANCELED),
            ),
            clock,
        )

        assertEquals(listOf(3L, 1L), viewModel.shownIds())
    }

    @Test
    fun 지난_탭은_지난_약속과_취소된_약속을_최근_순으로_보인다() {
        val viewModel = HomeViewModel(
            FakeRepository(
                appointment(id = 1, startsIn = Duration.ofDays(-10)),
                appointment(id = 2, startsIn = Duration.ofDays(-1)),
                appointment(id = 3, startsIn = Duration.ofDays(2)),
                appointment(id = 4, startsIn = Duration.ofDays(3), status = AppointmentStatus.CANCELED),
            ),
            clock,
        )

        viewModel.selectTab(HomeTab.PAST)

        assertEquals(listOf(4L, 2L, 1L), viewModel.shownIds())
    }

    @Test
    fun 탭에_해당하는_약속이_없으면_빈_상태다() {
        val viewModel = HomeViewModel(FakeRepository(appointment(id = 1, startsIn = Duration.ofDays(-1))), clock)

        assertEquals(UiState.Empty, viewModel.uiState.value.appointments)
    }

    @Test
    fun 네트워크_오류면_연결_확인_문구를_보이고_다시_시도하면_불러온다() {
        val repository = FakeRepository(appointment(id = 1)).apply { failure = IOException() }
        val viewModel = HomeViewModel(repository, clock)

        assertEquals(UiState.Error(R.string.common_error_network), viewModel.uiState.value.appointments)

        repository.failure = null
        viewModel.load()

        assertEquals(listOf(1L), viewModel.shownIds())
    }

    private fun HomeViewModel.shownIds(): List<Long> {
        val state = uiState.value.appointments
        check(state is UiState.Success) { "expected Success but was $state" }
        return state.data.map { it.appointment.id }
    }

    private class FakeRepository(vararg appointments: Appointment) : AppointmentRepository {
        private val appointments = appointments.toList()
        var failure: Exception? = null

        override suspend fun getAppointments(): List<Appointment> {
            failure?.let { throw it }
            return appointments
        }

        override suspend fun getAppointment(id: Long): Appointment = appointments.first { it.id == id }
    }
}
