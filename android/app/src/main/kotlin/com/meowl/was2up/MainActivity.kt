package com.meowl.was2up

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meowl.was2up.common.session.SessionState
import com.meowl.was2up.common.session.SessionViewModel
import com.meowl.was2up.common.ui.theme.Was2upTheme
import com.meowl.was2up.friend.FriendSelection
import com.meowl.was2up.friend.FriendStore
import com.meowl.was2up.friend.LocalFriendSelection
import com.meowl.was2up.navigation.LoginRoute
import com.meowl.was2up.navigation.MainRoute
import com.meowl.was2up.navigation.Was2upNavHost
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    private val sessionViewModel: SessionViewModel by viewModels()

    @Inject
    lateinit var friendStore: FriendStore

    /** 초대 링크(`was2up://join?code=...`)로 열렸을 때의 코드. 참여 화면으로 보낸 뒤 비운다. */
    private var pendingJoinCode by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) pendingJoinCode = joinCodeFrom(intent)
        enableEdgeToEdge()
        setContent {
            Was2upTheme {
                val session by sessionViewModel.state.collectAsStateWithLifecycle()
                // 로그인 전(프로필 입력 포함)은 로그인 화면, 준비되면 홈. 토큰이 만료돼 LOGGED_OUT이 되면 다시 로그인 화면으로 돌아온다.
                // NEEDS_PROFILE에서는 시작 화면이 그대로라 로그인 화면이 다시 만들어지지 않는다.
                val start: Any = if (session == SessionState.READY) MainRoute else LoginRoute
                val friend by friendStore.selected.collectAsStateWithLifecycle()
                CompositionLocalProvider(LocalFriendSelection provides FriendSelection(friend, friendStore::select)) {
                    key(start) {
                        Was2upNavHost(
                            startDestination = start,
                            pendingJoinCode = pendingJoinCode,
                            onJoinCodeConsumed = { pendingJoinCode = null },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        joinCodeFrom(intent)?.let { pendingJoinCode = it }
    }

    private fun joinCodeFrom(intent: Intent?): String? {
        val data = intent?.data ?: return null
        if (data.scheme != "was2up" || data.host != "join") return null
        return data.getQueryParameter("code")?.takeIf { it.isNotBlank() }
    }
}
