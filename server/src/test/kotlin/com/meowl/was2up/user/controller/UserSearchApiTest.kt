package com.meowl.was2up.user.controller

import com.meowl.was2up.TestcontainersConfig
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
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.transaction.annotation.Transactional

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig::class)
@Transactional
class UserSearchApiTest {
    @Autowired lateinit var mockMvc: MockMvc

    @Autowired lateinit var users: UserRepository

    @Autowired lateinit var tokenProvider: JwtTokenProvider

    private var nextKakaoId = 30000L

    private fun user(
        nickname: String?,
        email: String?,
    ) = users.saveAndFlush(User(kakaoId = nextKakaoId++, nickname = nickname, email = email))

    private fun search(
        me: User,
        query: String,
    ): ResultActions =
        mockMvc.perform(
            get("/api/v1/users")
                .param("email", query)
                .header(HttpHeaders.AUTHORIZATION, "Bearer ${tokenProvider.issue(requireNotNull(me.id))}"),
        )

    @Test
    fun `이메일이 같은 사용자를 찾고 id와 닉네임만 돌려준다`() {
        val me = user("검색하는사람", "me@example.com")
        val target = user("보미", "bomi@example.com")

        search(me, "bomi@example.com")
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].id").value(target.id))
            .andExpect(jsonPath("$[0].nickname").value("보미"))
            .andExpect(jsonPath("$[0].email").doesNotExist())
            .andExpect(jsonPath("$[0].homeAddress").doesNotExist())
    }

    @Test
    fun `대소문자와 앞뒤 공백을 무시한다`() {
        val me = user("나", "me@example.com")
        val target = user("보미", "Bomi@Example.com")

        search(me, "  bomi@example.COM ")
            .andExpect(jsonPath("$[0].id").value(target.id))
    }

    @Test
    fun `이메일의 일부만으로는 찾지 않는다`() {
        val me = user("나", "me@example.com")
        user("보미", "bomi@example.com")

        search(me, "bomi").andExpect(jsonPath("$.length()").value(0))
    }

    @Test
    fun `닉네임이 같아도 이메일로 정확한 사람을 찾는다`() {
        val me = user("나", "me@example.com")
        user("미미", "a@example.com")
        val second = user("미미", "b@example.com")

        search(me, "b@example.com")
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].id").value(second.id))
    }

    @Test
    fun `본인은 결과에서 빠진다`() {
        val me = user("나", "me@example.com")

        search(me, "me@example.com").andExpect(jsonPath("$.length()").value(0))
    }

    @Test
    fun `프로필을 입력하기 전인 사용자는 찾지 않는다`() {
        val me = user("나", "me@example.com")
        user(null, "new@example.com")

        search(me, "new@example.com").andExpect(jsonPath("$.length()").value(0))
    }

    @Test
    fun `빈 이메일은 400이다`() {
        val me = user("나", "me@example.com")

        search(me, "   ").andExpect(status().isBadRequest)
    }

    @Test
    fun `로그인하지 않으면 401이다`() {
        mockMvc.perform(get("/api/v1/users").param("email", "a@b.c")).andExpect(status().isUnauthorized)
    }
}
