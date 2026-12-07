package com.meowl.was2up.auth.ui

import com.meowl.was2up.R
import com.meowl.was2up.auth.domain.HomeAddress
import com.meowl.was2up.auth.domain.NICKNAME_MAX_LENGTH
import com.meowl.was2up.auth.domain.NicknameTakenException
import com.meowl.was2up.auth.domain.ProfileRepository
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

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileSetupViewModelTest {

    private val home = HomeAddress(address = "서울 동작구 흑석로 84", lat = 37.5048, lng = 126.9570)
    private val repository = RecordingRepository()
    private lateinit var viewModel: ProfileSetupViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = ProfileSetupViewModel(repository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun 닉네임과_집_주소가_모두_있어야_저장할_수_있다() {
        assertFalse(viewModel.uiState.value.canSave)

        viewModel.onNicknameChange("예슬")
        assertFalse(viewModel.uiState.value.canSave)

        viewModel.onHomeAddressSelected(home)
        assertTrue(viewModel.uiState.value.canSave)
    }

    @Test
    fun 공백만_있는_닉네임은_저장할_수_없다() {
        viewModel.onNicknameChange("   ")
        viewModel.onHomeAddressSelected(home)

        assertFalse(viewModel.uiState.value.canSave)
    }

    @Test
    fun 닉네임은_최대_길이까지만_입력된다() {
        viewModel.onNicknameChange("가".repeat(NICKNAME_MAX_LENGTH + 5))

        assertEquals(NICKNAME_MAX_LENGTH, viewModel.uiState.value.nickname.length)
    }

    @Test
    fun 저장할_때_닉네임_앞뒤_공백을_지운다() {
        viewModel.onNicknameChange("  예슬 ")
        viewModel.onHomeAddressSelected(home)

        viewModel.save()

        assertEquals("예슬" to home, repository.saved)
        assertTrue(viewModel.uiState.value.isSaved)
    }

    @Test
    fun 닉네임이_겹치면_닉네임_칸에_오류를_보이고_고치면_지운다() {
        repository.failure = NicknameTakenException()
        viewModel.onNicknameChange("중복")
        viewModel.onHomeAddressSelected(home)

        viewModel.save()

        assertEquals(R.string.profile_nickname_taken, viewModel.uiState.value.nicknameErrorRes)
        assertFalse(viewModel.uiState.value.isSaved)

        viewModel.onNicknameChange("예슬")

        assertNull(viewModel.uiState.value.nicknameErrorRes)
    }

    private class RecordingRepository : ProfileRepository {
        var saved: Pair<String, HomeAddress>? = null
        var failure: Exception? = null

        override suspend fun updateProfile(nickname: String, home: HomeAddress) {
            failure?.let { throw it }
            saved = nickname to home
        }
    }
}
