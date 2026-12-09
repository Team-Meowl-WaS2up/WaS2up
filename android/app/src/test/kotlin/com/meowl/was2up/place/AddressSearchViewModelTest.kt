package com.meowl.was2up.place

import com.meowl.was2up.R
import com.meowl.was2up.common.ui.UiState
import com.meowl.was2up.recommendation.LatLng
import com.meowl.was2up.recommendation.kakao.AddressSearchClient
import com.meowl.was2up.recommendation.kakao.KakaoApiException
import com.meowl.was2up.recommendation.kakao.PlaceResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AddressSearchViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private class FakeClient(var failure: Throwable? = null, var found: List<PlaceResult> = emptyList()) : AddressSearchClient {
        val queries = mutableListOf<String>()

        override suspend fun search(query: String, near: LatLng?, limit: Int): List<PlaceResult> {
            queries += query
            failure?.let { throw it }
            return found
        }
    }

    private val place = PlaceResult("중앙대학교", "서울 동작구 흑석로 84", LatLng(37.5048, 126.9570))

    private fun TestScope.type(vm: AddressSearchViewModel, text: String) {
        vm.onQueryChange(text)
        advanceTimeBy(SEARCH_DEBOUNCE_MS + 1)
        advanceUntilIdle()
    }

    @Test
    fun `두 글자 미만이면 검색하지 않는다`() = runTest(dispatcher) {
        val client = FakeClient()
        val vm = AddressSearchViewModel(client)
        type(vm, "흑")
        assertTrue(client.queries.isEmpty())
        assertNull(vm.uiState.value.results)
    }

    @Test
    fun `입력을 멈추면 한 번만 검색해 결과를 보인다`() = runTest(dispatcher) {
        val client = FakeClient(found = listOf(place))
        val vm = AddressSearchViewModel(client)

        vm.onQueryChange("흑석")
        vm.onQueryChange("흑석로")
        vm.onQueryChange("흑석로 84")
        advanceTimeBy(SEARCH_DEBOUNCE_MS + 1)
        advanceUntilIdle()

        assertEquals(listOf("흑석로 84"), client.queries)
        assertEquals(UiState.Success(listOf(place)), vm.uiState.value.results)
    }

    @Test
    fun `결과가 없으면 Empty다`() = runTest(dispatcher) {
        val vm = AddressSearchViewModel(FakeClient(found = emptyList()))
        type(vm, "없는곳")
        assertEquals(UiState.Empty, vm.uiState.value.results)
    }

    @Test
    fun `오프라인이면 연결 확인 문구를 보이고 다시 시도하면 성공한다`() = runTest(dispatcher) {
        val client = FakeClient(failure = KakaoApiException(0, "offline"))
        val vm = AddressSearchViewModel(client)
        type(vm, "흑석로")
        assertEquals(UiState.Error(R.string.common_error_network), vm.uiState.value.results)

        client.failure = null
        client.found = listOf(place)
        vm.retry()
        advanceUntilIdle()

        assertEquals(UiState.Success(listOf(place)), vm.uiState.value.results)
    }

    @Test
    fun `검색어를 다시 짧게 지우면 결과도 지운다`() = runTest(dispatcher) {
        val vm = AddressSearchViewModel(FakeClient(found = listOf(place)))
        type(vm, "흑석로")
        type(vm, "흑")
        assertNull(vm.uiState.value.results)
    }

    @Test
    fun `결과를 집 주소 문구로 바꾼다`() {
        assertEquals("서울 동작구 흑석로 84", place.displayAddress())
        assertEquals("강남역", PlaceResult("강남역", "", LatLng(0.0, 0.0)).displayAddress())
    }
}
