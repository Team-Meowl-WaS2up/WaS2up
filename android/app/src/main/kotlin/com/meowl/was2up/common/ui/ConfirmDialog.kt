package com.meowl.was2up.common.ui

import androidx.annotation.StringRes
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.meowl.was2up.R

/** 되돌릴 수 없는 동작(약속 취소·삭제, 참여자 내보내기, 회원 탈퇴)을 한 번 더 확인한다. 확인 버튼은 경고 색이다. */
@Composable
fun ConfirmDialog(
    @StringRes titleRes: Int,
    @StringRes bodyRes: Int,
    @StringRes confirmRes: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(titleRes)) },
        text = { Text(stringResource(bodyRes)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(confirmRes), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_dismiss)) }
        },
    )
}
