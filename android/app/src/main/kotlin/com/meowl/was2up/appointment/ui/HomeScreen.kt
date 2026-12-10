package com.meowl.was2up.appointment.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meowl.was2up.R
import com.meowl.was2up.appointment.domain.AppointmentFilter
import com.meowl.was2up.common.ui.OnReturnEffect
import com.meowl.was2up.common.ui.StateContent
import com.meowl.was2up.common.ui.Was2upTopBar
import com.meowl.was2up.common.ui.theme.Dimens

@Composable
fun HomeScreen(
    onAppointmentClick: (Long) -> Unit,
    onCreateClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onHomeClick: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    OnReturnEffect(viewModel::refresh)
    HomeContent(
        state = state,
        onFilterSelected = viewModel::selectFilter,
        onRetry = viewModel::load,
        onAppointmentClick = onAppointmentClick,
        onCreateClick = onCreateClick,
        onSettingsClick = onSettingsClick,
        onHomeClick = onHomeClick,
    )
}

@Composable
fun HomeContent(
    state: HomeUiState,
    onFilterSelected: (AppointmentFilter) -> Unit,
    onRetry: () -> Unit,
    onAppointmentClick: (Long) -> Unit,
    onCreateClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onHomeClick: () -> Unit = {},
) {
    Scaffold(
        topBar = {
            Was2upTopBar(
                title = stringResource(R.string.home_title),
                onHome = onHomeClick,
                actions = {
                    IconButton(onClick = onSettingsClick) {
                        Icon(
                            painter = painterResource(R.drawable.ic_settings),
                            contentDescription = stringResource(R.string.settings_title),
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCreateClick,
                // 홈에서 가장 먼저 눈이 가야 하는 버튼이라 포인트 색(감 주황)을 쓴다.
                containerColor = MaterialTheme.colorScheme.tertiary,
                contentColor = MaterialTheme.colorScheme.onTertiary,
                icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
                text = { Text(stringResource(R.string.appointment_create_title)) },
            )
        },
    ) { innerPadding ->
        Column(Modifier.padding(innerPadding)) {
            PrimaryTabRow(selectedTabIndex = state.filter.ordinal) {
                AppointmentFilter.entries.forEach { filter ->
                    Tab(
                        selected = state.filter == filter,
                        onClick = { onFilterSelected(filter) },
                        unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        text = { Text(stringResource(filter.labelRes())) },
                    )
                }
            }
            StateContent(
                state = state.appointments,
                onRetry = onRetry,
                emptyMessage = stringResource(state.filter.emptyMessageRes()),
            ) { items ->
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = Dimens.ScreenPadding,
                        end = Dimens.ScreenPadding,
                        top = Dimens.SpacingMd,
                        bottom = Dimens.FabClearance,
                    ),
                    verticalArrangement = Arrangement.spacedBy(Dimens.SpacingMd),
                ) {
                    items(items, key = { it.id }) { appointment ->
                        AppointmentCard(appointment = appointment, onClick = { onAppointmentClick(appointment.id) })
                    }
                }
            }
        }
    }
}

private fun AppointmentFilter.labelRes(): Int = when (this) {
    AppointmentFilter.UPCOMING -> R.string.home_tab_upcoming
    AppointmentFilter.PAST -> R.string.home_tab_past
}

private fun AppointmentFilter.emptyMessageRes(): Int = when (this) {
    AppointmentFilter.UPCOMING -> R.string.home_empty_upcoming
    AppointmentFilter.PAST -> R.string.home_empty_past
}
