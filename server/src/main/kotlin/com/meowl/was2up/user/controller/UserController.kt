package com.meowl.was2up.user.controller

import com.meowl.was2up.auth.controller.userId
import com.meowl.was2up.user.dto.UpdateProfileRequest
import com.meowl.was2up.user.dto.UserResponse
import com.meowl.was2up.user.dto.UserSearchResponse
import com.meowl.was2up.user.service.UserService
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/users")
class UserController(
    private val userService: UserService,
) {
    /** 약속에 초대할 사용자를 닉네임으로 찾는다(FR-A-07). */
    @GetMapping
    fun search(
        @AuthenticationPrincipal jwt: Jwt,
        @RequestParam nickname: String,
    ): List<UserSearchResponse> = userService.search(jwt.userId(), nickname)

    @GetMapping("/me")
    fun getMe(
        @AuthenticationPrincipal jwt: Jwt,
    ): UserResponse = userService.getMe(jwt.userId())

    @PutMapping("/me")
    fun updateMe(
        @AuthenticationPrincipal jwt: Jwt,
        @Valid @RequestBody request: UpdateProfileRequest,
    ): UserResponse = userService.updateMe(jwt.userId(), request)

    @DeleteMapping("/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun deleteMe(
        @AuthenticationPrincipal jwt: Jwt,
    ) = userService.deleteMe(jwt.userId())
}
