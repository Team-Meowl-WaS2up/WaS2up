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

    private fun user(nickname: String?) = users.saveAndFlush(User(kakaoId = nextKakaoId++, nickname = nickname))

    private fun search(
        me: User,
        query: String,
    ): ResultActions =
        mockMvc.perform(
            get("/api/v1/users")
                .param("nickname", query)
                .header(HttpHeaders.AUTHORIZATION, "Bearer ${tokenProvider.issue(requireNotNull(me.id))}"),
        )

    @Test
    fun `닉네임의 일부만 입력해도 찾고 id와 닉네임만 돌려준다`() {
        val me = user("검색하는사람")
        val target = user("보미")

        search(me, "보")
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].id").value(target.id))
            .andExpect(jsonPath("$[0].nickname").value("보미"))
            .andExpect(jsonPath("$[0].homeAddress").doesNotExist())
    }

    @Test
    fun `영문 대소문자를 구분하지 않는다`() {
        val me = user("검색하는사람")
        user("MiMi")

        search(me, "mim").andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].nickname").value("MiMi"))
    }

    @Test
    fun `검색어 앞뒤 공백은 무시한다`() {
        val me = user("검색하는사람")
        user("보미")

        search(me, "  보미  ").andExpect(jsonPath("$.length()").value(1))
    }

    @Test
    fun `본인은 결과에서 빠진다`() {
        val me = user("미미")

        search(me, "미미").andExpect(status().isOk).andExpect(jsonPath("$.length()").value(0))
    }

    @Test
    fun `닉네임이 아직 없는 사용자는 결과에 나오지 않는다`() {
        val me = user("검색하는사람")
        user(null)

        search(me, "사람").andExpect(jsonPath("$.length()").value(0))
    }

    @Test
    fun `결과는 최대 20건이고 닉네임 순이다`() {
        val me = user("검색하는사람")
        (1..25).forEach { user("친구%02d".format(it)) }

        search(me, "친구")
            .andExpect(jsonPath("$.length()").value(20))
            .andExpect(jsonPath("$[0].nickname").value("친구01"))
            .andExpect(jsonPath("$[19].nickname").value("친구20"))
    }

    @Test
    fun `퍼센트와 밑줄은 와일드카드가 아니라 글자로 찾는다`() {
        val me = user("검색하는사람")
        user("a%b")
        user("axb")
        user("a_b")

        search(me, "%").andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].nickname").value("a%b"))
        search(me, "_").andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].nickname").value("a_b"))
    }

    @Test
    fun `검색어가 공백뿐이면 400이다`() {
        search(user("미미"), "   ")
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
    }

    @Test
    fun `검색어 파라미터가 없으면 400이다`() {
        val me = user("미미")

        mockMvc.perform(get("/api/v1/users").header(HttpHeaders.AUTHORIZATION, "Bearer ${tokenProvider.issue(requireNotNull(me.id))}"))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
    }

    @Test
    fun `로그인하지 않고 검색하면 401이다`() {
        mockMvc.perform(get("/api/v1/users").param("nickname", "미미")).andExpect(status().isUnauthorized)
    }
}
