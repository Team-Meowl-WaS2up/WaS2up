package com.meowl.was2up.common.error

import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

/** 스프링 컨텍스트나 DB 없이 예외 처리기만 검증한다. */
class GlobalExceptionHandlerTest {
    private val mockMvc: MockMvc =
        MockMvcBuilders
            .standaloneSetup(ThrowingController())
            .setControllerAdvice(GlobalExceptionHandler())
            .build()

    @Test
    fun `ApiException은 오류 코드의 상태와 코드 이름으로 응답한다`() {
        mockMvc.perform(get("/test/forbidden"))
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value("FORBIDDEN"))
            .andExpect(jsonPath("$.message").value("주선자만 할 수 있습니다."))
    }

    @Test
    fun `검증에 실패하면 400 INVALID_REQUEST이고 어느 필드인지 알려준다`() {
        mockMvc.perform(post("/test/validate").contentType(MediaType.APPLICATION_JSON).content("""{"name":""}"""))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
            .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("name")))
    }

    @Test
    fun `JSON이 깨졌으면 400 INVALID_REQUEST이다`() {
        mockMvc.perform(post("/test/validate").contentType(MediaType.APPLICATION_JSON).content("{broken"))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
    }

    @Test
    fun `필수 쿼리 파라미터가 없으면 400 INVALID_REQUEST이다`() {
        mockMvc.perform(get("/test/param"))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
    }

    @Test
    fun `예상하지 못한 예외는 내부 내용을 숨기고 500 INTERNAL_ERROR로 응답한다`() {
        mockMvc.perform(get("/test/boom"))
            .andExpect(status().isInternalServerError)
            .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
            .andExpect(jsonPath("$.message").value(ErrorCode.INTERNAL_ERROR.defaultMessage))
    }

    data class NameRequest(
        @field:NotBlank val name: String,
    )

    @RestController
    class ThrowingController {
        @GetMapping("/test/forbidden")
        fun forbidden(): Nothing = throw ApiException(ErrorCode.FORBIDDEN, "주선자만 할 수 있습니다.")

        @PostMapping("/test/validate")
        fun validate(
            @Valid @RequestBody request: NameRequest,
        ) = request

        @GetMapping("/test/param")
        fun param(
            @RequestParam q: String,
        ) = q

        @GetMapping("/test/boom")
        fun boom(): Nothing = throw IllegalStateException("DB 비밀번호가 들어간 내부 메시지")
    }
}
