package com.meowl.was2up.appointment.ui

import com.meowl.was2up.R
import com.meowl.was2up.appointment.domain.AppointmentDetail
import com.meowl.was2up.appointment.domain.AppointmentPhase
import com.meowl.was2up.appointment.domain.KEYWORD_MAX_LENGTH
import com.meowl.was2up.appointment.domain.MY_KEYWORDS_MAX
import com.meowl.was2up.appointment.domain.MyParticipationRepository
import com.meowl.was2up.appointment.domain.Participant
import com.meowl.was2up.appointment.domain.StartPoint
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

@OptIn(ExperimentalCoroutinesApi::class)
class DepartureViewModelTest {

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private val home = StartPoint(label = null, address = "서울 동작구", lat = 37.5, lng = 126.95)
    private val school = StartPoint(label = "중앙대학교", address = "흑석로 84", lat = 37.5048, lng = 126.957)

    private fun appointment(myStart: StartPoint? = null, myKeywords: List<String> = emptyList()) =
        detail(id = 7).copy(
            participants = listOf(
                Participant(1, "예슬", isHost = true, start = null, keywords = emptyList()),
                Participant(2, "은송", isHost = false, start = myStart, keywords = myKeywords, isMe = true),
            ),
        )

    private class FakeMine(var home: StartPoint?) : MyParticipationRepository {
        var homeFailure: Exception? = null
        var saveFailure: Exception? = null
        var saved: Pair<StartPoint?, List<String>>? = null

        override suspend fun getMyHome(): StartPoint? {
            homeFailure?.let { throw it }
            return home
        }

        override suspend fun updateMine(appointmentId: Long, start: StartPoint?, keywords: List<String>): AppointmentDetail {
            saveFailure?.let { throw it }
            saved = start to keywords
            return detail(id = appointmentId)
        }
    }

    private val mine = FakeMine(home)

    private fun viewModel(appointment: AppointmentDetail = appointment()) =
        DepartureViewModel(7, FakeDetailRepository(appointment), mine)

    @Test
    fun 내_출발지와_키워드를_채운다() {
        val state = viewModel(appointment(myStart = school, myKeywords = listOf("초밥"))).uiState.value

        assertEquals(UiState.Success(Unit), state.form)
        assertEquals(school, state.start)
        assertEquals(listOf("초밥"), state.keywords)
        assertEquals(home, state.home)
    }

    @Test
    fun 집에서_출발을_고르면_주소는_빼고_집_좌표만_출발지가_된다() {
        val viewModel = viewModel()

        viewModel.useHome()

        assertEquals(StartPoint(label = null, address = null, lat = home.lat, lng = home.lng), viewModel.uiState.value.start)
        assertTrue(viewModel.uiState.value.isStartHome)
    }

    @Test
    fun 집을_못_불러와도_화면은_열리고_집_버튼만_빠진다() {
        mine.homeFailure = IOException()

        val state = viewModel().uiState.value

        assertEquals(UiState.Success(Unit), state.form)
        assertNull(state.home)
    }

    @Test
    fun 키워드는_앞뒤_공백을_빼고_같은_것은_한_번만_넣는다() {
        val viewModel = viewModel(appointment(myKeywords = listOf("초밥")))

        viewModel.onKeywordInputChange("  초밥 ")
        assertFalse(viewModel.uiState.value.canAddKeyword)

        viewModel.onKeywordInputChange(" 마라탕 ")
        viewModel.addKeyword()

        assertEquals(listOf("초밥", "마라탕"), viewModel.uiState.value.keywords)
        assertEquals("", viewModel.uiState.value.keywordInput)
    }

    @Test
    fun 키워드는_최대_개수까지만_넣고_길이도_자른다() {
        val viewModel = viewModel()
        repeat(MY_KEYWORDS_MAX + 1) { viewModel.addSuggestion(SUGGESTED_KEYWORDS[it]) }

        viewModel.onKeywordInputChange("가".repeat(KEYWORD_MAX_LENGTH + 3))

        assertEquals(MY_KEYWORDS_MAX, viewModel.uiState.value.keywords.size)
        assertEquals(KEYWORD_MAX_LENGTH, viewModel.uiState.value.keywordInput.length)
        assertFalse(viewModel.uiState.value.canAddKeyword)
        assertTrue(viewModel.uiState.value.suggestions.isEmpty())
    }

    @Test
    fun 저장하면_고른_출발지와_키워드를_보내고_화면을_닫는다() {
        val viewModel = viewModel(appointment(myKeywords = listOf("초밥")))
        viewModel.onStartSelected(school)
        viewModel.removeKeyword("초밥")
        viewModel.addSuggestion("한식")

        viewModel.save()

        assertEquals(school to listOf("한식"), mine.saved)
        assertTrue(viewModel.uiState.value.isSaved)
    }

    @Test
    fun 출발지를_비우고_저장하면_null을_보낸다() {
        val viewModel = viewModel(appointment(myStart = school))

        viewModel.clearStart()
        viewModel.save()

        assertEquals(null to emptyList<String>(), mine.saved)
    }

    @Test
    fun 저장이_실패하면_문구를_보이고_입력은_그대로_둔다() {
        val viewModel = viewModel()
        viewModel.useHome()
        mine.saveFailure = IOException()

        viewModel.save()

        val state = viewModel.uiState.value
        assertEquals(R.string.common_error_network, state.errorRes)
        assertTrue(state.isStartHome)
        assertFalse(state.isSaved)
    }

    @Test
    fun 지난_약속이면_바꿀_수_없다() {
        val state = viewModel(appointment().copy(phase = AppointmentPhase.PAST)).uiState.value

        assertEquals(UiState.Error(R.string.departure_unavailable), state.form)
    }
}
