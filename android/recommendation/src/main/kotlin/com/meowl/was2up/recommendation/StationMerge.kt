package com.meowl.was2up.recommendation

private val STATION_NAME = Regex("""^(.+?역)(?:\s+(.+))?$""")

/**
 * `강남역 2호선` → (`강남역`, `2호선`). 노선 표기가 없거나 `역`으로 끝나지 않는 이름은 그대로 두고 노선은 null.
 */
internal fun splitStationName(raw: String): Pair<String, String?> {
    val m = STATION_NAME.matchEntire(raw.trim()) ?: return raw.trim() to null
    return m.groupValues[1] to m.groupValues[2].ifBlank { null }
}

/**
 * 같은 역의 노선별 항목을 하나로 합친다. 입력 순서(가까운 순)에서 처음 나온 항목의 위치를 쓰고,
 * 노선은 나온 순서대로 모은다.
 */
internal fun List<Station>.mergeByStation(): List<Station> {
    val merged = LinkedHashMap<String, Station>()
    for (s in this) {
        val (name, line) = splitStationName(s.name)
        val lines = s.lines + listOfNotNull(line)
        val existing = merged[name]
        merged[name] = if (existing == null) Station(name, s.location, lines.distinct())
        else existing.copy(lines = (existing.lines + lines).distinct())
    }
    return merged.values.toList()
}
