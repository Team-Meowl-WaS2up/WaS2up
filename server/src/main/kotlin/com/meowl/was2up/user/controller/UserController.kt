package com.meowl.was2up.user.controller

import com.meowl.was2up.user.dto.UpdateProfileRequest
import com.meowl.was2up.user.dto.UserResponse
import com.meowl.was2up.user.service.UserService
import jakarta.validation.Valid
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/users")
class UserController(
    private val userService: UserService,
) {
    @GetMapping("/me")
    fun getMe(
        @AuthenticationPrincipal jwt: Jwt,
    ): UserResponse = userService.getMe(userId(jwt))

    @PutMapping("/me")
    fun updateMe(
        @AuthenticationPrincipal jwt: Jwt,
        @Valid @RequestBody request: UpdateProfileRequest,
    ): UserResponse = userService.updateMe(userId(jwt), request)

    private fun userId(jwt: Jwt): Long = requireNotNull(jwt.subject) { "토큰에 사용자 id(sub)가 없습니다." }.toLong()
}
