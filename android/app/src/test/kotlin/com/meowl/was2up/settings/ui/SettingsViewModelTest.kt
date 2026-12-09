package com.meowl.was2up.settings.ui

import com.meowl.was2up.R
import com.meowl.was2up.auth.domain.HomeAddress
import com.meowl.was2up.auth.domain.NicknameTakenException
import com.meowl.was2up.common.ui.UiState
import com.meowl.was2up.settings.domain.AccountProfile
import com.meowl.was2up.settings.domain.AccountRepository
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

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private val home = HomeAddress("서울 동작구 흑석로 84", 37.5048, 126.957)
    private val office = HomeAddress("서울 중구 세종대로 110", 37.5663, 126.9779)

    private class FakeAccount(var profile: AccountProfile) : AccountRepository {
        var failure: Exception? = null
        val calls = mutableListOf<String>()
        var updated: Pair<String, HomeAddress>? = null

        override suspend fun getProfile(): AccountProfile {
            failure?.let { throw it }
            return profile
        }

        override suspend fun updateProfile(nickname: String, home: HomeAddress) {
            failure?.let { throw it }
            updated = nickname to home
        }

        override suspend fun logout() {
            calls += "logout"
        }

        override suspend fun withdraw() {
            calls += "withdraw"
            failure?.let { throw it }
        }
    }

    private val account = FakeAccount(AccountProfile(nickname = "예슬", home = home))

    @Test
    fun 내_프로필을_채우고_바뀐_것이_없으면_저장할_수_없다() {
        val state = SettingsViewModel(account).uiState.value

        assertEquals(UiState.Success(Unit), state.profile)
        assertEquals("예슬", state.nickname)
        assertEquals(home, state.home)
        assertFalse(state.canSave)
    }

    @Test
    fun 닉네임과_집을_바꿔_저장하면_저장했다고_보인다() {
        val viewModel = SettingsViewModel(account)
        viewModel.onNicknameChange(" 예슬2 ")
        viewModel.onHomeSelected(office)

        viewModel.saveProfile()

        assertEquals("예슬2" to office, account.updated)
        val state = viewModel.uiState.value
        assertTrue(state.justSaved)
        assertFalse(state.canSave)
    }

    @Test
    fun 닉네임이_겹치면_닉네임_칸에_안내한다() {
        val viewModel = SettingsViewModel(account)
        viewModel.onNicknameChange("은송")
        account.failure = NicknameTakenException()

        viewModel.saveProfile()

        assertEquals(R.string.profile_nickname_taken, viewModel.uiState.value.nicknameErrorRes)
        assertFalse(viewModel.uiState.value.justSaved)
    }

    @Test
    fun 프로필을_못_불러오면_오류와_다시_시도를_보인다() {
        account.failure = IOException()

        val viewModel = SettingsViewModel(account)

        assertEquals(UiState.Error(R.string.common_error_network), viewModel.uiState.value.profile)
    }

    @Test
    fun 로그아웃과_탈퇴는_계정_저장소에_맡긴다() {
        val viewModel = SettingsViewModel(account)

        viewModel.logout()

        assertEquals(listOf("logout"), account.calls)
        assertTrue(viewModel.uiState.value.isLeaving)
    }

    @Test
    fun 탈퇴가_실패하면_다시_누를_수_있고_문구를_보인다() {
        val viewModel = SettingsViewModel(account)
        account.failure = IOException()

        viewModel.withdraw()

        val state = viewModel.uiState.value
        assertEquals(listOf("withdraw"), account.calls)
        assertFalse(state.isLeaving)
        assertEquals(R.string.common_error_network, state.errorRes)
    }

    @Test
    fun 고치기_시작하면_저장_안내와_오류를_지운다() {
        val viewModel = SettingsViewModel(account)
        viewModel.onNicknameChange("예슬2")
        viewModel.saveProfile()

        viewModel.onNicknameChange("예슬3")

        assertFalse(viewModel.uiState.value.justSaved)
        assertNull(viewModel.uiState.value.errorRes)
    }
}
