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
import com.meowl.was2up.common.ui.StateContent
import com.meowl.was2up.common.ui.Was2upTopBar
import com.meowl.was2up.common.ui.theme.Dimens

@Composable
fun HomeScreen(
    onAppointmentClick: (Long) -> Unit,
    onCreateClick: () -> Unit,
    onSettingsClick: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HomeContent(
        state = state,
        onTabSelected = viewModel::selectTab,
        onRetry = viewModel::load,
        onAppointmentClick = onAppointmentClick,
        onCreateClick = onCreateClick,
        onSettingsClick = onSettingsClick,
    )
}

@Composable
fun HomeContent(
    state: HomeUiState,
    onTabSelected: (HomeTab) -> Unit,
    onRetry: () -> Unit,
    onAppointmentClick: (Long) -> Unit,
    onCreateClick: () -> Unit,
    onSettingsClick: () -> Unit,
) {
    Scaffold(
        topBar = {
            Was2upTopBar(
                title = stringResource(R.string.home_title),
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
                icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
                text = { Text(stringResource(R.string.appointment_create_title)) },
            )
        },
    ) { innerPadding ->
        Column(Modifier.padding(innerPadding)) {
            PrimaryTabRow(selectedTabIndex = state.tab.ordinal) {
                HomeTab.entries.forEach { tab ->
                    Tab(
                        selected = state.tab == tab,
                        onClick = { onTabSelected(tab) },
                        unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        text = { Text(stringResource(tab.labelRes())) },
                    )
                }
            }
            StateContent(
                state = state.appointments,
                onRetry = onRetry,
                emptyMessage = stringResource(state.tab.emptyMessageRes()),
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
                    items(items, key = { it.appointment.id }) { item ->
                        AppointmentCard(item = item, onClick = { onAppointmentClick(item.appointment.id) })
                    }
                }
            }
        }
    }
}

private fun HomeTab.labelRes(): Int = when (this) {
    HomeTab.UPCOMING -> R.string.home_tab_upcoming
    HomeTab.PAST -> R.string.home_tab_past
}

private fun HomeTab.emptyMessageRes(): Int = when (this) {
    HomeTab.UPCOMING -> R.string.home_empty_upcoming
    HomeTab.PAST -> R.string.home_empty_past
}
