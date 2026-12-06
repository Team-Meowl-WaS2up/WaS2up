package com.meowl.was2up

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.meowl.was2up.common.ui.theme.Was2upTheme
import com.meowl.was2up.navigation.Was2upNavHost
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Was2upTheme {
                Was2upNavHost()
            }
        }
    }
}
