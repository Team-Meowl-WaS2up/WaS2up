package com.meowl.was2up.appointment.ui

import com.meowl.was2up.R
import com.meowl.was2up.appointment.domain.AppointmentDetail
import com.meowl.was2up.appointment.domain.AppointmentFilter
import com.meowl.was2up.appointment.domain.AppointmentPhase
import com.meowl.was2up.appointment.domain.AppointmentRepository
import com.meowl.was2up.appointment.domain.AppointmentSummary
import com.meowl.was2up.common.ui.UiState
import kotlinx.coroutines.CompletableDeferred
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
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun 처음에는_예정_약속을_불러온다() {
        val repository = FakeRepository()
        val viewModel = HomeViewModel(repository)

        assertEquals(listOf(AppointmentFilter.UPCOMING), repository.requested)
        assertEquals(listOf(1L), viewModel.shownIds())
    }

    @Test
    fun 지난_약속_탭을_고르면_지난_약속을_불러온다() {
        val repository = FakeRepository()
        val viewModel = HomeViewModel(repository)

        viewModel.selectFilter(AppointmentFilter.PAST)

        assertEquals(AppointmentFilter.PAST, viewModel.uiState.value.filter)
        assertEquals(listOf(2L, 3L), viewModel.shownIds())
    }

    @Test
    fun 같은_탭을_다시_고르면_다시_불러오지_않는다() {
        val repository = FakeRepository()
        val viewModel = HomeViewModel(repository)

        viewModel.selectFilter(AppointmentFilter.UPCOMING)

        assertEquals(listOf(AppointmentFilter.UPCOMING), repository.requested)
    }

    @Test
    fun 약속이_없으면_빈_상태다() {
        val viewModel = HomeViewModel(FakeRepository(upcoming = emptyList()))

        assertEquals(UiState.Empty, viewModel.uiState.value.appointments)
    }

    @Test
    fun 네트워크_오류면_연결_확인_문구를_보이고_다시_시도하면_불러온다() {
        val repository = FakeRepository().apply { failure = IOException() }
        val viewModel = HomeViewModel(repository)

        assertEquals(UiState.Error(R.string.common_error_network), viewModel.uiState.value.appointments)

        repository.failure = null
        viewModel.load()

        assertEquals(listOf(1L), viewModel.shownIds())
    }

    @Test
    fun 탭을_빨리_바꾸면_앞_탭의_늦은_응답이_목록을_덮지_않는다() {
        val slowUpcoming = CompletableDeferred<Unit>()
        val repository = FakeRepository().apply { gate = slowUpcoming }
        val viewModel = HomeViewModel(repository)

        repository.gate = null
        viewModel.selectFilter(AppointmentFilter.PAST)
        slowUpcoming.complete(Unit)

        assertEquals(listOf(2L, 3L), viewModel.shownIds())
    }

    @Test
    fun 돌아와서_새로_불러오는_동안_보이던_목록을_그대로_둔다() {
        val slow = CompletableDeferred<Unit>()
        val repository = FakeRepository()
        val viewModel = HomeViewModel(repository)

        repository.gate = slow
        viewModel.refresh()

        assertEquals(listOf(1L), viewModel.shownIds())
        slow.complete(Unit)
        assertEquals(2, repository.requested.size)
    }

    private fun HomeViewModel.shownIds(): List<Long> {
        val state = uiState.value.appointments
        check(state is UiState.Success) { "expected Success but was $state" }
        return state.data.map { it.id }
    }

    private class FakeRepository(
        private val upcoming: List<AppointmentSummary> = listOf(summary(1, AppointmentPhase.UPCOMING)),
        private val past: List<AppointmentSummary> = listOf(
            summary(2, AppointmentPhase.CANCELED),
            summary(3, AppointmentPhase.PAST),
        ),
    ) : AppointmentRepository {
        val requested = mutableListOf<AppointmentFilter>()
        var failure: Exception? = null

        /** 값이 있으면 응답을 이 신호가 올 때까지 미룬다. */
        var gate: CompletableDeferred<Unit>? = null

        override suspend fun getAppointments(filter: AppointmentFilter): List<AppointmentSummary> {
            requested += filter
            gate?.await()
            failure?.let { throw it }
            return when (filter) {
                AppointmentFilter.UPCOMING -> upcoming
                AppointmentFilter.PAST -> past
            }
        }

        override suspend fun getAppointment(id: Long): AppointmentDetail = error("not used")
    }

    private companion object {
        fun summary(id: Long, phase: AppointmentPhase) = AppointmentSummary(
            id = id,
            title = "약속 $id",
            startsAt = Instant.parse("2026-12-14T10:00:00Z"),
            phase = phase,
            keywords = emptyList(),
            participantCount = 2,
            hostNickname = "주선자",
        )
    }
}
