package com.meowl.was2up.auth.config

import com.meowl.was2up.user.repository.UserRepository
import org.springframework.core.convert.converter.Converter
import org.springframework.security.authentication.AbstractAuthenticationToken
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter
import org.springframework.stereotype.Component

/**
 * 서명과 만료가 맞아도 토큰의 주인(`sub`)이 DB에 없으면 401로 거부한다.
 * 발급한 토큰은 회수할 수 없으므로, 탈퇴한 사용자의 토큰은 여기서 막는다(FR-U-05).
 */
@Component
class ExistingUserAuthenticationConverter(
    private val users: UserRepository,
) : Converter<Jwt, AbstractAuthenticationToken> {
    private val delegate = JwtAuthenticationConverter()

    override fun convert(source: Jwt): AbstractAuthenticationToken {
        val userId = source.subject?.toLongOrNull()
        if (userId == null || !users.existsById(userId)) {
            throw InvalidBearerTokenException("존재하지 않는 사용자의 토큰입니다.")
        }
        return requireNotNull(delegate.convert(source))
    }
}
