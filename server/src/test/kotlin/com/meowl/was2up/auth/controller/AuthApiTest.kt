package com.meowl.was2up.auth.controller

import com.jayway.jsonpath.JsonPath
import com.meowl.was2up.FakeKakaoConfig
import com.meowl.was2up.FakeKakaoUserClient
import com.meowl.was2up.TestcontainersConfig
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.transaction.annotation.Transactional
import kotlin.test.assertEquals

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig::class, FakeKakaoConfig::class)
@Transactional
class AuthApiTest {
    @Autowired lateinit var mockMvc: MockMvc

    @Autowired lateinit var kakao: FakeKakaoUserClient

    private fun login(kakaoAccessToken: String) =
        mockMvc.perform(
            post("/api/v1/auth/kakao")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"kakaoAccessToken":"$kakaoAccessToken"}"""),
        )

    private fun jwtFrom(body: String): String = JsonPath.read(body, "$.accessToken")

    @Test
    fun `처음 로그인하면 isNewUser가 true이고 받은 토큰으로 내 프로필을 읽는다`() {
        kakao.register("kakao-token-a", 111L)

        val body =
            login("kakao-token-a")
                .andExpect(status().isOk)
                .andExpect(jsonPath("$.isNewUser").value(true))
                .andReturn().response.contentAsString

        mockMvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer ${jwtFrom(body)}"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.nickname").doesNotExist())
    }

    @Test
    fun `프로필 입력 전에 다시 로그인해도 같은 사용자이고 isNewUser는 true이다`() {
        kakao.register("kakao-token-b", 222L)
        val firstJwt = jwtFrom(login("kakao-token-b").andReturn().response.contentAsString)

        val secondBody =
            login("kakao-token-b")
                .andExpect(status().isOk)
                .andExpect(jsonPath("$.isNewUser").value(true))
                .andReturn().response.contentAsString

        assertEquals(userIdOf(firstJwt), userIdOf(jwtFrom(secondBody)))
    }

    @Test
    fun `프로필을 저장한 뒤 다시 로그인하면 같은 사용자이고 isNewUser는 false이다`() {
        kakao.register("kakao-token-c", 333L)
        val firstBody = login("kakao-token-c").andReturn().response.contentAsString
        val firstJwt = jwtFrom(firstBody)
        val userId = userIdOf(firstJwt)
        mockMvc.perform(
            put("/api/v1/users/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer $firstJwt")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"nickname":"미미","homeAddress":"서울 동작구 흑석동","homeLat":37.5086,"homeLng":126.9637}"""),
        ).andExpect(status().isOk)

        val secondBody =
            login("kakao-token-c")
                .andExpect(status().isOk)
                .andExpect(jsonPath("$.isNewUser").value(false))
                .andReturn().response.contentAsString

        assertEquals(userId, userIdOf(jwtFrom(secondBody)))
    }

    @Test
    fun `카카오가 거부한 토큰은 401 UNAUTHORIZED이다`() {
        login("not-registered-token")
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
    }

    @Test
    fun `카카오 토큰이 비어 있으면 400 INVALID_REQUEST이다`() {
        login("")
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
    }

    /** 토큰의 sub(사용자 id)를 읽는다. 서명 검증은 서버가 하므로 여기서는 payload만 해석한다. */
    private fun userIdOf(jwt: String): String {
        val payload = String(java.util.Base64.getUrlDecoder().decode(jwt.split(".")[1]))
        return JsonPath.read(payload, "$.sub")
    }

    @Test
    fun `카카오가 준 이메일이 내 프로필에 저장된다`() {
        kakao.register("kakao-token-mail", 444L, email = "Mail.Test@Example.com")

        val body = login("kakao-token-mail").andExpect(status().isOk).andReturn().response.contentAsString

        mockMvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer ${jwtFrom(body)}"))
            .andExpect(jsonPath("$.email").value("Mail.Test@Example.com"))
    }

    @Test
    fun `이미 다른 사람이 쓰는 이메일이면 로그인은 되고 이메일은 비어 있다`() {
        kakao.register("kakao-token-dup1", 555L, email = "dup@example.com")
        kakao.register("kakao-token-dup2", 556L, email = "DUP@example.com")
        login("kakao-token-dup1").andExpect(status().isOk)

        val body = login("kakao-token-dup2").andExpect(status().isOk).andReturn().response.contentAsString

        mockMvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer ${jwtFrom(body)}"))
            .andExpect(jsonPath("$.email").doesNotExist())
    }
}
