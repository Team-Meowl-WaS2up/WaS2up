package com.meowl.was2up

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meowl.was2up.common.session.SessionState
import com.meowl.was2up.common.session.SessionViewModel
import com.meowl.was2up.common.ui.theme.Was2upTheme
import com.meowl.was2up.navigation.HomeRoute
import com.meowl.was2up.navigation.LoginRoute
import com.meowl.was2up.navigation.Was2upNavHost
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val sessionViewModel: SessionViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Was2upTheme {
                val session by sessionViewModel.state.collectAsStateWithLifecycle()
                // 로그인 전(프로필 입력 포함)은 로그인 화면, 준비되면 홈. 토큰이 만료돼 LOGGED_OUT이 되면 다시 로그인 화면으로 돌아온다.
                // NEEDS_PROFILE에서는 시작 화면이 그대로라 로그인 화면이 다시 만들어지지 않는다.
                val start: Any = if (session == SessionState.READY) HomeRoute else LoginRoute
                key(start) { Was2upNavHost(startDestination = start) }
            }
        }
    }
}
