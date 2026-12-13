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
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.transaction.annotation.Transactional

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig::class)
@Transactional
class UserApiTest {
    @Autowired lateinit var mockMvc: MockMvc

    @Autowired lateinit var users: UserRepository

    @Autowired lateinit var tokenProvider: JwtTokenProvider

    private var nextKakaoId = 5000L

    private fun newUser(nickname: String? = null) = users.saveAndFlush(User(kakaoId = nextKakaoId++, nickname = nickname))

    private fun bearer(user: User) = "Bearer ${tokenProvider.issue(requireNotNull(user.id))}"

    private fun profileJson(
        nickname: String = "미미",
        address: String? = "서울 동작구 흑석동",
        lat: Double = 37.5086,
        lng: Double = 126.9637,
    ): String {
        val addressField = if (address == null) "" else """"homeAddress":"$address","""
        return """{"nickname":"$nickname",$addressField"homeLat":$lat,"homeLng":$lng}"""
    }

    private fun saveProfile(
        user: User,
        json: String,
    ): ResultActions =
        mockMvc.perform(
            put("/api/v1/users/me")
                .header(HttpHeaders.AUTHORIZATION, bearer(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json),
        )

    @Test
    fun `토큰 없이 내 프로필을 부르면 401 UNAUTHORIZED이다`() {
        mockMvc.perform(get("/api/v1/users/me"))
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
    }

    @Test
    fun `위조한 토큰은 401 UNAUTHORIZED이다`() {
        val real = tokenProvider.issue(1L)
        val forged = real.dropLast(4) + "abcd"

        mockMvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer $forged"))
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
    }

    @Test
    fun `프로필 입력 전에는 닉네임과 주소가 비어 있다`() {
        val user = newUser()

        mockMvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, bearer(user)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.id").value(user.id))
            .andExpect(jsonPath("$.nickname").doesNotExist())
            .andExpect(jsonPath("$.homeLat").doesNotExist())
    }

    @Test
    fun `프로필을 저장하면 닉네임 앞뒤 공백을 지우고 좌표와 함께 다시 읽힌다`() {
        val user = newUser()

        saveProfile(user, profileJson(nickname = "  미미  "))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.nickname").value("미미"))

        mockMvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, bearer(user)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.homeAddress").value("서울 동작구 흑석동"))
            .andExpect(jsonPath("$.homeLat").value(37.5086))
            .andExpect(jsonPath("$.homeLng").value(126.9637))
    }

    @Test
    fun `닉네임이 공백뿐이면 400 INVALID_REQUEST이다`() {
        saveProfile(newUser(), profileJson(nickname = "   "))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
    }

    @Test
    fun `닉네임이 20자를 넘으면 400 INVALID_REQUEST이다`() {
        saveProfile(newUser(), profileJson(nickname = "가".repeat(21)))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
    }

    @Test
    fun `위도가 범위를 벗어나면 400 INVALID_REQUEST이다`() {
        saveProfile(newUser(), profileJson(lat = 91.0))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
    }

    @Test
    fun `집 주소가 빠지면 400 INVALID_REQUEST이다`() {
        saveProfile(newUser(), profileJson(address = null))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
    }

    @Test
    fun `이미 쓰는 닉네임이면 409 NICKNAME_ALREADY_EXISTS이다`() {
        newUser(nickname = "미미")

        saveProfile(newUser(), profileJson(nickname = "미미"))
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value("NICKNAME_ALREADY_EXISTS"))
    }

    @Test
    fun `내 닉네임을 그대로 두고 주소만 고쳐도 저장된다`() {
        val user = newUser()
        saveProfile(user, profileJson(nickname = "미미")).andExpect(status().isOk)

        saveProfile(user, profileJson(nickname = "미미", address = "서울 관악구 신림동", lat = 37.48, lng = 126.93))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.homeAddress").value("서울 관악구 신림동"))
    }

    @Test
    fun `탈퇴해서 사라진 사용자의 토큰은 401 UNAUTHORIZED이다`() {
        val user = newUser(nickname = "미미")
        val header = bearer(user)
        users.deleteById(requireNotNull(user.id))
        users.flush()

        mockMvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, header))
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
    }
}
