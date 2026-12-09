package com.meowl.was2up.appointment.ui

import com.meowl.was2up.R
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class AppointmentDetailViewModelTest {

    private val editRepository = FakeEditRepository()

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
        val viewModel = AppointmentDetailViewModel(1, repository, editRepository)

        repository.detail = detail(title = "송년회")
        viewModel.refresh()

        assertEquals(UiState.Success(detail(title = "송년회")), viewModel.uiState.value)
    }

    @Test
    fun 새로_불러오다_실패하면_오류를_보인다() {
        val repository = FakeDetailRepository(detail())
        val viewModel = AppointmentDetailViewModel(1, repository, editRepository)

        repository.failure = IOException()
        viewModel.refresh()

        assertEquals(UiState.Error(R.string.common_error_network), viewModel.uiState.value)
    }

    @Test
    fun 지난_약속을_삭제하면_삭제됨_상태가_되고_더_불러오지_않는다() {
        val repository = FakeDetailRepository(detail(phase = AppointmentPhase.PAST))
        val viewModel = AppointmentDetailViewModel(1, repository, editRepository)

        viewModel.delete()
        viewModel.refresh()

        assertEquals(listOf("delete 1"), editRepository.calls)
        assertTrue(viewModel.actionState.value.isDeleted)
        assertEquals(1, repository.requests)
    }

    @Test
    fun 예정_약속이라_삭제할_수_없으면_먼저_취소하라고_안내한다() {
        val viewModel = AppointmentDetailViewModel(1, FakeDetailRepository(detail()), editRepository)
        editRepository.failure = AppError(AppError.Kind.CONFLICT, code = AppointmentErrorCode.NOT_DELETABLE)

        viewModel.delete()

        val state = viewModel.actionState.value
        assertEquals(R.string.appointment_not_deletable, state.errorRes)
        assertFalse(state.isDeleted)
        assertFalse(state.isDeleting)
    }
}
