package com.meowl.was2up.common.ui

import com.meowl.was2up.R
import com.meowl.was2up.common.network.AppError
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

class ErrorStateTest {
    @Test
    fun `오프라인은 연결 확인 문구를 보인다`() {
        assertEquals(R.string.common_error_network, IOException().toErrorState().messageRes)
        assertEquals(R.string.common_error_network, AppError(AppError.Kind.NETWORK).toErrorState().messageRes)
    }

    @Test
    fun `서버나 알 수 없는 오류는 일반 문구를 보인다`() {
        assertEquals(R.string.common_error, AppError(AppError.Kind.SERVER).toErrorState().messageRes)
        assertEquals(R.string.common_error, IllegalStateException().toErrorState().messageRes)
    }
}
