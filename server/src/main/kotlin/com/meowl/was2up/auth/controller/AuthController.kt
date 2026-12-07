package com.meowl.was2up.auth.controller

import com.meowl.was2up.auth.dto.KakaoLoginRequest
import com.meowl.was2up.auth.dto.LoginResponse
import com.meowl.was2up.auth.service.AuthService
import jakarta.validation.Valid
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/auth")
class AuthController(
    private val authService: AuthService,
) {
    @PostMapping("/kakao")
    fun loginWithKakao(
        @Valid @RequestBody request: KakaoLoginRequest,
    ): LoginResponse = authService.loginWithKakao(request.kakaoAccessToken)
}
