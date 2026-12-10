package com.meowl.was2up.appointment.controller

import com.meowl.was2up.appointment.dto.AppointmentDetailResponse
import com.meowl.was2up.appointment.dto.InviteParticipantRequest
import com.meowl.was2up.appointment.dto.JoinAppointmentRequest
import com.meowl.was2up.appointment.dto.UpdateMyParticipationRequest
import com.meowl.was2up.appointment.service.ParticipantService
import com.meowl.was2up.auth.controller.userId
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

/** 초대 링크로 약속에 들어온다. 약속 id가 아닌 코드로 찾으므로 약속 경로 밖에 둔다. */
@RestController
@RequestMapping("/api/v1/appointments/join")
class JoinController(
    private val participantService: ParticipantService,
) {
    @PostMapping
    fun join(
        @AuthenticationPrincipal jwt: Jwt,
        @Valid @RequestBody request: JoinAppointmentRequest,
    ): AppointmentDetailResponse = participantService.join(jwt.userId(), request.code)
}

@RestController
@RequestMapping("/api/v1/appointments/{appointmentId}/participants")
class ParticipantController(
    private val participantService: ParticipantService,
) {
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun invite(
        @AuthenticationPrincipal jwt: Jwt,
        @PathVariable appointmentId: Long,
        @Valid @RequestBody request: InviteParticipantRequest,
    ): AppointmentDetailResponse = participantService.invite(jwt.userId(), appointmentId, request.userId)

    @PutMapping("/me")
    fun updateMine(
        @AuthenticationPrincipal jwt: Jwt,
        @PathVariable appointmentId: Long,
        @Valid @RequestBody request: UpdateMyParticipationRequest,
    ): AppointmentDetailResponse = participantService.updateMine(jwt.userId(), appointmentId, request)

    @DeleteMapping("/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun remove(
        @AuthenticationPrincipal jwt: Jwt,
        @PathVariable appointmentId: Long,
        @PathVariable userId: Long,
    ) = participantService.remove(jwt.userId(), appointmentId, userId)
}
