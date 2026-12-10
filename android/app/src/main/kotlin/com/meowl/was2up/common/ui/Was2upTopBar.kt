package com.meowl.was2up.common.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.meowl.was2up.R
import com.meowl.was2up.common.ui.forest.LocalForestSky
import com.meowl.was2up.common.ui.forest.titleColor
import com.meowl.was2up.common.ui.theme.Dimens

/**
 * 화면 공통 상단 바. [onBack]이 있으면 뒤로 가기 버튼(48dp 터치 영역)을 보인다.
 * 숲 배경([LocalForestSky]) 위에서는 바탕이 투명해지고 버튼이 동그란 스티커 모양이 된다.
 */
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
    val sky = LocalForestSky.current
    val colors = if (sky == null) {
        TopAppBarDefaults.topAppBarColors()
    } else {
        TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent,
            titleContentColor = sky.titleColor(),
        )
    }
    CenterAlignedTopAppBar(
        title = { Text(title) },
        modifier = modifier,
        colors = colors,
        navigationIcon = {
            if (onHome != null) {
                TopBarIconButton(onHome, R.drawable.ic_home, stringResource(R.string.common_home))
            } else if (onBack != null) {
                TopBarIconButton(onBack, R.drawable.ic_arrow_back, stringResource(R.string.common_back))
            }
        },
        actions = { actions() },
    )
}

/** 상단 바의 아이콘 버튼. */
@Composable
fun TopBarIconButton(onClick: () -> Unit, @DrawableRes icon: Int, description: String, modifier: Modifier = Modifier) {
    if (LocalForestSky.current == null) {
        IconButton(onClick = onClick, modifier = modifier) {
            Icon(painterResource(icon), contentDescription = description)
        }
    } else {
        Surface(
            modifier = modifier.padding(horizontal = Dimens.SpacingXs),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shadowElevation = Dimens.SpacingXs,
        ) {
            IconButton(onClick = onClick) {
                Icon(painterResource(icon), contentDescription = description, tint = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}
