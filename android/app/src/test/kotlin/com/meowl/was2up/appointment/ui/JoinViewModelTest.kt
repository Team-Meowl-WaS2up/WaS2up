package com.meowl.was2up.appointment.ui

import com.meowl.was2up.R
import com.meowl.was2up.common.network.AppError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class JoinViewModelTest {
    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun 코드로_들어가면_약속_ID를_돌려준다() {
        val participants = FakeParticipantRepository().apply { joinResult = Result.success(7L) }

        val vm = JoinViewModel("abc123", participants)

        assertEquals(listOf("abc123"), participants.joinedCodes)
        assertEquals(JoinUiState.Joined(7L), vm.uiState.value)
    }

    @Test
    fun 없는_코드면_링크가_올바르지_않다고_알린다() {
        val participants = FakeParticipantRepository().apply {
            joinResult = Result.failure(AppError(AppError.Kind.NOT_FOUND, code = "INVITE_CODE_NOT_FOUND"))
        }

        val vm = JoinViewModel("nope", participants)

        assertEquals(JoinUiState.Failed(R.string.join_not_found), vm.uiState.value)
    }

    @Test
    fun 취소된_약속이면_들어갈_수_없다고_알린다() {
        val participants = FakeParticipantRepository().apply {
            joinResult = Result.failure(AppError(AppError.Kind.CONFLICT, code = "APPOINTMENT_CANCELED"))
        }

        val vm = JoinViewModel("x", participants)

        assertEquals(JoinUiState.Failed(R.string.join_unavailable), vm.uiState.value)
    }

    @Test
    fun 다시_시도하면_성공할_수_있다() {
        val participants = FakeParticipantRepository().apply {
            joinResult = Result.failure(AppError(AppError.Kind.NETWORK))
        }
        val vm = JoinViewModel("x", participants)
        participants.joinResult = Result.success(9L)

        vm.join()

        assertEquals(JoinUiState.Joined(9L), vm.uiState.value)
    }
}
