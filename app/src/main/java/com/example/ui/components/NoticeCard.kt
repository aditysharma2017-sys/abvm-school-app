package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AppLanguage
import com.example.model.NoticeCategory
import com.example.model.SchoolNotice
import com.example.ui.theme.LocalAbvmColors

@Composable
fun NoticeCard(
    notice: SchoolNotice,
    language: AppLanguage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalAbvmColors.current

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("notice_card_${notice.id}")
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
        border = BorderStroke(1.dp, extended.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            DateBadge(
                day = notice.dayOfMonth,
                month = notice.monthShort,
                isHighlighted = notice.isPinned
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NoticeCategoryChip(
                        category = notice.category,
                        label = localizedCategoryLabel(notice, language)
                    )

                    if (notice.isPinned) {
                        Icon(
                            imageVector = Icons.Filled.PushPin,
                            contentDescription = "Pinned notice",
                            tint = extended.goldAccent,
                            modifier = Modifier.size(14.dp)
                        )
                    }

                    if (notice.isUnread) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(extended.goldAccent)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = notice.localizedTitle(language),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = notice.localizedSummary(language),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier
                    .align(Alignment.CenterVertically)
                    .size(20.dp)
            )
        }
    }
}

fun localizedCategoryLabel(notice: SchoolNotice, language: AppLanguage): String {
    if (language == AppLanguage.ENGLISH) return notice.categoryDisplayName
    return when (notice.categoryDisplayName.lowercase()) {
        "weblizar sm" -> NoticeCategory.WEBLIZAR.labelHi
        "exam" -> NoticeCategory.EXAM.labelHi
        "holiday" -> NoticeCategory.HOLIDAY.labelHi
        "general" -> NoticeCategory.GENERAL.labelHi
        "admissions" -> "प्रवेश"
        else -> notice.categoryDisplayName
    }
}

@Composable
fun DateBadge(
    day: String,
    month: String,
    isHighlighted: Boolean,
    modifier: Modifier = Modifier
) {
    val extended = LocalAbvmColors.current
    val containerColor = if (isHighlighted) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
    }
    val dayColor = if (isHighlighted) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.primary
    }
    val monthColor = if (isHighlighted) {
        extended.goldSoftContainer
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
    }

    Column(
        modifier = modifier
            .width(50.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(containerColor)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = day,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = dayColor
        )
        Text(
            text = month,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = monthColor
        )
    }
}

@Composable
fun NoticeCategoryChip(
    category: NoticeCategory,
    label: String = category.label,
    modifier: Modifier = Modifier
) {
    val extended = LocalAbvmColors.current
    val (bgColor: Color, textColor: Color) = when (category) {
        NoticeCategory.WEBLIZAR -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
        NoticeCategory.EXAM -> extended.examBg to extended.examText
        NoticeCategory.HOLIDAY -> extended.holidayBg to extended.holidayText
        NoticeCategory.GENERAL, NoticeCategory.ALL -> extended.generalBg to extended.generalText
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = bgColor
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = textColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
