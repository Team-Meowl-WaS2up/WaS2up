package com.meowl.was2up.appointment.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.meowl.was2up.R
import com.meowl.was2up.appointment.domain.AppointmentPhase
import com.meowl.was2up.appointment.domain.AppointmentSummary
import com.meowl.was2up.common.ui.StickerCard
import com.meowl.was2up.common.ui.rememberDateTimeText
import com.meowl.was2up.common.ui.theme.Dimens
import com.meowl.was2up.common.ui.theme.Was2upTheme
import java.time.Instant

/** 카드에 보이는 키워드 수. 나머지는 "+n"으로 줄인다. */
private const val MAX_CARD_KEYWORDS = 3

/** SCR-03 약속 카드. 제목, 시각, 상태, 주선자, 참여자 수, 키워드를 보인다(FR-A-02). */
@Composable
fun AppointmentCard(
    appointment: AppointmentSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    StickerCard(modifier = modifier.fillMaxWidth(), onClick = onClick) {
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
                PhaseBadge(appointment.phase)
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
            if (appointment.keywords.isNotEmpty()) {
                KeywordRow(appointment.keywords, maxShown = MAX_CARD_KEYWORDS)
            }
        }
    }
}

@Composable
private fun cardSummary(appointment: AppointmentSummary): String {
    val parts = buildList {
        appointment.hostNickname?.let { add(stringResource(R.string.appointment_host_name, it)) }
        add(stringResource(R.string.appointment_participant_count, appointment.participantCount))
    }
    return parts.joinToString(separator = stringResource(R.string.common_separator))
}

/** 음식 키워드 목록. [maxShown]을 넘으면 나머지 개수를 "+n"으로 보인다. */
@Composable
fun KeywordRow(keywords: List<String>, modifier: Modifier = Modifier, maxShown: Int = Int.MAX_VALUE) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingXs),
        verticalArrangement = Arrangement.spacedBy(Dimens.SpacingXs),
    ) {
        keywords.take(maxShown).forEach { KeywordLabel(it) }
        val hidden = keywords.size - maxShown
        if (hidden > 0) KeywordLabel(stringResource(R.string.appointment_more_keywords, hidden))
    }
}

@Composable
private fun KeywordLabel(text: String) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = Dimens.SpacingSm, vertical = Dimens.SpacingXs),
        )
    }
}

/** 지난 약속·취소된 약속에만 배지를 단다. 예정 약속은 탭으로 이미 구분된다. 배지는 항상 글자를 함께 보인다(NFR-11). */
@Composable
fun PhaseBadge(phase: AppointmentPhase, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    when (phase) {
        AppointmentPhase.UPCOMING -> Unit
        AppointmentPhase.PAST -> Surface(
            modifier = modifier,
            shape = MaterialTheme.shapes.small,
            color = colors.surface,
            contentColor = colors.onSurfaceVariant,
            border = BorderStroke(Dimens.BorderWidth, colors.outline),
        ) { BadgeText(R.string.appointment_phase_past) }
        AppointmentPhase.CANCELED -> Surface(
            modifier = modifier,
            shape = MaterialTheme.shapes.small,
            color = colors.errorContainer,
            contentColor = colors.onErrorContainer,
        ) { BadgeText(R.string.appointment_phase_canceled) }
    }
}

@Composable
private fun BadgeText(textRes: Int) {
    Text(
        text = stringResource(textRes),
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier.padding(horizontal = Dimens.SpacingSm, vertical = Dimens.SpacingXs),
    )
}

@Preview
@Composable
private fun AppointmentCardPreview() {
    Was2upTheme {
        AppointmentCard(
            appointment = AppointmentSummary(
                id = 1,
                title = "종강 파티",
                startsAt = Instant.parse("2026-12-14T10:00:00Z"),
                phase = AppointmentPhase.UPCOMING,
                keywords = listOf("고기", "이자카야", "초밥", "파스타"),
                participantCount = 4,
                hostNickname = "예슬",
            ),
            onClick = {},
        )
    }
}
