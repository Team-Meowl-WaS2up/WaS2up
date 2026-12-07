package com.meowl.was2up.common.session

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SessionManagerTest {
    @Test
    fun `토큰이 없으면 로그아웃 상태로 시작한다`() {
        assertEquals(SessionState.LOGGED_OUT, SessionManager(FakeTokenStore()).state.value)
    }

    @Test
    fun `토큰이 있고 프로필을 마쳤으면 바로 홈으로 갈 수 있다`() {
        val session = SessionManager(FakeTokenStore("jwt", profileComplete = true))
        assertEquals(SessionState.READY, session.state.value)
    }

    @Test
    fun `가입 직후에는 프로필 입력이 필요하고 저장하면 READY가 된다`() {
        val store = FakeTokenStore()
        val session = SessionManager(store)
        session.onLoggedIn("jwt", isNewUser = true)
        assertEquals(SessionState.NEEDS_PROFILE, session.state.value)
        session.onProfileCompleted()
        assertEquals(SessionState.READY, session.state.value)
    }

    @Test
    fun `기존 사용자가 로그인하면 바로 READY다`() {
        val session = SessionManager(FakeTokenStore())
        session.onLoggedIn("jwt", isNewUser = false)
        assertEquals(SessionState.READY, session.state.value)
    }

    @Test
    fun `로그아웃하면 저장된 토큰이 지워지고 로그아웃 상태가 된다`() {
        val store = FakeTokenStore("jwt", profileComplete = true)
        val session = SessionManager(store)
        session.onLoggedOut()
        assertNull(store.accessToken)
        assertEquals(SessionState.LOGGED_OUT, session.state.value)
    }

    @Test
    fun `토큰이 거부되면 로그아웃 상태가 된다`() {
        val store = FakeTokenStore("jwt", profileComplete = true)
        val session = SessionManager(store)
        session.onUnauthorized()
        assertNull(store.accessToken)
        assertEquals(SessionState.LOGGED_OUT, session.state.value)
    }
}
