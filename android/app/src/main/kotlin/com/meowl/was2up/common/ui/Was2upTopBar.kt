package com.meowl.was2up.common.ui

import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.meowl.was2up.R

/** 화면 공통 상단 바. [onBack]이 있으면 뒤로 가기 버튼(48dp 터치 영역)을 보인다. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Was2upTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    /** 있으면 뒤로 가기 대신 집 모양 버튼을 왼쪽에 보여 메인 화면으로 간다. */
    onHome: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {},
) {
    CenterAlignedTopAppBar(
        title = { Text(title) },
        modifier = modifier,
        navigationIcon = {
            if (onHome != null) {
                IconButton(onClick = onHome) {
                    Icon(
                        painter = painterResource(R.drawable.ic_home),
                        contentDescription = stringResource(R.string.common_home),
                    )
                }
            } else if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_back),
                        contentDescription = stringResource(R.string.common_back),
                    )
                }
            }
        },
        actions = { actions() },
    )
}
