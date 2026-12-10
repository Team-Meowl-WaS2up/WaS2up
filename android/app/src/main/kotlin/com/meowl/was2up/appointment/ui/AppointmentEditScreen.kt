package com.meowl.was2up.appointment.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meowl.was2up.R
import com.meowl.was2up.appointment.domain.APPOINTMENT_TITLE_MAX_LENGTH
import com.meowl.was2up.common.ui.ConfirmDialog
import com.meowl.was2up.common.ui.DisplayZone
import com.meowl.was2up.common.ui.OnForestNote
import com.meowl.was2up.common.ui.StateContent
import com.meowl.was2up.common.ui.StickerCard
import com.meowl.was2up.common.ui.UiState
import com.meowl.was2up.common.ui.Was2upTopBar
import com.meowl.was2up.common.ui.anyLanguageKeyboard
import com.meowl.was2up.common.ui.forest.ForestScreen
import com.meowl.was2up.common.ui.forestOutlinedColors
import com.meowl.was2up.common.ui.theme.Dimens
import com.meowl.was2up.common.ui.theme.Was2upTheme
import com.meowl.was2up.friend.LocalFriendSelection
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

@Composable
fun AppointmentEditScreen(
    onBack: () -> Unit,
    onCreated: (Long) -> Unit,
    viewModel: AppointmentEditViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.result) {
        when (val result = state.result) {
            is AppointmentEditResult.Created -> onCreated(result.appointmentId)
            AppointmentEditResult.Updated, AppointmentEditResult.Canceled -> onBack()
            null -> Unit
        }
    }
    AppointmentEditContent(
        state = state,
        actions = AppointmentEditActions(
            onBack = onBack,
            onRetry = viewModel::load,
            onTitleChange = viewModel::onTitleChange,
            onDateChange = viewModel::onDateChange,
            onTimeChange = viewModel::onTimeChange,
            onSave = viewModel::save,
            onCancelAppointment = viewModel::cancelAppointment,
        ),
    )
}

data class AppointmentEditActions(
    val onBack: () -> Unit,
    val onRetry: () -> Unit,
    val onTitleChange: (String) -> Unit,
    val onDateChange: (LocalDate) -> Unit,
    val onTimeChange: (LocalTime) -> Unit,
    val onSave: () -> Unit,
    val onCancelAppointment: () -> Unit,
)

/** SCR-04 약속 생성·수정. 이름과 날짜·시간을 정하고, 수정 모드에서는 약속을 취소할 수 있다. */
@Composable
fun AppointmentEditContent(state: AppointmentEditUiState, actions: AppointmentEditActions) {
    val titleRes = if (state.isEdit) R.string.appointment_edit_title else R.string.appointment_create_title
    ForestScreen {
        EditScaffold(titleRes, state, actions)
    }
}

@Composable
private fun EditScaffold(titleRes: Int, state: AppointmentEditUiState, actions: AppointmentEditActions) {
    Scaffold(
        containerColor = Color.Transparent,
        topBar = { Was2upTopBar(title = stringResource(titleRes), onBack = actions.onBack) },
    ) { innerPadding ->
        StateContent(
            state = state.form,
            onRetry = actions.onRetry,
            modifier = Modifier.padding(innerPadding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(Dimens.ScreenPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.SpacingLg),
            ) {
                if (!state.isEdit) FriendSpeech(stringResource(R.string.appointment_create_speech))
                StickerCard(Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(Dimens.SpacingMd),
                        verticalArrangement = Arrangement.spacedBy(Dimens.SpacingMd),
                    ) {
                        TitleField(state.title, actions.onTitleChange)
                        DateTimeFields(state, actions)
                    }
                }
                SubmitButtons(state, actions)
            }
        }
    }
}

/** 고른 친구가 말을 거는 말풍선. */
@Composable
private fun FriendSpeech(text: String) {
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingSm)) {
        Image(
            painter = painterResource(LocalFriendSelection.current.friend.imageRes),
            contentDescription = null,
            modifier = Modifier.size(Dimens.LogoSize),
        )
        StickerCard(Modifier.weight(1f)) {
            Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(Dimens.SpacingMd))
        }
    }
}

@Composable
private fun TitleField(title: String, onTitleChange: (String) -> Unit) {
    OutlinedTextField(
        value = title,
        onValueChange = onTitleChange,
        label = { Text(stringResource(R.string.appointment_title_label)) },
        placeholder = { Text(stringResource(R.string.appointment_title_placeholder)) },
        supportingText = {
            Text(stringResource(R.string.appointment_title_help, title.length, APPOINTMENT_TITLE_MAX_LENGTH))
        },
        singleLine = true,
        keyboardOptions = anyLanguageKeyboard(ImeAction.Done),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun DateTimeFields(state: AppointmentEditUiState, actions: AppointmentEditActions) {
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }
    val dateFormatter = rememberFormatter(R.string.appointment_date_format)
    val timeFormatter = rememberFormatter(R.string.appointment_time_format)

    Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpacingSm)) {
        Text(text = stringResource(R.string.appointment_when_label), style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingSm)) {
            val pickerModifier = Modifier
                .weight(1f)
                .heightIn(min = Dimens.MinTouchTarget)
            OutlinedButton(onClick = { showDatePicker = true }, modifier = pickerModifier) {
                Text(dateFormatter.format(state.date))
            }
            OutlinedButton(onClick = { showTimePicker = true }, modifier = pickerModifier) {
                Text(timeFormatter.format(state.time))
            }
        }
        if (state.isPastTime) {
            Text(
                text = stringResource(R.string.appointment_time_past),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }

    if (showDatePicker) {
        AppointmentDatePicker(
            initial = state.date,
            onConfirm = {
                actions.onDateChange(it)
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false },
        )
    }
    if (showTimePicker) {
        AppointmentTimePicker(
            initial = state.time,
            onConfirm = {
                actions.onTimeChange(it)
                showTimePicker = false
            },
            onDismiss = { showTimePicker = false },
        )
    }
}

@Composable
private fun SubmitButtons(state: AppointmentEditUiState, actions: AppointmentEditActions) {
    var showCancelConfirm by rememberSaveable { mutableStateOf(false) }
    val buttonModifier = Modifier
        .fillMaxWidth()
        .heightIn(min = Dimens.MinTouchTarget)

    Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpacingSm)) {
        state.errorRes?.let {
            OnForestNote(
                text = stringResource(it),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
            )
        }
        Button(onClick = actions.onSave, enabled = state.canSave, modifier = buttonModifier) {
            val labelRes = when {
                state.isSubmitting -> R.string.appointment_saving
                state.isEdit -> R.string.appointment_edit_save
                else -> R.string.appointment_create_title
            }
            Text(stringResource(labelRes))
        }
        if (state.isEdit) {
            OutlinedButton(
                onClick = { showCancelConfirm = true },
                enabled = !state.isSubmitting,
                colors = forestOutlinedColors(MaterialTheme.colorScheme.error),
                modifier = buttonModifier,
            ) {
                Text(stringResource(R.string.appointment_cancel_action))
            }
        }
    }

    if (showCancelConfirm) {
        ConfirmDialog(
            titleRes = R.string.appointment_cancel_confirm_title,
            bodyRes = R.string.appointment_cancel_confirm_body,
            confirmRes = R.string.appointment_cancel_action,
            onConfirm = {
                showCancelConfirm = false
                actions.onCancelAppointment()
            },
            onDismiss = { showCancelConfirm = false },
        )
    }
}

/** 오늘(서울) 이전 날짜는 고를 수 없다. DatePicker는 날짜를 UTC 자정 밀리초로 다룬다. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppointmentDatePicker(
    initial: LocalDate,
    onConfirm: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val today = remember { LocalDate.now(DisplayZone) }
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = !utcTimeMillis.toUtcDate().isBefore(today)

            override fun isSelectableYear(year: Int) = year >= today.year
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { pickerState.selectedDateMillis?.let { onConfirm(it.toUtcDate()) } ?: onDismiss() },
            ) { Text(stringResource(R.string.common_ok)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_dismiss)) }
        },
    ) {
        DatePicker(state = pickerState)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppointmentTimePicker(
    initial: LocalTime,
    onConfirm: (LocalTime) -> Unit,
    onDismiss: () -> Unit,
) {
    val pickerState = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = false)
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { TimePicker(state = pickerState) },
        confirmButton = {
            TextButton(onClick = { onConfirm(LocalTime.of(pickerState.hour, pickerState.minute)) }) {
                Text(stringResource(R.string.common_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_dismiss)) }
        },
    )
}

private fun Long.toUtcDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

@Composable
private fun rememberFormatter(patternRes: Int): DateTimeFormatter {
    val pattern = stringResource(patternRes)
    val locale = LocalConfiguration.current.locales[0]
    return remember(pattern, locale) { DateTimeFormatter.ofPattern(pattern, locale) }
}

@Preview
@Composable
private fun AppointmentEditContentPreview() {
    Was2upTheme {
        AppointmentEditContent(
            state = AppointmentEditUiState(
                isEdit = true,
                form = UiState.Success(Unit),
                title = "기말 끝나고 저녁",
                date = LocalDate.of(2026, 12, 14),
                time = LocalTime.of(19, 0),
                isPastTime = true,
            ),
            actions = AppointmentEditActions({}, {}, {}, {}, {}, {}, {}),
        )
    }
}
