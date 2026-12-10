package com.meowl.was2up.recommendation.kakao

import com.meowl.was2up.recommendation.LatLng
import com.meowl.was2up.recommendation.PlaceSearchException
import kotlinx.coroutines.runBlocking
import java.io.IOException
import java.net.URLDecoder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class KakaoLocalClientTest {
    private class FakeTransport(private val responder: (String) -> HttpResponse) : HttpTransport {
        val urls = mutableListOf<String>()
        val headers = mutableListOf<Map<String, String>>()
        override fun get(url: String, headers: Map<String, String>): HttpResponse {
            urls += url
            this.headers += headers
            return responder(url)
        }
    }

    private fun client(t: HttpTransport) = KakaoLocalClient("TEST_KEY", t, "https://example.test")
    private fun params(url: String) = url.substringAfter("?").split("&")
        .associate { it.substringBefore("=") to URLDecoder.decode(it.substringAfter("="), "UTF-8") }

    private val stationJson = """
        {"meta":{"total_count":2},"documents":[
          {"place_name":"강남역 2호선","category_name":"교통,수송 > 지하철","address_name":"서울 강남구","x":"127.0276","y":"37.4979","distance":"10"},
          {"place_name":"역삼역 2호선","category_name":"교통,수송 > 지하철","address_name":"서울 강남구","x":"127.0364","y":"37.5006"}
        ]}
    """.trimIndent()

    @Test
    fun 역_검색은_SW8과_x가_경도_y가_위도인_요청을_보내고_결과를_파싱한다() {
        val t = FakeTransport { HttpResponse(200, stationJson) }
        val stations = runBlocking { client(t).searchStations(LatLng(lat = 37.5, lng = 127.0), 3_000, 15) }

        val p = params(t.urls.single())
        assertEquals("SW8", p["category_group_code"])
        assertEquals("127.0", p["x"])
        assertEquals("37.5", p["y"])
        assertEquals("3000", p["radius"])
        assertEquals("distance", p["sort"])
        assertEquals("KakaoAK TEST_KEY", t.headers.single()["Authorization"])
        assertTrue(t.urls.single().startsWith("https://example.test/v2/local/search/category.json?"))

        assertEquals(listOf("강남역 2호선", "역삼역 2호선"), stations.map { it.name })
        assertEquals(LatLng(lat = 37.4979, lng = 127.0276), stations.first().location)
    }

    @Test
    fun 음식점의_위치와_주소와_장소_링크도_돌려준다() {
        val body = """{"meta":{"total_count":1},"documents":[
            {"place_name":"스시집","category_name":"음식점 > 일식","address_name":"서울 은평구 수색동 1","road_address_name":"서울 은평구 수색로 256","place_url":"http://place.map.kakao.com/123","x":"126.8956","y":"37.5808"}]}"""
        val t = FakeTransport { HttpResponse(200, body) }
        val r = runBlocking { client(t).searchRestaurants(LatLng(37.5, 127.0), 500, "초밥") }.restaurants.single()

        assertEquals(LatLng(37.5808, 126.8956), r.location)
        assertEquals("서울 은평구 수색로 256", r.address)
        assertEquals("http://place.map.kakao.com/123", r.placeUrl)
    }

    @Test
    fun 음식점의_도로명_주소가_없으면_지번_주소를_쓰고_좌표가_깨지면_위치는_없다() {
        val body = """{"meta":{"total_count":1},"documents":[
            {"place_name":"스시집","category_name":"","address_name":"서울 은평구 수색동 1","road_address_name":"","x":"","y":"abc"}]}"""
        val t = FakeTransport { HttpResponse(200, body) }
        val r = runBlocking { client(t).searchRestaurants(LatLng(37.5, 127.0), 500, "초밥") }.restaurants.single()

        assertEquals(null, r.location)
        assertEquals("서울 은평구 수색동 1", r.address)
    }

    @Test
    fun 지도에서_누른_가게는_ID가_같은_가게를_위치_근처_검색에서_찾는다() {
        val body = """{"meta":{"total_count":2},"documents":[
            {"id":"111","place_name":"옆집","category_name":"음식점 > 한식","address_name":"서울 1","x":"126.8957","y":"37.5809"},
            {"id":"222","place_name":"스시집","category_name":"음식점 > 일식 > 초밥","address_name":"서울 2","road_address_name":"서울 은평구 수색로 256","place_url":"http://place.map.kakao.com/222","x":"126.8956","y":"37.5808"}]}"""
        val t = FakeTransport { HttpResponse(200, body) }

        val r = runBlocking { client(t).findPlace("222", LatLng(37.5808, 126.8956)) }

        val p = params(t.urls.single())
        assertEquals("FD6", p["category_group_code"])
        assertEquals("distance", p["sort"])
        assertEquals("스시집", r?.name)
        assertEquals("서울 은평구 수색로 256", r?.address)
        assertEquals("http://place.map.kakao.com/222", r?.placeUrl)
        assertEquals(LatLng(37.5808, 126.8956), r?.location)
    }

    @Test
    fun 음식점에서_못_찾으면_카페에서_찾고_둘_다_없으면_null이다() {
        val food = """{"meta":{},"documents":[{"id":"1","place_name":"다른집","x":"127.0","y":"37.5"}]}"""
        val cafe = """{"meta":{},"documents":[{"id":"9","place_name":"카페집","category_name":"음식점 > 카페","x":"127.0","y":"37.5"}]}"""
        val t = FakeTransport { url -> HttpResponse(200, if ("CE7" in url) cafe else food) }

        assertEquals("카페집", runBlocking { client(t).findPlace("9", LatLng(37.5, 127.0)) }?.name)
        assertEquals(2, t.urls.size)
        assertEquals(null, runBlocking { client(t).findPlace("404", LatLng(37.5, 127.0)) })
        assertEquals(null, runBlocking { client(t).findPlace(" ", LatLng(37.5, 127.0)) })
    }

    @Test
    fun 음식점_검색은_FD6과_키워드를_보내고_전체_일치_수를_돌려준다() {
        val body = """{"meta":{"total_count":37},"documents":[
            {"place_name":"스시집","category_name":"음식점 > 일식 > 초밥","address_name":"","x":"127.0","y":"37.5"}]}"""
        val t = FakeTransport { HttpResponse(200, body) }
        val r = runBlocking { client(t).searchRestaurants(LatLng(37.5, 127.0), 500, "초밥") }

        val p = params(t.urls.single())
        assertEquals("FD6", p["category_group_code"])
        assertEquals("초밥", p["query"])
        assertEquals("500", p["radius"])
        assertEquals(37, r.totalCount)
        assertEquals("스시집", r.restaurants.single().name)
        assertEquals("음식점 > 일식 > 초밥", r.restaurants.single().category)
    }

    @Test
    fun 후보를_15개보다_많이_원하면_다음_페이지도_가져온다() {
        fun doc(i: Int) = """{"place_name":"역$i","category_name":"","address_name":"","x":"127.0","y":"37.5"}"""
        val t = FakeTransport { url ->
            val page = params(url)["page"]!!.toInt()
            val docs = when (page) { 1 -> (1..15); 2 -> (16..22); else -> IntRange.EMPTY }.joinToString(",") { doc(it) }
            HttpResponse(200, """{"meta":{},"documents":[$docs]}""")
        }
        val stations = runBlocking { client(t).searchStations(LatLng(37.5, 127.0), 3_000, 30) }
        assertEquals(22, stations.size)
        assertEquals(listOf("1", "2"), t.urls.map { params(it)["page"] }, "두 번째 페이지가 15개 미만이면 멈춘다")
    }

    @Test
    fun 한_페이지로_충분하면_한_번만_호출한다() {
        val body = """{"meta":{},"documents":[${(1..15).joinToString(",") { """{"place_name":"역$it","x":"127.0","y":"37.5"}""" }}]}"""
        val t = FakeTransport { HttpResponse(200, body) }
        val stations = runBlocking { client(t).searchStations(LatLng(37.5, 127.0), 3_000, 15) }
        assertEquals(15, stations.size)
        assertEquals(1, t.urls.size)
    }

    @Test
    fun 반경은_카카오_최대값_20000으로_자른다() {
        val t = FakeTransport { HttpResponse(200, """{"meta":{},"documents":[]}""") }
        runBlocking { client(t).searchStations(LatLng(37.5, 127.0), 50_000, 99) }
        val p = params(t.urls.single())
        assertEquals("20000", p["radius"])
        assertEquals("15", p["size"])
        assertEquals("1", p["page"])
    }

    @Test
    fun HTTP_오류는_종류별_KakaoApiException으로_던진다() {
        fun kindFor(status: Int): KakaoApiException.Kind {
            val t = FakeTransport { HttpResponse(status, "{}") }
            val e = assertFailsWith<KakaoApiException> { runBlocking { client(t).searchStations(LatLng(37.5, 127.0), 3000, 15) } }
            assertEquals(status, e.status)
            return e.kind
        }
        assertEquals(KakaoApiException.Kind.INVALID_KEY, kindFor(401))
        assertEquals(KakaoApiException.Kind.QUOTA_EXCEEDED, kindFor(429))
        assertEquals(KakaoApiException.Kind.SERVER, kindFor(503))
    }

    @Test
    fun 오류_본문의_message를_예외_메시지에_포함한다() {
        val body = """{"errorType":"NotAuthorizedError","message":"App(WaS2up) disabled OPEN_MAP_AND_LOCAL service."}"""
        val t = FakeTransport { HttpResponse(403, body) }
        val e = assertFailsWith<KakaoApiException> { runBlocking { client(t).searchStations(LatLng(37.5, 127.0), 3000, 15) } }
        assertTrue(e.message!!.contains("OPEN_MAP_AND_LOCAL"))
    }

    @Test
    fun 네트워크_실패는_NETWORK로_감싼다() {
        val t = FakeTransport { throw IOException("offline") }
        val e = assertFailsWith<KakaoApiException> { runBlocking { client(t).searchRestaurants(LatLng(37.5, 127.0), 500, "초밥") } }
        assertEquals(KakaoApiException.Kind.NETWORK, e.kind)
    }

    @Test
    fun 깨진_응답은_PlaceSearchException이다() {
        val t = FakeTransport { HttpResponse(200, "not json") }
        assertFailsWith<PlaceSearchException> { runBlocking { client(t).searchStations(LatLng(37.5, 127.0), 3000, 15) } }
    }

    @Test
    fun 주소와_장소명_검색_결과를_합치고_주소_일치를_먼저_둔다() {
        val addressBody = """{"meta":{"total_count":1},"documents":[
            {"address_name":"서울 강남구 테헤란로 152","x":"127.0364","y":"37.5006","road_address":{"building_name":"강남파이낸스센터"}}]}"""
        val placeBody = """{"meta":{"total_count":2},"documents":[
            {"place_name":"강남역","category_name":"교통","address_name":"서울 강남구 역삼동","road_address_name":"서울 강남구 강남대로 396","x":"127.0276","y":"37.4979"},
            {"place_name":"강남파이낸스센터","category_name":"기타","address_name":"서울 강남구 역삼동","road_address_name":"서울 강남구 테헤란로 152","x":"127.0364","y":"37.5006"}]}"""
        val t = FakeTransport { url -> HttpResponse(200, if ("address.json" in url) addressBody else placeBody) }
        val r = runBlocking { client(t).search("강남", near = LatLng(37.5, 127.0)) }

        assertEquals(listOf("강남파이낸스센터", "강남역"), r.map { it.name })
        assertEquals("서울 강남구 테헤란로 152", r.first().address)
        assertEquals(LatLng(lat = 37.5006, lng = 127.0364), r.first().location)
        val placeUrl = t.urls.first { "keyword.json" in it }
        assertEquals("127.0", params(placeUrl)["x"])
    }

    @Test
    fun 빈_검색어는_호출하지_않는다() {
        val t = FakeTransport { error("호출되면 안 된다") }
        assertEquals(emptyList(), runBlocking { client(t).search("  ") })
        assertTrue(t.urls.isEmpty())
    }
}
