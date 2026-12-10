package com.meowl.was2up.appointment.domain

/** 한 사람이 약속마다 넣을 수 있는 음식 키워드 수. 서버 검증과 같다. */
const val MY_KEYWORDS_MAX = 5

/** 키워드 한 개의 최대 길이. 서버 검증과 같다. */
const val KEYWORD_MAX_LENGTH = 50

/** 약속에서 내 출발지와 음식 키워드(FR-A-08, FR-A-09). */
interface MyParticipationRepository {
    /** 프로필에 저장한 집. 아직 입력하지 않았으면 null. 집 주소는 다른 사람에게 보이지 않는다. */
    suspend fun getMyHome(): StartPoint?

    /** 내 출발지와 키워드를 통째로 바꾼다. [start]가 null이면 출발지를 비운다. */
    suspend fun updateMine(appointmentId: Long, start: StartPoint?, keywords: List<String>): AppointmentDetail
}
