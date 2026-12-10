package com.meowl.was2up.recommendation.kakao

import com.meowl.was2up.recommendation.LatLng
import com.meowl.was2up.recommendation.PlaceSearchException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** 카카오 API 오류 응답. 화면에는 [kind]로 재시도 안내를 나눈다. */
class KakaoApiException(
    val status: Int,
    message: String,
    cause: Throwable? = null,
) : PlaceSearchException(message, cause) {
    enum class Kind { NETWORK, INVALID_KEY, QUOTA_EXCEEDED, BAD_REQUEST, SERVER, UNKNOWN }

    val kind: Kind = when (status) {
        0 -> Kind.NETWORK
        401, 403 -> Kind.INVALID_KEY
        429 -> Kind.QUOTA_EXCEEDED
        400 -> Kind.BAD_REQUEST
        in 500..599 -> Kind.SERVER
        else -> Kind.UNKNOWN
    }
}

/** 주소·장소명 검색 결과. 선택하면 좌표와 함께 저장한다(FR-U-02, FR-A-08). */
data class PlaceResult(
    /** 장소명. 주소 검색 결과면 주소 문자열과 같다. */
    val name: String,
    val address: String,
    val location: LatLng,
)

/** 주소·장소명 검색(SCR-01, SCR-06). 카카오 구현은 [KakaoLocalClient]. */
interface AddressSearchClient {
    /** [query]가 주소든 장소명이든 찾는다. [near]를 주면 가까운 장소를 앞에 둔다. */
    suspend fun search(query: String, near: LatLng? = null, limit: Int = 15): List<PlaceResult>
}

@Serializable
internal data class KakaoMeta(@SerialName("total_count") val totalCount: Int = 0)

@Serializable
internal data class KakaoPlaceDoc(
    val id: String = "",
    @SerialName("place_name") val placeName: String = "",
    @SerialName("category_name") val categoryName: String = "",
    @SerialName("address_name") val addressName: String = "",
    @SerialName("road_address_name") val roadAddressName: String = "",
    @SerialName("place_url") val placeUrl: String = "",
    val x: String = "",
    val y: String = "",
)

@Serializable
internal data class KakaoPlaceResponse(
    val meta: KakaoMeta = KakaoMeta(),
    val documents: List<KakaoPlaceDoc> = emptyList(),
)

@Serializable
internal data class KakaoRoadAddress(@SerialName("building_name") val buildingName: String = "")

@Serializable
internal data class KakaoAddressDoc(
    @SerialName("address_name") val addressName: String = "",
    val x: String = "",
    val y: String = "",
    @SerialName("road_address") val roadAddress: KakaoRoadAddress? = null,
)

@Serializable
internal data class KakaoAddressResponse(
    val meta: KakaoMeta = KakaoMeta(),
    val documents: List<KakaoAddressDoc> = emptyList(),
)

@Serializable
internal data class KakaoErrorBody(val errorType: String = "", val message: String = "")
