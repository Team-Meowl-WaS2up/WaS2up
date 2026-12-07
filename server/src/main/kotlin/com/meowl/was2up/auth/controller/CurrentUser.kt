package com.meowl.was2up.auth.controller

import org.springframework.security.oauth2.jwt.Jwt

/** 서버가 발급한 JWT의 `sub`(사용자 id). */
fun Jwt.userId(): Long = requireNotNull(subject) { "토큰에 사용자 id(sub)가 없습니다." }.toLong()
