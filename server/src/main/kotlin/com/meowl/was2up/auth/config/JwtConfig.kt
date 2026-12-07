package com.meowl.was2up.auth.config

import com.nimbusds.jose.jwk.source.ImmutableSecret
import com.nimbusds.jose.proc.SecurityContext
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.oauth2.jose.jws.MacAlgorithm
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.oauth2.jwt.JwtEncoder
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

/** 서버가 발급하고 검증하는 JWT(HS256)의 인코더·디코더. */
@Configuration
@EnableConfigurationProperties(JwtProperties::class)
class JwtConfig {
    @Bean
    fun jwtEncoder(properties: JwtProperties): JwtEncoder = NimbusJwtEncoder(ImmutableSecret<SecurityContext>(secretKey(properties)))

    @Bean
    fun jwtDecoder(properties: JwtProperties): JwtDecoder =
        NimbusJwtDecoder.withSecretKey(secretKey(properties)).macAlgorithm(MacAlgorithm.HS256).build()

    private fun secretKey(properties: JwtProperties): SecretKey = SecretKeySpec(properties.secret.toByteArray(Charsets.UTF_8), "HmacSHA256")
}
