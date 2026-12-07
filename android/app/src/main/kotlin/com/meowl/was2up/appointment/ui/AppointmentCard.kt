package com.meowl.was2up.appointment.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.meowl.was2up.R
import com.meowl.was2up.appointment.domain.Appointment
import com.meowl.was2up.appointment.domain.AppointmentPhase
import com.meowl.was2up.appointment.domain.AppointmentStatus
import com.meowl.was2up.appointment.domain.Participant
import com.meowl.was2up.common.ui.rememberDateTimeText
import com.meowl.was2up.common.ui.theme.Dimens
import com.meowl.was2up.common.ui.theme.Was2upTheme
import java.time.Instant

/** 약속과 그 약속의 화면 상태. 홈 목록과 상세 화면이 함께 쓴다. */
data class AppointmentItem(val appointment: Appointment, val phase: AppointmentPhase)

/** SCR-03 약속 카드(FR-A-03). 제목, 시각, 상태 배지, 참여자 수, 추천 1위 역을 보인다. */
@Composable
fun AppointmentCard(
    item: AppointmentItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val appointment = item.appointment
    Card(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(Dimens.SpacingMd),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpacingSm),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingSm),
            ) {
                Text(
                    text = appointment.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                PhaseBadge(item.phase)
            }
            Text(
                text = rememberDateTimeText(appointment.startsAt),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = cardSummary(appointment),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun cardSummary(appointment: Appointment): String {
    val parts = buildList {
        add(stringResource(R.string.appointment_participant_count, appointment.participants.size))
        if (appointment.isHost) add(stringResource(R.string.appointment_hosted_by_me))
        appointment.recommendedStation?.let { add(stringResource(R.string.appointment_top_station, it)) }
    }
    return parts.joinToString(separator = stringResource(R.string.common_separator))
}

/** 상태 배지. 색만으로 구분하지 않도록 항상 글자를 함께 보인다(NFR-11). */
@Composable
fun PhaseBadge(phase: AppointmentPhase, modifier: Modifier = Modifier) {
    val (container, content) = phaseColors(phase)
    // 회색 배지는 카드 배경과 비슷해서 테두리로 경계를 보인다.
    val border = if (container == MaterialTheme.colorScheme.surface) {
        BorderStroke(Dimens.BorderWidth, MaterialTheme.colorScheme.outline)
    } else {
        null
    }
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = container,
        contentColor = content,
        border = border,
    ) {
        Text(
            text = stringResource(phase.labelRes()),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = Dimens.SpacingSm, vertical = Dimens.SpacingXs),
        )
    }
}

@Composable
private fun phaseColors(phase: AppointmentPhase): Pair<Color, Color> {
    val colors = MaterialTheme.colorScheme
    return when (phase) {
        AppointmentPhase.RECOMMENDED -> colors.primaryContainer to colors.onPrimaryContainer
        AppointmentPhase.READY -> colors.secondaryContainer to colors.onSecondaryContainer
        AppointmentPhase.NEEDS_PARTICIPANTS -> colors.surface to colors.onSurfaceVariant
        AppointmentPhase.PAST -> colors.surface to colors.onSurfaceVariant
        AppointmentPhase.CANCELED -> colors.errorContainer to colors.onErrorContainer
    }
}

private fun AppointmentPhase.labelRes(): Int = when (this) {
    AppointmentPhase.NEEDS_PARTICIPANTS -> R.string.appointment_phase_needs_participants
    AppointmentPhase.READY -> R.string.appointment_phase_ready
    AppointmentPhase.RECOMMENDED -> R.string.appointment_phase_recommended
    AppointmentPhase.PAST -> R.string.appointment_phase_past
    AppointmentPhase.CANCELED -> R.string.appointment_phase_canceled
}

@Preview
@Composable
private fun AppointmentCardPreview() {
    Was2upTheme {
        AppointmentCard(
            item = AppointmentItem(
                appointment = Appointment(
                    id = 1,
                    title = "종강 파티",
                    startsAt = Instant.parse("2026-12-14T10:00:00Z"),
                    status = AppointmentStatus.ACTIVE,
                    isHost = true,
                    participants = listOf(
                        Participant(userId = 1, nickname = "예슬", isHost = true),
                        Participant(userId = 2, nickname = "은송", isHost = false),
                    ),
                    recommendedStation = "합정역",
                ),
                phase = AppointmentPhase.RECOMMENDED,
            ),
            onClick = {},
        )
    }
}
