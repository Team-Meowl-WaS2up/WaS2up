package com.meowl.was2up.auth.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.meowl.was2up.R
import com.meowl.was2up.common.ui.theme.Dimens
import com.meowl.was2up.common.ui.theme.KakaoContainer
import com.meowl.was2up.common.ui.theme.KakaoContent

/** 카카오 디자인 가이드 형태의 로그인 버튼: 노란 배경, 왼쪽 말풍선 심볼, 가운데 "카카오 로그인". */
@Composable
fun KakaoLoginButton(
    onClick: () -> Unit,
    isLoading: Boolean,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        enabled = !isLoading,
        shape = RoundedCornerShape(Dimens.KakaoButtonRadius),
        colors = ButtonDefaults.buttonColors(
            containerColor = KakaoContainer,
            contentColor = KakaoContent,
            disabledContainerColor = KakaoContainer,
            disabledContentColor = KakaoContent,
        ),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.KakaoButtonHeight),
    ) {
        Box(Modifier.fillMaxWidth()) {
            Icon(
                painter = painterResource(R.drawable.ic_kakao_symbol),
                contentDescription = null,
                modifier = Modifier.align(Alignment.CenterStart),
            )
            if (isLoading) {
                CircularProgressIndicator(
                    color = KakaoContent,
                    strokeWidth = Dimens.ProgressStrokeSmall,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(Dimens.ProgressSizeSmall),
                )
            } else {
                Text(
                    text = stringResource(R.string.login_kakao),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }
    }
}
