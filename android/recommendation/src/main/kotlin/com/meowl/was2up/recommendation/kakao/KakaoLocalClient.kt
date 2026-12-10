package com.meowl.was2up.recommendation.kakao

import com.meowl.was2up.recommendation.FoodSearchResult
import com.meowl.was2up.recommendation.LatLng
import com.meowl.was2up.recommendation.PlaceLookupClient
import com.meowl.was2up.recommendation.PlaceSearchClient
import com.meowl.was2up.recommendation.PlaceSearchException
import com.meowl.was2up.recommendation.Restaurant
import com.meowl.was2up.recommendation.Station
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.URLEncoder

/**
 * 카카오 Local REST API 클라이언트. 추천용 [PlaceSearchClient]와 주소·장소 검색용 [AddressSearchClient]를 함께 구현한다.
 * 키는 `local.properties`에서 읽어 넘기고 코드에 쓰지 않는다(NFR-04).
 *
 * 카카오 API는 x가 경도, y가 위도다. 그 변환은 이 파일의 [toParams]와 [toLatLng] 두 곳에서만 한다.
 */
class KakaoLocalClient(
    private val restApiKey: String,
    private val transport: HttpTransport = UrlConnectionTransport(),
    private val baseUrl: String = "https://dapi.kakao.com",
) : PlaceSearchClient, AddressSearchClient, PlaceLookupClient {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    override suspend fun searchStations(center: LatLng, radiusM: Int, limit: Int): List<Station> {
        val wanted = limit.coerceIn(1, MAX_PAGE_SIZE * MAX_PAGES)
        val stations = mutableListOf<Station>()
        for (page in 1..MAX_PAGES) {
            val url = buildUrl(
                "/v2/local/search/category.json",
                "category_group_code" to STATION_CODE,
                *center.toParams(),
                "radius" to radiusM.coerceIn(0, MAX_RADIUS_M).toString(),
                "sort" to "distance",
                "size" to MAX_PAGE_SIZE.toString(),
                "page" to page.toString(),
            )
            val docs = request<KakaoPlaceResponse>(url).documents
            docs.mapNotNullTo(stations) { d -> d.toLatLng()?.let { Station(d.placeName, it) } }
            if (docs.size < MAX_PAGE_SIZE || stations.size >= wanted) break
        }
        return stations.take(wanted)
    }

    override suspend fun findPlace(placeId: String, near: LatLng, radiusM: Int): Restaurant? {
        if (placeId.isBlank()) return null
        for (category in LOOKUP_CATEGORIES) {
            val url = buildUrl(
                "/v2/local/search/category.json",
                "category_group_code" to category,
                *near.toParams(),
                "radius" to radiusM.coerceIn(0, MAX_RADIUS_M).toString(),
                "sort" to "distance",
                "size" to MAX_PAGE_SIZE.toString(),
            )
            val doc = request<KakaoPlaceResponse>(url).documents.firstOrNull { it.id == placeId } ?: continue
            val lat = doc.y.toDoubleOrNull()
            val lng = doc.x.toDoubleOrNull()
            return Restaurant(
                name = doc.placeName,
                category = doc.categoryName,
                location = if (lat != null && lng != null) LatLng(lat, lng) else null,
                address = doc.roadAddressName.ifBlank { doc.addressName },
                placeUrl = doc.placeUrl,
            )
        }
        return null
    }

    override suspend fun searchRestaurants(center: LatLng, radiusM: Int, keyword: String): FoodSearchResult {
        val url = buildUrl(
            "/v2/local/search/keyword.json",
            "query" to keyword,
            "category_group_code" to RESTAURANT_CODE,
            *center.toParams(),
            "radius" to radiusM.coerceIn(0, MAX_RADIUS_M).toString(),
            "sort" to "distance",
            "size" to MAX_PAGE_SIZE.toString(),
        )
        val res = request<KakaoPlaceResponse>(url)
        return FoodSearchResult(
            totalCount = res.meta.totalCount,
            restaurants = res.documents.map {
                val lat = it.y.toDoubleOrNull()
                val lng = it.x.toDoubleOrNull()
                Restaurant(
                    name = it.placeName,
                    category = it.categoryName,
                    location = if (lat != null && lng != null) LatLng(lat, lng) else null,
                    address = it.roadAddressName.ifBlank { it.addressName },
                    placeUrl = it.placeUrl,
                )
            },
        )
    }

    override suspend fun search(query: String, near: LatLng?, limit: Int): List<PlaceResult> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        val size = limit.coerceIn(1, MAX_PAGE_SIZE).toString()

        val addresses = request<KakaoAddressResponse>(
            buildUrl("/v2/local/search/address.json", "query" to q, "size" to size),
        ).documents.mapNotNull { d ->
            val loc = parseLatLng(d.x, d.y) ?: return@mapNotNull null
            PlaceResult(d.roadAddress?.buildingName?.ifBlank { null } ?: d.addressName, d.addressName, loc)
        }

        val places = request<KakaoPlaceResponse>(
            buildUrl(
                "/v2/local/search/keyword.json",
                "query" to q,
                "size" to size,
                *(near?.let { arrayOf(*it.toParams(), "sort" to "distance") } ?: emptyArray()),
            ),
        ).documents.mapNotNull { d ->
            val loc = d.toLatLng() ?: return@mapNotNull null
            PlaceResult(d.placeName, d.roadAddressName.ifBlank { d.addressName }, loc)
        }

        // 주소 일치를 먼저, 이어서 장소명 일치. 같은 지점·이름은 한 번만.
        return (addresses + places).distinctBy { it.name to it.location }.take(limit)
    }

    private suspend inline fun <reified T> request(url: String): T {
        val response = try {
            withContext(Dispatchers.IO) { transport.get(url, mapOf("Authorization" to "KakaoAK $restApiKey")) }
        } catch (e: IOException) {
            throw KakaoApiException(0, "네트워크 연결에 실패했습니다", e)
        }
        if (response.status !in 200..299) {
            throw KakaoApiException(response.status, errorMessage(response))
        }
        return try {
            json.decodeFromString<T>(response.body)
        } catch (e: SerializationException) {
            throw PlaceSearchException("카카오 응답을 읽을 수 없습니다", e)
        }
    }

    /** 카카오 오류 본문(`{"errorType":..., "message":...}`)의 message를 붙여 원인을 알 수 있게 한다. */
    private fun errorMessage(response: HttpResponse): String {
        val detail = runCatching { json.decodeFromString<KakaoErrorBody>(response.body).message }.getOrNull()
        return "카카오 API 오류(${response.status})" + (detail?.takeIf { it.isNotBlank() }?.let { ": $it" } ?: "")
    }

    private fun buildUrl(path: String, vararg params: Pair<String, String>): String =
        baseUrl + path + "?" + params.joinToString("&") { (k, v) -> "$k=${URLEncoder.encode(v, "UTF-8")}" }

    /** 카카오 규격: x = 경도, y = 위도. */
    private fun LatLng.toParams(): Array<Pair<String, String>> =
        arrayOf("x" to lng.toString(), "y" to lat.toString())

    private fun KakaoPlaceDoc.toLatLng(): LatLng? = parseLatLng(x, y)

    private fun parseLatLng(x: String, y: String): LatLng? {
        val lng = x.toDoubleOrNull() ?: return null
        val lat = y.toDoubleOrNull() ?: return null
        return LatLng(lat, lng)
    }

    private companion object {
        const val STATION_CODE = "SW8"
        const val RESTAURANT_CODE = "FD6"
        const val MAX_RADIUS_M = 20_000
        const val MAX_PAGE_SIZE = 15
        /** 지도에서 누른 가게를 찾을 때 뒤지는 분류: 음식점, 카페. */
        val LOOKUP_CATEGORIES = listOf("FD6", "CE7")
        /** 카카오 검색은 페이지당 15개, 최대 3페이지. */
        const val MAX_PAGES = 3
    }
}
