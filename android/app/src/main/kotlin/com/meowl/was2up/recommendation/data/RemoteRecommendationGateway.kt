package com.meowl.was2up.recommendation.data

import com.meowl.was2up.appointment.data.AppointmentDetail
import com.meowl.was2up.appointment.data.AppointmentRepository
import com.meowl.was2up.appointment.data.SaveRecommendationsRequest
import com.meowl.was2up.appointment.data.ConfirmedRestaurant
import com.meowl.was2up.appointment.domain.MeetingPlace
import com.meowl.was2up.recommendation.LatLng
import com.meowl.was2up.recommendation.PlaceLookupClient
import com.meowl.was2up.recommendation.domain.MyProfile
import com.meowl.was2up.recommendation.domain.RecommendationGateway
import com.meowl.was2up.user.data.UserRepository
import javax.inject.Inject

class RemoteRecommendationGateway @Inject constructor(
    private val appointments: AppointmentRepository,
    private val users: UserRepository,
    private val lookup: PlaceLookupClient,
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

    override suspend fun confirmRestaurant(id: Long, place: MeetingPlace): AppointmentDetail =
        appointments.confirmRestaurant(
            id,
            ConfirmedRestaurant(place.name, place.category, place.address, place.lat, place.lng, place.placeUrl),
        ).getOrThrow()

    override suspend fun clearRestaurant(id: Long): AppointmentDetail = appointments.clearRestaurant(id).getOrThrow()

    override suspend fun lookupPlace(poiId: String, lat: Double, lng: Double): MeetingPlace? {
        val found = lookup.findPlace(poiId, LatLng(lat, lng)) ?: return null
        val at = found.location ?: LatLng(lat, lng)
        return MeetingPlace(found.name, found.category, found.address, at.lat, at.lng, found.placeUrl)
    }
}
