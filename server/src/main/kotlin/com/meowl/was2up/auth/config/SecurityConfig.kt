package com.meowl.was2up.auth.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpMethod
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.web.SecurityFilterChain

/** 로그인과 헬스 체크만 공개하고 나머지는 모두 JWT가 필요하다(NFR-05). */
@Configuration
class SecurityConfig {
    @Bean
    fun securityFilterChain(
        http: HttpSecurity,
        errorHandlers: RestAuthErrorHandlers,
        authenticationConverter: ExistingUserAuthenticationConverter,
    ): SecurityFilterChain {
        http
            .csrf { it.disable() }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .authorizeHttpRequests {
                it
                    .requestMatchers(HttpMethod.POST, "/api/v1/auth/kakao")
                    .permitAll()
                    .requestMatchers("/api/v1/health")
                    .permitAll()
                    .anyRequest()
                    .authenticated()
            }.exceptionHandling {
                it.authenticationEntryPoint(errorHandlers).accessDeniedHandler(errorHandlers)
            }.oauth2ResourceServer {
                it
                    .jwt { jwt -> jwt.jwtAuthenticationConverter(authenticationConverter) }
                    .authenticationEntryPoint(errorHandlers)
                    .accessDeniedHandler(errorHandlers)
            }
        return http.build()
    }
}
