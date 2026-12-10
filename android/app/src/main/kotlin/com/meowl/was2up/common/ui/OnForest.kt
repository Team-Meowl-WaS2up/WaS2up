package com.meowl.was2up.common.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.meowl.was2up.common.ui.theme.Dimens

// 숲 배경 위에 놓는 요소. 하늘색이 시간에 따라 바뀌어서 글자와 테두리 버튼에는 바탕을 깔아 준다.

/** 카드 밖에 두는 안내·오류 한 줄. */
@Composable
fun OnForestNote(text: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraSmall,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = color,
            modifier = Modifier.padding(horizontal = Dimens.SpacingMd, vertical = Dimens.SpacingXs),
        )
    }
}

@Composable
fun forestOutlinedColors(contentColor: Color = MaterialTheme.colorScheme.primary): ButtonColors =
    ButtonDefaults.outlinedButtonColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        contentColor = contentColor,
    )
