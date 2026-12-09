package com.meowl.was2up

import com.meowl.was2up.auth.service.JwtTokenProvider
import com.meowl.was2up.user.entity.User
import com.meowl.was2up.user.repository.UserRepository
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.HttpHeaders
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig::class)
class HealthCheckTest {
    @Autowired
    lateinit var mockMvc: MockMvc

    @Autowired
    lateinit var tokenProvider: JwtTokenProvider

    @Autowired
    lateinit var users: UserRepository

    @Test
    fun `로그인하지 않아도 헬스 체크는 UP이다`() {
        mockMvc.perform(get("/api/v1/health"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.status").value("UP"))
    }

    @Test
    fun `로그인한 사용자가 없는 경로를 부르면 NOT_FOUND 오류 형식으로 응답한다`() {
        val user = users.findByKakaoId(999_001L) ?: users.saveAndFlush(User(kakaoId = 999_001L))
        val token = tokenProvider.issue(requireNotNull(user.id))

        mockMvc.perform(get("/api/v1/nothing").header(HttpHeaders.AUTHORIZATION, "Bearer $token"))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value("NOT_FOUND"))
    }

    @Test
    fun `로그인하지 않고 없는 경로를 불러도 UNAUTHORIZED 오류 형식으로 응답한다`() {
        mockMvc.perform(get("/api/v1/nothing"))
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
    }
}
