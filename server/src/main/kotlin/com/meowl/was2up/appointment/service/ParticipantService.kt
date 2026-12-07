package com.meowl.was2up.appointment.service

import com.meowl.was2up.appointment.dto.AppointmentDetailResponse
import com.meowl.was2up.appointment.entity.AppointmentStatus
import com.meowl.was2up.appointment.entity.Participant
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
) {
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
        return appointmentService.getDetail(hostId, appointmentId)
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
    }
}
