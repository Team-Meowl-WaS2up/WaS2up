package com.meowl.was2up.auth.ui

import com.meowl.was2up.R
import com.meowl.was2up.auth.domain.AuthRepository
import com.meowl.was2up.auth.domain.LoginCanceledException
import com.meowl.was2up.auth.domain.LoginResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(login: suspend () -> LoginResult) = LoginViewModel(
        object : AuthRepository {
            override suspend fun loginWithKakao(): LoginResult = login()
        },
    )

    @Test
    fun 새_사용자면_프로필_입력으로_간다() {
        val viewModel = viewModel { LoginResult(isNewUser = true) }

        viewModel.login()

        assertEquals(LoginDestination.PROFILE_SETUP, viewModel.uiState.value.destination)
    }

    @Test
    fun 기존_사용자면_홈으로_간다() {
        val viewModel = viewModel { LoginResult(isNewUser = false) }

        viewModel.login()

        assertEquals(LoginDestination.HOME, viewModel.uiState.value.destination)
    }

    @Test
    fun 이동한_뒤에는_목적지를_비워_다시_이동하지_않는다() {
        val viewModel = viewModel { LoginResult(isNewUser = false) }
        viewModel.login()

        viewModel.onNavigated()

        assertNull(viewModel.uiState.value.destination)
    }

    @Test
    fun 로그인을_취소하면_오류_없이_로그인_화면에_머문다() {
        val viewModel = viewModel { throw LoginCanceledException() }

        viewModel.login()

        assertEquals(LoginUiState(), viewModel.uiState.value)
    }

    @Test
    fun 네트워크_오류면_연결_확인_문구를_보인다() {
        val viewModel = viewModel { throw IOException() }

        viewModel.login()

        val state = viewModel.uiState.value
        assertEquals(R.string.common_error_network, state.errorRes)
        assertFalse(state.isLoading)
        assertNull(state.destination)
    }
}
