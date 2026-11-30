package com.meowl.was2up.recommendation

/** 추천 상수를 한 곳에서 조정한다(SRS 5.3). */
data class RecommendationConfig(
    val initialRadiusM: Int = 3_000,
    val expandedRadiiM: List<Int> = listOf(5_000, 10_000),
    val maxCandidates: Int = 15,
    val shortlistSize: Int = 8,
    val foodRadiusM: Int = 500,
    /** 실제 서울 500m 반경 일치 수는 대체로 7~130이라, 15로 자르면 거의 모든 역이 상한에 닿아 구별이 안 된다. */
    val foodCountCap: Int = 60,
    val keywordCap: Int = 5,
    /** 공평성에서 최장 거리의 비율. 나머지(1 - alpha)가 편차의 비율. */
    val alpha: Double = 0.5,
    val fairnessWeight: Double = 0.6,
    val foodWeight: Double = 0.4,
    val topN: Int = 5,
    /** 음식점 검색을 동시에 보내는 최대 요청 수. 할당량·속도 제한을 지키기 위함. */
    val maxConcurrentRequests: Int = 8,
) {
    init {
        require(alpha in 0.0..1.0) { "alpha must be in 0..1" }
        require(fairnessWeight >= 0 && foodWeight >= 0 && fairnessWeight + foodWeight > 0) { "invalid weights" }
        require(maxCandidates > 0 && shortlistSize > 0 && topN > 0 && keywordCap >= 0) { "invalid sizes" }
        require(foodCountCap > 0 && maxConcurrentRequests > 0) { "invalid caps" }
    }

    /** 첫 검색 반경과 확대 반경을 합친 순서. */
    val searchRadiiM: List<Int> get() = listOf(initialRadiusM) + expandedRadiiM
}
