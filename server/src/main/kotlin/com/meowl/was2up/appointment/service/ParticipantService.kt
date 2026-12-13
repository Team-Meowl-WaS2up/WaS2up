package com.meowl.was2up.appointment.service

import com.meowl.was2up.appointment.dto.AppointmentDetailResponse
import com.meowl.was2up.appointment.dto.UpdateMyParticipationRequest
import com.meowl.was2up.appointment.entity.AppointmentStatus
import com.meowl.was2up.appointment.entity.Participant
import com.meowl.was2up.appointment.entity.ParticipantKeyword
import com.meowl.was2up.appointment.repository.AppointmentRepository
import com.meowl.was2up.appointment.repository.ParticipantKeywordRepository
import com.meowl.was2up.appointment.repository.ParticipantRepository
import com.meowl.was2up.common.error.ApiException
import com.meowl.was2up.common.error.ErrorCode
import com.meowl.was2up.user.repository.UserRepository
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/** 약속 참여자 관리: 초대와 제거(FR-A-07). */
@Service
class ParticipantService(
    private val appointmentService: AppointmentService,
    private val participants: ParticipantRepository,
    private val keywords: ParticipantKeywordRepository,
    private val users: UserRepository,
    private val appointments: AppointmentRepository,
    private val clock: java.time.Clock,
) {
    /**
     * 초대 링크의 코드로 약속에 들어온다. 이미 참여 중이면 그대로 성공한다.
     * 취소됐거나 이미 시작한 약속에는 들어올 수 없다.
     */
    @Transactional
    fun join(
        userId: Long,
        code: String,
    ): AppointmentDetailResponse {
        val appointment = appointments.findByInviteCode(code.trim()) ?: throw ApiException(ErrorCode.INVITE_CODE_NOT_FOUND)
        val appointmentId = requireNotNull(appointment.id)
        if (participants.existsByAppointmentIdAndUserId(appointmentId, userId)) {
            return appointmentService.getDetail(userId, appointmentId)
        }
        if (appointment.status == AppointmentStatus.CANCELED) throw ApiException(ErrorCode.APPOINTMENT_CANCELED)
        if (!appointment.startsAt.isAfter(java.time.Instant.now(clock))) throw ApiException(ErrorCode.APPOINTMENT_NOT_UPCOMING)
        val user = users.findById(userId).orElseThrow { ApiException(ErrorCode.UNAUTHORIZED) }
        try {
            participants.saveAndFlush(Participant(appointment = appointment, user = user))
        } catch (e: DataIntegrityViolationException) {
            // 같은 링크를 동시에 두 번 눌러 이미 들어와 있다.
        }
        appointmentService.invalidateRecommendations(appointment)
        return appointmentService.getDetail(userId, appointmentId)
    }

    /** 주선자만 초대할 수 있다. 취소된 약속에는 초대할 수 없다. */
    @Transactional
    fun invite(
        hostId: Long,
        appointmentId: Long,
        targetUserId: Long,
    ): AppointmentDetailResponse {
        val appointment = appointmentService.requireHost(appointmentId, hostId)
        if (appointment.status == AppointmentStatus.CANCELED) {
            throw ApiException(ErrorCode.APPOINTMENT_CANCELED)
        }
        val target = users.findById(targetUserId).orElseThrow { ApiException(ErrorCode.USER_NOT_FOUND) }
        if (participants.existsByAppointmentIdAndUserId(appointmentId, targetUserId)) {
            throw ApiException(ErrorCode.ALREADY_PARTICIPANT)
        }
        try {
            participants.saveAndFlush(Participant(appointment = appointment, user = target))
        } catch (e: DataIntegrityViolationException) {
            // 위 검사와 저장 사이에 같은 사람이 먼저 초대됐다.
            throw ApiException(ErrorCode.ALREADY_PARTICIPANT)
        }
        appointmentService.invalidateRecommendations(appointment)
        return appointmentService.getDetail(hostId, appointmentId)
    }

    /**
     * 내 출발지와 키워드를 통째로 교체한다(FR-A-08, FR-A-09). 본인 것만 바꿀 수 있고 취소된 약속은 바꿀 수 없다.
     * 키워드는 달라진 것만 지우고 추가해서, 같은 키워드를 다시 보내도 중복 제약에 걸리지 않는다.
     */
    @Transactional
    fun updateMine(
        userId: Long,
        appointmentId: Long,
        request: UpdateMyParticipationRequest,
    ): AppointmentDetailResponse {
        val appointment = appointmentService.requireParticipant(appointmentId, userId)
        if (appointment.status == AppointmentStatus.CANCELED) {
            throw ApiException(ErrorCode.APPOINTMENT_CANCELED)
        }
        val newKeywords = normalizeKeywords(request.keywords)
        val participant =
            participants.findByAppointmentIdAndUserId(appointmentId, userId)
                ?: throw ApiException(ErrorCode.FORBIDDEN, "이 약속의 참여자가 아닙니다.")
        val before = Triple(participant.startLat, participant.startLng, keywords.findByParticipantId(requireNotNull(participant.id)).map { it.keyword }.toSet())
        applyStartPoint(participant, request)
        participants.saveAndFlush(participant)

        val participantId = requireNotNull(participant.id)
        val existing = keywords.findByParticipantId(participantId)
        keywords.deleteAll(existing.filter { it.keyword !in newKeywords })
        keywords.flush()
        val existingNames = existing.map { it.keyword }.toSet()
        keywords.saveAll(newKeywords.filter { it !in existingNames }.map { ParticipantKeyword(participant, it) })
        keywords.flush()
        // 출발지나 키워드가 실제로 달라졌을 때만 낡은 추천을 비운다. 같은 값을 다시 저장하면 그대로 둔다.
        if (before != Triple(participant.startLat, participant.startLng, newKeywords.toSet())) {
            appointmentService.invalidateRecommendations(appointment)
        }
        return appointmentService.getDetail(userId, appointmentId)
    }

    private fun applyStartPoint(
        participant: Participant,
        request: UpdateMyParticipationRequest,
    ) {
        val lat = request.startLat
        val lng = request.startLng
        if ((lat == null) != (lng == null)) {
            throw ApiException(ErrorCode.INVALID_REQUEST, "startLat과 startLng는 함께 보내야 합니다.")
        }
        val label = request.startLabel?.trim()?.ifEmpty { null }
        val address = request.startAddress?.trim()?.ifEmpty { null }
        if (lat == null && (label != null || address != null)) {
            throw ApiException(ErrorCode.INVALID_REQUEST, "출발지 이름·주소를 보내려면 좌표(startLat, startLng)도 보내야 합니다.")
        }
        participant.startLabel = label
        participant.startAddress = address
        participant.startLat = lat
        participant.startLng = lng
    }

    /** 앞뒤 공백을 지우고 빈 것과 중복을 뺀다. 개수와 길이 제한을 넘으면 400이다(SRS 10장 7번). */
    private fun normalizeKeywords(raw: List<String>): List<String> {
        val cleaned = raw.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleaned.size > MAX_KEYWORDS) {
            throw ApiException(ErrorCode.INVALID_REQUEST, "키워드는 최대 ${MAX_KEYWORDS}개까지 넣을 수 있습니다.")
        }
        if (cleaned.any { it.length > MAX_KEYWORD_LENGTH }) {
            throw ApiException(ErrorCode.INVALID_REQUEST, "키워드는 ${MAX_KEYWORD_LENGTH}자 이하여야 합니다.")
        }
        return cleaned
    }

    /**
     * 주선자는 누구든 내보낼 수 있고, 참여자는 본인만 나갈 수 있다.
     * 주선자는 나갈 수 없다(약속을 취소해야 한다). 취소된 약속에서도 나가는 것은 허용한다.
     * 참여자의 출발지와 키워드도 함께 사라진다.
     */
    @Transactional
    fun remove(
        requesterId: Long,
        appointmentId: Long,
        targetUserId: Long,
    ) {
        val appointment = appointmentService.requireParticipant(appointmentId, requesterId)
        val hostId = requireNotNull(appointment.host.id)
        if (requesterId != targetUserId && requesterId != hostId) {
            throw ApiException(ErrorCode.FORBIDDEN, "주선자만 다른 참여자를 내보낼 수 있습니다.")
        }
        if (targetUserId == hostId) {
            throw ApiException(ErrorCode.HOST_CANNOT_LEAVE)
        }
        val target =
            participants.findByAppointmentIdAndUserId(appointmentId, targetUserId)
                ?: throw ApiException(ErrorCode.PARTICIPANT_NOT_FOUND)
        // 키워드를 먼저 지운다. DB의 연쇄 삭제에만 기대지 않고, 같은 세션에 키워드가 올라와 있어도 안전하다.
        keywords.deleteByParticipantId(requireNotNull(target.id))
        participants.delete(target)
        participants.flush()
        appointmentService.invalidateRecommendations(appointment)
    }

    private companion object {
        const val MAX_KEYWORDS = 5
        const val MAX_KEYWORD_LENGTH = 50
    }
}
