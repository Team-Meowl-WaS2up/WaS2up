package com.meowl.was2up.appointment.controller

import com.meowl.was2up.appointment.dto.AppointmentDetailResponse
import com.meowl.was2up.appointment.dto.AppointmentSummaryResponse
import com.meowl.was2up.appointment.dto.ConfirmPlaceRequest
import com.meowl.was2up.appointment.dto.ConfirmRestaurantRequest
import com.meowl.was2up.appointment.dto.CreateAppointmentRequest
import com.meowl.was2up.appointment.dto.UpdateAppointmentRequest
import com.meowl.was2up.appointment.service.AppointmentFilter
import com.meowl.was2up.appointment.service.AppointmentService
import com.meowl.was2up.auth.controller.userId
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/appointments")
class AppointmentController(
    private val appointmentService: AppointmentService,
) {
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(
        @AuthenticationPrincipal jwt: Jwt,
        @Valid @RequestBody request: CreateAppointmentRequest,
    ): AppointmentDetailResponse = appointmentService.create(jwt.userId(), request)

    @GetMapping
    fun list(
        @AuthenticationPrincipal jwt: Jwt,
        @RequestParam(defaultValue = "upcoming") filter: String,
    ): List<AppointmentSummaryResponse> = appointmentService.list(jwt.userId(), AppointmentFilter.from(filter))

    @GetMapping("/{id}")
    fun getDetail(
        @AuthenticationPrincipal jwt: Jwt,
        @PathVariable id: Long,
    ): AppointmentDetailResponse = appointmentService.getDetail(jwt.userId(), id)

    @PatchMapping("/{id}")
    fun update(
        @AuthenticationPrincipal jwt: Jwt,
        @PathVariable id: Long,
        @Valid @RequestBody request: UpdateAppointmentRequest,
    ): AppointmentDetailResponse = appointmentService.update(jwt.userId(), id, request)

    @PostMapping("/{id}/cancel")
    fun cancel(
        @AuthenticationPrincipal jwt: Jwt,
        @PathVariable id: Long,
    ): AppointmentDetailResponse = appointmentService.cancel(jwt.userId(), id)

    @PutMapping("/{id}/place")
    fun confirmPlace(
        @AuthenticationPrincipal jwt: Jwt,
        @PathVariable id: Long,
        @Valid @RequestBody request: ConfirmPlaceRequest,
    ): AppointmentDetailResponse = appointmentService.confirmPlace(jwt.userId(), id, request.rank)

    @DeleteMapping("/{id}/place")
    fun clearPlace(
        @AuthenticationPrincipal jwt: Jwt,
        @PathVariable id: Long,
    ): AppointmentDetailResponse = appointmentService.clearPlace(jwt.userId(), id)

    @PutMapping("/{id}/restaurant")
    fun confirmRestaurant(
        @AuthenticationPrincipal jwt: Jwt,
        @PathVariable id: Long,
        @Valid @RequestBody request: ConfirmRestaurantRequest,
    ): AppointmentDetailResponse = appointmentService.confirmRestaurant(jwt.userId(), id, request)

    @DeleteMapping("/{id}/restaurant")
    fun clearRestaurant(
        @AuthenticationPrincipal jwt: Jwt,
        @PathVariable id: Long,
    ): AppointmentDetailResponse = appointmentService.clearRestaurant(jwt.userId(), id)

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(
        @AuthenticationPrincipal jwt: Jwt,
        @PathVariable id: Long,
    ) = appointmentService.delete(jwt.userId(), id)
}
