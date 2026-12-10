package com.meowl.was2up.recommendation.data

import com.meowl.was2up.appointment.data.AppointmentDetail
import com.meowl.was2up.appointment.data.AppointmentRepository
import com.meowl.was2up.appointment.data.SaveRecommendationsRequest
import com.meowl.was2up.recommendation.LatLng
import com.meowl.was2up.recommendation.domain.MyProfile
import com.meowl.was2up.recommendation.domain.RecommendationGateway
import com.meowl.was2up.user.data.UserRepository
import javax.inject.Inject

class RemoteRecommendationGateway @Inject constructor(
    private val appointments: AppointmentRepository,
    private val users: UserRepository,
) : RecommendationGateway {
    override suspend fun appointment(id: Long): AppointmentDetail = appointments.detail(id).getOrThrow()

    override suspend fun me(): MyProfile {
        val user = users.me().getOrThrow()
        val lat = user.homeLat
        val lng = user.homeLng
        return MyProfile(user.id, if (lat != null && lng != null) LatLng(lat, lng) else null)
    }

    override suspend fun save(id: Long, request: SaveRecommendationsRequest): AppointmentDetail =
        appointments.saveRecommendations(id, request).getOrThrow()

    override suspend fun confirmPlace(id: Long, rank: Int): AppointmentDetail = appointments.confirmPlace(id, rank).getOrThrow()

    override suspend fun clearPlace(id: Long): AppointmentDetail = appointments.clearPlace(id).getOrThrow()
}
