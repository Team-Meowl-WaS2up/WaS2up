package com.meowl.was2up.friend

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.window.Dialog
import com.meowl.was2up.R
import com.meowl.was2up.common.ui.theme.Dimens
import com.meowl.was2up.common.ui.theme.FriendCardInk

/** 지금 고른 친구와 바꾸는 함수. MainActivity가 [FriendStore]를 이어 준다. */
data class FriendSelection(val friend: Friend = Friend.CAT, val onSelect: (Friend) -> Unit = {})

val LocalFriendSelection = compositionLocalOf { FriendSelection() }

/** 동그라미 안에 친구 얼굴만 크게 보인다. */
@Composable
fun FriendAvatar(friend: Friend, size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
    ) {
        Image(
            painter = painterResource(friend.imageRes),
            contentDescription = null,
            // 그림의 얼굴 부분이 동그라미를 채우도록 키워서 살짝 내린다.
            modifier = Modifier.fillMaxSize().graphicsLayer {
                scaleX = 1.3f
                scaleY = 1.3f
                translationY = this.size.height * 0.07f
            },
        )
    }
}

/** 친구 고르는 창. 화면을 다 덮지 않고 위에 뜬다. 고르면 바로 닫는다. */
@Composable
fun FriendPickerDialog(selected: Friend, onSelect: (Friend) -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(Dimens.SpacingMd),
                verticalArrangement = Arrangement.spacedBy(Dimens.SpacingSm),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.friend_picker_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f).padding(start = Dimens.MinTouchTarget),
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            painterResource(R.drawable.ic_close),
                            contentDescription = stringResource(R.string.friend_picker_close),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                Friend.entries.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingSm)) {
                        row.forEach { friend ->
                            FriendCell(friend, friend == selected, Modifier.weight(1f)) {
                                onSelect(friend)
                                onDismiss()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FriendCell(friend: Friend, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = friend.cardColor,
        contentColor = FriendCardInk,
        border = BorderStroke(Dimens.MapPinRing, if (selected) MaterialTheme.colorScheme.primary else Color.Transparent),
    ) {
        Column(
            modifier = Modifier.padding(Dimens.SpacingSm),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(friend.imageRes),
                contentDescription = null,
                modifier = Modifier.fillMaxWidth().aspectRatio(1f),
            )
            Text(stringResource(friend.nameRes), style = MaterialTheme.typography.labelLarge)
        }
    }
}
