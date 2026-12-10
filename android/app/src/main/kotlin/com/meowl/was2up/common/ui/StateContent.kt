package com.meowl.was2up.common.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import com.meowl.was2up.R
import com.meowl.was2up.common.ui.forest.LocalForestSky
import com.meowl.was2up.common.ui.theme.Dimens
import com.meowl.was2up.common.ui.theme.Was2upTheme

/**
 * [state]에 맞춰 로딩·빈 목록·오류·내용 중 하나를 그린다. 모든 화면이 이 함수로 세 가지 공통 상태를 갖는다(SRS 6.4).
 *
 * @param emptyMessage 빈 목록일 때 문구. 화면마다 다르게 준다(예: "아직 약속이 없어요").
 * @param emptyAction 빈 목록일 때 보여 줄 버튼(예: 약속 만들기). 없으면 문구만 보인다.
 */
@Composable
fun <T> StateContent(
    state: UiState<T>,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    emptyMessage: String = stringResource(R.string.common_empty),
    emptyAction: (@Composable () -> Unit)? = null,
    content: @Composable (T) -> Unit,
) {
    when (state) {
        UiState.Loading -> LoadingContent(modifier)
        UiState.Empty -> EmptyContent(emptyMessage, modifier, emptyAction)
        is UiState.Error -> ErrorContent(stringResource(state.messageRes), onRetry, modifier)
        is UiState.Success -> Box(modifier) { content(state.data) }
    }
}

@Composable
fun LoadingContent(modifier: Modifier = Modifier) {
    val description = stringResource(R.string.common_loading)
    Box(
        modifier = modifier
            .fillMaxSize()
            .semantics { liveRegion = LiveRegionMode.Polite },
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.semantics { contentDescription = description },
        )
    }
}

@Composable
fun EmptyContent(
    message: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    CenteredMessage(modifier) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        action?.invoke()
    }
}

@Composable
fun ErrorContent(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CenteredMessage(modifier.semantics { liveRegion = LiveRegionMode.Assertive }) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Button(
            onClick = onRetry,
            modifier = Modifier.heightIn(min = Dimens.MinTouchTarget),
        ) {
            Text(stringResource(R.string.common_retry))
        }
    }
}

@Composable
private fun CenteredMessage(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val onForest = LocalForestSky.current != null
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(Dimens.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(Dimens.SpacingMd, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (onForest) {
            // 하늘 위에 바로 쓰면 밤에 안 읽혀서 카드에 담는다.
            StickerCard(Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(Dimens.SpacingLg),
                    verticalArrangement = Arrangement.spacedBy(Dimens.SpacingMd),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) { content() }
            }
        } else {
            content()
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ErrorContentPreview() {
    Was2upTheme {
        ErrorContent(message = stringResource(R.string.common_error_network), onRetry = {})
    }
}

@Preview(showBackground = true)
@Composable
private fun EmptyContentPreview() {
    Was2upTheme {
        EmptyContent(message = stringResource(R.string.common_empty))
    }
}
