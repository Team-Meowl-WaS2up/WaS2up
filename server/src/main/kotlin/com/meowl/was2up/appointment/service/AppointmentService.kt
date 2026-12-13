package com.meowl.was2up.appointment.service

import com.meowl.was2up.appointment.dto.AppointmentDetailResponse
import com.meowl.was2up.appointment.dto.AppointmentSummaryResponse
import com.meowl.was2up.appointment.dto.CreateAppointmentRequest
import com.meowl.was2up.appointment.dto.ConfirmRestaurantRequest
import com.meowl.was2up.appointment.dto.ConfirmedRestaurantResponse
import com.meowl.was2up.appointment.dto.ConfirmedStationResponse
import com.meowl.was2up.appointment.dto.ParticipantResponse
import com.meowl.was2up.appointment.dto.RecommendationResponse
import com.meowl.was2up.appointment.dto.RestaurantResponse
import com.meowl.was2up.appointment.dto.StartPointResponse
import com.meowl.was2up.appointment.dto.UpdateAppointmentRequest
import com.meowl.was2up.appointment.entity.Appointment
import com.meowl.was2up.appointment.entity.AppointmentPhase
import com.meowl.was2up.appointment.entity.AppointmentStatus
import com.meowl.was2up.appointment.entity.Participant
import com.meowl.was2up.appointment.repository.AppointmentRepository
import com.meowl.was2up.appointment.repository.ParticipantKeywordRepository
import com.meowl.was2up.appointment.repository.ParticipantRepository
import com.meowl.was2up.common.error.ApiException
import com.meowl.was2up.common.error.ErrorCode
import com.meowl.was2up.recommendation.entity.Recommendation
import com.meowl.was2up.recommendation.repository.RecommendationRepository
import com.meowl.was2up.user.repository.UserRepository
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import tools.jackson.databind.json.JsonMapper
import java.time.Clock
import java.time.Instant

@Service
class AppointmentService(
    private val appointments: AppointmentRepository,
    private val participants: ParticipantRepository,
    private val keywords: ParticipantKeywordRepository,
    private val recommendations: RecommendationRepository,
    private val users: UserRepository,
    private val jsonMapper: JsonMapper,
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    /** 만든 사람이 주선자이자 첫 참여자가 된다(FR-A-01). */
    @Transactional
    fun create(
        userId: Long,
        request: CreateAppointmentRequest,
    ): AppointmentDetailResponse {
        if (!request.startsAt.isAfter(now())) {
            throw ApiException(ErrorCode.INVALID_REQUEST, "약속 시각은 지금보다 뒤여야 합니다.")
        }
        val host = users.findById(userId).orElseThrow { ApiException(ErrorCode.UNAUTHORIZED) }
        val appointment =
            appointments.saveAndFlush(Appointment(host = host, title = request.title.trim(), startsAt = request.startsAt))
        participants.saveAndFlush(Participant(appointment = appointment, user = host))
        return toDetail(appointment)
    }

    /** 내가 참여한 약속을 카드 목록으로 돌려준다(FR-A-02). */
    @Transactional(readOnly = true)
    fun list(
        userId: Long,
        filter: AppointmentFilter,
    ): List<AppointmentSummaryResponse> {
        val now = now()
        val found =
            when (filter) {
                AppointmentFilter.UPCOMING -> appointments.findUpcoming(userId, AppointmentStatus.ACTIVE, now)
                AppointmentFilter.PAST -> appointments.findPast(userId, AppointmentStatus.CANCELED, now)
            }
        if (found.isEmpty()) return emptyList()

        val ids = found.map { requireNotNull(it.id) }
        val counts = participants.countByAppointmentIds(ids).associate { it.appointmentId to it.participantCount.toInt() }
        val keywordsByAppointment =
            keywords
                .findRowsByAppointmentIds(ids)
                .groupBy({ it.appointmentId }, { it.keyword })
        return found.map { appointment ->
            val id = requireNotNull(appointment.id)
            AppointmentSummaryResponse(
                id = id,
                title = appointment.title,
                startsAt = appointment.startsAt,
                status = AppointmentPhase.of(appointment.status, appointment.startsAt, now),
                keywords = keywordsByAppointment[id].orEmpty().distinct().sorted(),
                invitedCount = counts[id] ?: 0,
                hostNickname = appointment.host.nickname,
            )
        }
    }

    /** 주선자만 이름과 일시를 고칠 수 있다(FR-A-04). 취소된 약속은 고칠 수 없다. */
    @Transactional
    fun update(
        userId: Long,
        appointmentId: Long,
        request: UpdateAppointmentRequest,
    ): AppointmentDetailResponse {
        val appointment = requireHost(appointmentId, userId)
        if (request.title == null && request.startsAt == null) {
            throw ApiException(ErrorCode.INVALID_REQUEST, "수정할 항목(title, startsAt)이 없습니다.")
        }
        val title = request.title?.trim()
        if (title != null && title.isEmpty()) {
            throw ApiException(ErrorCode.INVALID_REQUEST, "약속 이름은 비워 둘 수 없습니다.")
        }
        if (request.startsAt != null && !request.startsAt.isAfter(now())) {
            throw ApiException(ErrorCode.INVALID_REQUEST, "약속 시각은 지금보다 뒤여야 합니다.")
        }
        requireNotCanceled(appointment)
        title?.let { appointment.title = it }
        request.startsAt?.let { appointment.startsAt = it }
        appointments.saveAndFlush(appointment)
        return toDetail(appointment)
    }

    /** 주선자만 취소할 수 있다(FR-A-05). 데이터는 지우지 않고 상태만 바꾼다. */
    @Transactional
    fun cancel(
        userId: Long,
        appointmentId: Long,
    ): AppointmentDetailResponse {
        val appointment = requireHost(appointmentId, userId)
        requireNotCanceled(appointment)
        appointment.status = AppointmentStatus.CANCELED
        appointments.saveAndFlush(appointment)
        return toDetail(appointment)
    }

    /** 주선자가 추천 결과 중 [rank]위 역을 약속 장소로 정한다. 다시 정하면 바뀌고, 진행 예정인 약속에서만 할 수 있다. */
    @Transactional
    fun confirmPlace(
        userId: Long,
        appointmentId: Long,
        rank: Int,
    ): AppointmentDetailResponse {
        val appointment = requireHost(appointmentId, userId)
        requireUpcoming(appointment)
        val station =
            recommendations.findByAppointmentIdOrderByRank(appointmentId).firstOrNull { it.rank == rank }
                ?: throw ApiException(ErrorCode.RECOMMENDATION_NOT_FOUND)
        appointment.confirmedStationName = station.stationName
        appointment.confirmedStationLat = station.stationLat
        appointment.confirmedStationLng = station.stationLng
        appointments.saveAndFlush(appointment)
        return toDetail(appointment)
    }

    /** 정한 약속 장소를 해제한다. 정해 둔 게 없어도 오류가 아니다. */
    @Transactional
    fun clearPlace(
        userId: Long,
        appointmentId: Long,
    ): AppointmentDetailResponse {
        val appointment = requireHost(appointmentId, userId)
        requireUpcoming(appointment)
        appointment.clearConfirmedStation()
        appointments.saveAndFlush(appointment)
        return toDetail(appointment)
    }

    /** 주선자가 지도에서 고른 식당을 약속 식당으로 정한다. 추천 결과에 없어도 된다. 진행 예정인 약속에서만 할 수 있다. */
    @Transactional
    fun confirmRestaurant(
        userId: Long,
        appointmentId: Long,
        request: ConfirmRestaurantRequest,
    ): AppointmentDetailResponse {
        val appointment = requireHost(appointmentId, userId)
        requireUpcoming(appointment)
        appointment.confirmedRestaurantName = request.name.trim()
        appointment.confirmedRestaurantCategory = request.category?.trim()?.ifEmpty { null }
        appointment.confirmedRestaurantAddress = request.address?.trim()?.ifEmpty { null }
        appointment.confirmedRestaurantLat = request.lat
        appointment.confirmedRestaurantLng = request.lng
        appointment.confirmedRestaurantUrl = request.placeUrl?.trim()?.ifEmpty { null }
        appointments.saveAndFlush(appointment)
        return toDetail(appointment)
    }

    /** 정한 약속 식당을 해제한다. 정해 둔 게 없어도 오류가 아니다. */
    @Transactional
    fun clearRestaurant(
        userId: Long,
        appointmentId: Long,
    ): AppointmentDetailResponse {
        val appointment = requireHost(appointmentId, userId)
        requireUpcoming(appointment)
        appointment.clearConfirmedRestaurant()
        appointments.saveAndFlush(appointment)
        return toDetail(appointment)
    }

    /**
     * 추천에 쓰인 출발지·키워드·참여자가 달라졌을 때 저장된 추천을 비운다. 낡은 순위를 계속 보여 주지 않고, 다음에 결과를 열 때
     * 앱이 새로 계산해 저장한다. 낡은 순위로 정한 약속 장소(역)도 함께 해제한다. 약속 식당은 직접 고른 것이라 그대로 둔다.
     */
    @Transactional
    fun invalidateRecommendations(appointment: Appointment) {
        val id = requireNotNull(appointment.id)
        if (recommendations.findByAppointmentIdOrderByRank(id).isEmpty() && appointment.confirmedStationName == null) return
        appointment.clearConfirmedStation()
        appointments.saveAndFlush(appointment)
        recommendations.deleteByAppointmentId(id)
        recommendations.flush()
    }

    private fun requireUpcoming(appointment: Appointment) {
        requireNotCanceled(appointment)
        if (AppointmentPhase.of(appointment.status, appointment.startsAt, now()) != AppointmentPhase.UPCOMING) {
            throw ApiException(ErrorCode.APPOINTMENT_NOT_UPCOMING)
        }
    }

    /** 주선자만, 취소됐거나 시작 시각이 지난 약속만 삭제할 수 있다(FR-A-06). */
    @Transactional
    fun delete(
        userId: Long,
        appointmentId: Long,
    ) {
        val appointment = requireHost(appointmentId, userId)
        if (AppointmentPhase.of(appointment.status, appointment.startsAt, now()) == AppointmentPhase.UPCOMING) {
            throw ApiException(ErrorCode.APPOINTMENT_NOT_DELETABLE)
        }
        appointments.deleteCascadingById(appointmentId)
    }

    /** 참여자만 볼 수 있다(NFR-05). */
    @Transactional(readOnly = true)
    fun getDetail(
        userId: Long,
        appointmentId: Long,
    ): AppointmentDetailResponse = toDetail(requireParticipant(appointmentId, userId))

    /**
     * 약속을 찾고 [userId]가 참여자인지 확인한다. 없으면 404, 참여자가 아니면 403이다.
     * 수정·초대·삭제 등 다른 약속 API도 이 함수로 권한을 검사한다.
     */
    fun requireParticipant(
        appointmentId: Long,
        userId: Long,
    ): Appointment {
        val appointment = appointments.findWithHostById(appointmentId) ?: throw ApiException(ErrorCode.APPOINTMENT_NOT_FOUND)
        if (!participants.existsByAppointmentIdAndUserId(appointmentId, userId)) {
            throw ApiException(ErrorCode.FORBIDDEN, "이 약속의 참여자가 아닙니다.")
        }
        return appointment
    }

    /** 참여자 확인에 더해 주선자인지 확인한다. 주선자가 아니면 403이다. */
    fun requireHost(
        appointmentId: Long,
        userId: Long,
    ): Appointment {
        val appointment = requireParticipant(appointmentId, userId)
        if (appointment.host.id != userId) {
            throw ApiException(ErrorCode.FORBIDDEN, "주선자만 할 수 있습니다.")
        }
        return appointment
    }

    private fun requireNotCanceled(appointment: Appointment) {
        if (appointment.status == AppointmentStatus.CANCELED) {
            throw ApiException(ErrorCode.APPOINTMENT_CANCELED)
        }
    }

    private fun toDetail(appointment: Appointment): AppointmentDetailResponse {
        val appointmentId = requireNotNull(appointment.id)
        val hostId = requireNotNull(appointment.host.id)
        val members = participants.findWithUserByAppointmentId(appointmentId)
        val keywordsByParticipant =
            keywords
                .findRowsByParticipantIds(members.map { requireNotNull(it.id) })
                .groupBy({ it.participantId }, { it.keyword })
        val participantResponses =
            members.map { member -> member.toResponse(hostId, keywordsByParticipant[requireNotNull(member.id)].orEmpty()) }
        return AppointmentDetailResponse(
            id = appointmentId,
            title = appointment.title,
            startsAt = appointment.startsAt,
            status = AppointmentPhase.of(appointment.status, appointment.startsAt, now()),
            hostId = hostId,
            inviteCode = appointment.inviteCode,
            keywords = participantResponses.flatMap { it.keywords }.distinct().sorted(),
            participants = participantResponses,
            confirmedStation = appointment.confirmedStation(),
            confirmedRestaurant = appointment.confirmedRestaurant(),
            recommendations = recommendations.findByAppointmentIdOrderByRank(appointmentId).map { it.toResponse() },
        )
    }

    private fun Appointment.confirmedRestaurant(): ConfirmedRestaurantResponse? {
        val name = confirmedRestaurantName ?: return null
        val lat = confirmedRestaurantLat ?: return null
        val lng = confirmedRestaurantLng ?: return null
        return ConfirmedRestaurantResponse(
            name = name,
            category = confirmedRestaurantCategory.orEmpty(),
            address = confirmedRestaurantAddress.orEmpty(),
            lat = lat,
            lng = lng,
            placeUrl = confirmedRestaurantUrl.orEmpty(),
        )
    }

    private fun Appointment.confirmedStation(): ConfirmedStationResponse? {
        val name = confirmedStationName ?: return null
        val lat = confirmedStationLat ?: return null
        val lng = confirmedStationLng ?: return null
        return ConfirmedStationResponse(name, lat, lng)
    }

    private fun Participant.toResponse(
        hostId: Long,
        keywords: List<String>,
    ): ParticipantResponse {
        return ParticipantResponse(
            userId = requireNotNull(user.id),
            nickname = user.nickname,
            isHost = user.id == hostId,
            start = startResponse(),
            keywords = keywords,
        )
    }

    /**
     * 직접 입력한 출발지가 있으면 그대로, 없으면 집 좌표를 약 1km로 뭉뚱그려 대신 채운다(FR-R-01).
     * 추천 계산은 앱이 하므로 다른 참여자의 위치가 기기에 전달돼야 하지만, 집의 정확한 좌표나 주소는 주지 않는다.
     */
    private fun Participant.startResponse(): StartPointResponse? {
        val lat = startLat
        val lng = startLng
        if (lat != null && lng != null) return StartPointResponse(startLabel, startAddress, lat, lng)
        val homeLat = user.homeLat ?: return null
        val homeLng = user.homeLng ?: return null
        return StartPointResponse(null, null, coarsen(homeLat), coarsen(homeLng), fromHome = true)
    }

    private fun coarsen(degrees: Double): Double = Math.round(degrees * HOME_GRID_PER_DEGREE) / HOME_GRID_PER_DEGREE

    private fun Recommendation.toResponse() =
        RecommendationResponse(
            rank = rank,
            stationName = stationName,
            stationLat = stationLat,
            stationLng = stationLng,
            maxDistanceM = maxDistanceM,
            gapM = gapM,
            matchedCount = matchedCount,
            score = score,
            restaurants = parseRestaurants(restaurantsJson),
            computedAt = computedAt,
        )

    /** 저장된 JSON이 깨져 있어도 약속 상세 전체가 실패하지 않도록 식당 목록만 비운다. */
    private fun parseRestaurants(json: String): List<RestaurantResponse> =
        try {
            jsonMapper.readValue(json, Array<RestaurantResponse>::class.java).toList()
        } catch (e: Exception) {
            log.warn("추천 식당 JSON을 읽지 못했습니다: {}", e.message)
            emptyList()
        }

    private fun now(): Instant = Instant.now(clock)

    private companion object {
        /** 위·경도 0.01도(위도 기준 약 1.1km) 격자. 집 좌표를 이 단위로 반올림한다. */
        const val HOME_GRID_PER_DEGREE = 100.0
    }
}
