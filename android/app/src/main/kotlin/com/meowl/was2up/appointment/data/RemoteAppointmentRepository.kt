package com.meowl.was2up.appointment.data

import com.meowl.was2up.appointment.domain.AppointmentEditRepository
import com.meowl.was2up.appointment.domain.AppointmentFilter
import com.meowl.was2up.appointment.domain.AppointmentNotFoundException
import com.meowl.was2up.appointment.domain.AppointmentRepository
import com.meowl.was2up.appointment.domain.MyParticipationRepository
import com.meowl.was2up.appointment.domain.ParticipantRepository
import com.meowl.was2up.appointment.domain.UserSummary
import com.meowl.was2up.auth.data.TokenStore
import com.meowl.was2up.common.network.AppError
import com.meowl.was2up.common.network.jwtSubject
import com.meowl.was2up.user.data.UserRepository
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import com.meowl.was2up.appointment.domain.AppointmentDetail as DomainDetail
import com.meowl.was2up.appointment.domain.AppointmentPhase as DomainPhase
import com.meowl.was2up.appointment.domain.AppointmentSummary as DomainSummary
import com.meowl.was2up.appointment.domain.Participant as DomainParticipant
import com.meowl.was2up.appointment.domain.RecommendedStation as DomainStation
import com.meowl.was2up.appointment.domain.StartPoint as DomainStart

/**
 * 화면 계층의 약속 저장소들([AppointmentRepository], [AppointmentEditRepository], [ParticipantRepository],
 * [MyParticipationRepository])을 서버 API로 구현한다(FR-A-01~09).
 * 실패는 [AppError]로, 없는 약속이거나 내가 참여자가 아니면 [AppointmentNotFoundException]으로 던진다.
 */
@Singleton
class RemoteAppointmentRepository @Inject constructor(
    private val remote: com.meowl.was2up.appointment.data.AppointmentRepository,
    private val users: UserRepository,
    private val tokens: TokenStore,
) : AppointmentRepository, AppointmentEditRepository, ParticipantRepository, MyParticipationRepository {

    override suspend fun getAppointments(filter: AppointmentFilter) =
        when (filter) {
            AppointmentFilter.UPCOMING -> remote.upcoming()
            AppointmentFilter.PAST -> remote.past()
        }.getOrThrow().map { it.toDomain() }

    override suspend fun getAppointment(id: Long): DomainDetail {
        val detail = remote.detail(id).getOrElse { throw it.asNotFoundIfMissing(id) }
        return detail.toDomain(myUserId())
    }

    override suspend fun createAppointment(title: String, startsAt: Instant): DomainDetail =
        remote.create(title, startsAt).getOrThrow().toDomain(myUserId())

    override suspend fun updateAppointment(id: Long, title: String, startsAt: Instant): DomainDetail =
        remote.update(id, title, startsAt).getOrThrow().toDomain(myUserId())

    override suspend fun cancelAppointment(id: Long) {
        remote.cancel(id).getOrThrow()
    }

    override suspend fun deleteAppointment(id: Long) {
        remote.delete(id).getOrThrow()
    }

    override suspend fun searchUsers(nickname: String): List<UserSummary> =
        users.search(nickname).getOrThrow().map { UserSummary(id = it.id, nickname = it.nickname) }

    override suspend fun joinByCode(code: String): Long = remote.join(code).getOrThrow().id

    override suspend fun invite(appointmentId: Long, userId: Long): DomainDetail =
        remote.invite(appointmentId, userId).getOrThrow().toDomain(myUserId())

    override suspend fun removeParticipant(appointmentId: Long, userId: Long) {
        remote.removeParticipant(appointmentId, userId).getOrThrow()
    }

    override suspend fun getMyHome(): DomainStart? {
        val me = users.me().getOrThrow()
        val lat = me.homeLat ?: return null
        val lng = me.homeLng ?: return null
        return DomainStart(label = null, address = me.homeAddress, lat = lat, lng = lng)
    }

    override suspend fun updateMine(appointmentId: Long, start: DomainStart?, keywords: List<String>): DomainDetail {
        val request = UpdateMyParticipationRequest(
            startLabel = start?.label,
            startAddress = start?.address,
            startLat = start?.lat,
            startLng = start?.lng,
            keywords = keywords,
        )
        return remote.updateMine(appointmentId, request).getOrThrow().toDomain(myUserId())
    }

    /** 토큰의 `sub`로 알 수 있으면 네트워크를 쓰지 않고, 못 읽으면 `GET /users/me`로 확인한다. */
    private suspend fun myUserId(): Long =
        tokens.accessToken?.let(::jwtSubject) ?: users.me().getOrThrow().id

    private fun Throwable.asNotFoundIfMissing(id: Long): Throwable =
        if (this is AppError && (kind == AppError.Kind.NOT_FOUND || kind == AppError.Kind.FORBIDDEN)) {
            AppointmentNotFoundException(id)
        } else {
            this
        }
}

internal fun AppointmentPhase.toDomain() = when (this) {
    AppointmentPhase.UPCOMING -> DomainPhase.UPCOMING
    AppointmentPhase.PAST -> DomainPhase.PAST
    AppointmentPhase.CANCELED -> DomainPhase.CANCELED
}

internal fun AppointmentSummary.toDomain() = DomainSummary(
    id = id,
    title = title,
    startsAt = startsAt,
    phase = status.toDomain(),
    keywords = keywords,
    participantCount = invitedCount,
    hostNickname = hostNickname,
)

internal fun AppointmentDetail.toDomain(myUserId: Long) = DomainDetail(
    id = id,
    title = title,
    startsAt = startsAt,
    phase = status.toDomain(),
    isHost = hostId == myUserId,
    inviteCode = inviteCode,
    confirmedRestaurant = confirmedRestaurant?.let {
        com.meowl.was2up.appointment.domain.MeetingPlace(it.name, it.category, it.address, it.lat, it.lng, it.placeUrl)
    },
    keywords = keywords,
    participants = participants.map {
        DomainParticipant(
            userId = it.userId,
            nickname = it.nickname,
            isHost = it.isHost,
            start = it.start?.let { s -> DomainStart(s.label, s.address, s.lat, s.lng, s.fromHome) },
            keywords = it.keywords,
            isMe = it.userId == myUserId,
        )
    },
    recommendations = recommendations.sortedBy { it.rank }.map { DomainStation(rank = it.rank, stationName = it.stationName) },
    confirmedStationName = confirmedStation?.stationName,
)
