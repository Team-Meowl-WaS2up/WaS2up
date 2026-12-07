package com.meowl.was2up.common.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.meowl.was2up.R

/** 아직 구현하지 않은 화면 자리. 각 화면 PR(Y2~Y7)에서 실제 화면으로 바꾸고, 다 바뀌면 이 파일을 지운다. */
@Composable
fun InProgressScreen(
    @StringRes titleRes: Int,
    onBack: (() -> Unit)? = null,
) {
    Scaffold(
        topBar = { Was2upTopBar(title = stringResource(titleRes), onBack = onBack) },
    ) { innerPadding ->
        EmptyContent(
            message = stringResource(R.string.common_in_progress),
            modifier = Modifier.padding(innerPadding),
        )
    }
}
