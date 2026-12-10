package com.meowl.was2up.common.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect

/**
 * 다른 화면에서 돌아오거나 앱이 다시 앞으로 나왔을 때 [onReturn]을 부른다. 처음 화면이 열릴 때는 부르지 않는다.
 * 약속을 만들거나 고친 뒤 홈·상세 목록을 새로 불러오는 데 쓴다.
 */
@Composable
fun OnReturnEffect(onReturn: () -> Unit) {
    val currentOnReturn by rememberUpdatedState(onReturn)
    var resumedBefore by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        if (resumedBefore) currentOnReturn() else resumedBefore = true
        onPauseOrDispose { }
    }
}
