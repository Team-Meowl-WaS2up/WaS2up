package com.meowl.was2up.user.controller

import com.meowl.was2up.auth.controller.userId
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
    ): UserResponse = userService.getMe(jwt.userId())

    @PutMapping("/me")
    fun updateMe(
        @AuthenticationPrincipal jwt: Jwt,
        @Valid @RequestBody request: UpdateProfileRequest,
    ): UserResponse = userService.updateMe(jwt.userId(), request)
}
