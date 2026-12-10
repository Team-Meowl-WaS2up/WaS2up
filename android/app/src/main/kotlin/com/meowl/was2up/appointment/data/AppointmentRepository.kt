package com.meowl.was2up.appointment.data

import com.meowl.was2up.common.network.apiCall
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/** 약속 API를 [Result]로 감싼다. 실패는 모두 [com.meowl.was2up.common.network.AppError]다. */
@Singleton
class AppointmentRepository @Inject constructor(
    private val api: AppointmentApi,
) {
    suspend fun upcoming() = apiCall { api.list("upcoming") }

    suspend fun past() = apiCall { api.list("past") }

    suspend fun create(title: String, startsAt: Instant) =
        apiCall { api.create(CreateAppointmentRequest(title.trim(), startsAt)) }

    suspend fun detail(id: Long) = apiCall { api.detail(id) }

    suspend fun update(id: Long, title: String? = null, startsAt: Instant? = null) =
        apiCall { api.update(id, UpdateAppointmentRequest(title?.trim(), startsAt)) }

    suspend fun delete(id: Long) = apiCall { api.delete(id) }

    suspend fun cancel(id: Long) = apiCall { api.cancel(id) }

    suspend fun join(code: String) = apiCall { api.join(JoinRequest(code)) }

    suspend fun invite(id: Long, userId: Long) = apiCall { api.invite(id, InviteRequest(userId)) }

    suspend fun removeParticipant(id: Long, userId: Long) = apiCall { api.removeParticipant(id, userId) }

    suspend fun confirmPlace(id: Long, rank: Int) = apiCall { api.confirmPlace(id, ConfirmPlaceRequest(rank)) }

    suspend fun confirmRestaurant(id: Long, restaurant: ConfirmedRestaurant) = apiCall { api.confirmRestaurant(id, restaurant) }

    suspend fun clearRestaurant(id: Long) = apiCall { api.clearRestaurant(id) }

    suspend fun clearPlace(id: Long) = apiCall { api.clearPlace(id) }

    suspend fun updateMine(id: Long, request: UpdateMyParticipationRequest) = apiCall { api.updateMine(id, request) }

    suspend fun saveRecommendations(id: Long, request: SaveRecommendationsRequest) =
        apiCall { api.saveRecommendations(id, request) }
}
