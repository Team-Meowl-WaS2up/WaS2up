package com.meowl.was2up.common.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import com.meowl.was2up.common.ui.theme.Dimens

/**
 * 숲속 마을 테마의 카드(SRS 6.3). 아래쪽에 단색 그림자를 둬 장난감처럼 살짝 떠 보인다.
 * 그림자 자리만큼 아래 여백을 두므로 목록 간격 계산에 따로 넣지 않아도 된다.
 * [onClick]이 있으면 카드 전체를 누를 수 있다.
 */
@Composable
fun StickerCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = MaterialTheme.shapes.medium
    val shadowColor = MaterialTheme.colorScheme.outlineVariant
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)
    val cardModifier = modifier
        .padding(bottom = Dimens.StickerShadowOffset)
        .drawBehind {
            val outline = shape.createOutline(size, layoutDirection, this)
            translate(top = Dimens.StickerShadowOffset.toPx()) { drawOutline(outline, shadowColor) }
        }

    if (onClick == null) {
        Card(modifier = cardModifier, shape = shape, colors = colors, content = content)
    } else {
        Card(onClick = onClick, modifier = cardModifier, shape = shape, colors = colors, content = content)
    }
}
