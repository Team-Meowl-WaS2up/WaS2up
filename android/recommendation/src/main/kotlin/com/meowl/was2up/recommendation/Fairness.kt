package com.meowl.was2up.recommendation

internal data class FairnessEntry(
    val station: Station,
    val distancesM: List<Double>,
    val maxDistanceM: Double,
    val gapM: Double,
    /** 0~1, 클수록 공평. */
    val fairness: Double,
)

internal object Fairness {
    /**
     * 후보 역마다 최장 거리 D와 편차 Δ(최대-최소)를 구하고, 후보 중 최댓값으로 나눠 0~1로 맞춘 뒤
     * alpha:(1-alpha)로 합친다. 그 값(작을수록 공평)을 1에서 빼 "클수록 공평"인 점수로 돌려준다.
     * 분모가 0이면(모든 후보의 D 또는 Δ가 0) 해당 항은 0으로 쓴다.
     */
    fun evaluate(
        stations: List<Station>,
        startPoints: List<LatLng>,
        alpha: Double,
    ): List<FairnessEntry> {
        val raw = stations.map { s ->
            val d = startPoints.map { GeoMath.distanceM(it, s.location) }
            Triple(s, d, d.max() to (d.max() - d.min()))
        }
        val maxD = raw.maxOf { it.third.first }
        val maxGap = raw.maxOf { it.third.second }
        return raw.map { (station, d, dg) ->
            val (dMax, gap) = dg
            val nd = if (maxD > 0) dMax / maxD else 0.0
            val ng = if (maxGap > 0) gap / maxGap else 0.0
            FairnessEntry(station, d, dMax, gap, 1.0 - (alpha * nd + (1 - alpha) * ng))
        }
    }

    /** 같은 입력은 항상 같은 순서. 공평성 높은 순 → 최장 거리 짧은 순 → 역 이름 가나다순. */
    val order: Comparator<FairnessEntry> =
        compareByDescending<FairnessEntry> { Score.key(it.fairness) }
            .thenBy { Score.key(it.maxDistanceM) }
            .thenBy { it.station.name }
}

internal object Score {
    /** 부동소수점 잡음 때문에 동점이 갈리지 않도록 소수 9자리로 맞춘 비교 키. */
    fun key(v: Double): Long = Math.round(v * 1e9)
}
