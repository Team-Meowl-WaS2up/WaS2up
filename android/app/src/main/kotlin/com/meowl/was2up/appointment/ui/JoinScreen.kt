package com.meowl.was2up.appointment.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meowl.was2up.R
import com.meowl.was2up.common.ui.Was2upTopBar
import com.meowl.was2up.common.ui.theme.Dimens

/** 초대 링크로 열린 화면. 들어가는 동안 안내하고, 성공하면 약속 상세로 보낸다. */
@Composable
fun JoinScreen(
    onJoined: (Long) -> Unit,
    onClose: () -> Unit,
    viewModel: JoinViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    (state as? JoinUiState.Joined)?.let { joined ->
        LaunchedEffect(joined.appointmentId) { onJoined(joined.appointmentId) }
    }
    Scaffold(topBar = { Was2upTopBar(title = stringResource(R.string.join_title)) }) { innerPadding ->
        Column(
            Modifier.fillMaxSize().padding(innerPadding).padding(Dimens.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpacingMd, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when (val s = state) {
                is JoinUiState.Joining, is JoinUiState.Joined -> {
                    CircularProgressIndicator()
                    Text(stringResource(R.string.join_loading), style = MaterialTheme.typography.bodyLarge)
                }
                is JoinUiState.Failed -> {
                    Text(stringResource(s.messageRes), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                    Button(onClick = viewModel::join) { Text(stringResource(R.string.common_retry)) }
                    OutlinedButton(onClick = onClose) { Text(stringResource(R.string.join_go_home)) }
                }
            }
        }
    }
}
