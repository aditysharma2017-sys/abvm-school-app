package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppLanguage
import com.example.model.SchoolNotice
import com.example.ui.components.AdmissionEnquirySection
import com.example.ui.components.ContactUsSatelliteSection
import com.example.ui.components.NoticeCategoryChip
import com.example.ui.components.localizedCategoryLabel
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.LocalAbvmColors
import com.example.viewmodel.PortalUiState
import kotlinx.coroutines.delay

@Composable
fun SchoolHomeScreen(
    uiState: PortalUiState,
    onVisitWebsiteDesktop: () -> Unit,
    onOpenLoginPortal: () -> Unit,
    onOpenWhatsApp: () -> Unit,
    onSubmitAdmissionEnquiry: (studentName: String, parentName: String, phone: String, className: String, note: String) -> Unit,
    onRefreshNotices: () -> Unit,
    onNoticeClick: (SchoolNotice) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .testTag("school_home_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // 1. App School Header Card with Logo, Name & Quick Actions
            item(key = "school_header_card") {
                SchoolHeaderHeroCard(
                    onVisitWebsiteDesktop = onVisitWebsiteDesktop,
                    onOpenLoginPortal = onOpenLoginPortal
                )
            }

            // 2. Clean Scrolling Notice Board with Student Image (No extra pause or extra texts)
            item(key = "notice_board_section") {
                CleanScrollingNoticeBoard(
                    notices = uiState.notices,
                    language = uiState.language,
                    isSyncing = uiState.isRefreshingNotices,
                    onNoticeClick = onNoticeClick,
                    onRefreshNotices = onRefreshNotices
                )
            }

            // 3. About Us Section (Synced directly from abvm.42web.io)
            item(key = "about_us_section") {
                AboutUsHomeSection(
                    websiteAboutParagraphs = uiState.websiteAboutParagraphs
                )
            }

            // 4. App-Formatted Admission Enquiry Section
            item(key = "admission_enquiry_section") {
                AdmissionEnquirySection(
                    onSubmitEnquiry = onSubmitAdmissionEnquiry
                )
            }

            // 5. Contact Us Section with Keyless Satellite Map
            item(key = "contact_us_section") {
                ContactUsSatelliteSection(
                    latitude = uiState.mapLat,
                    longitude = uiState.mapLng,
                    onOpenWhatsApp = onOpenWhatsApp
                )
            }

            // 6. Visit Site CTA (Opens abvm.42web.io automatically in Desktop Mode inside app)
            item(key = "visit_website_desktop_card") {
                VisitWebsiteDesktopCard(
                    onVisitWebsiteDesktop = onVisitWebsiteDesktop
                )
            }

            item(key = "home_bottom_spacer") {
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun SchoolHeaderHeroCard(
    onVisitWebsiteDesktop: () -> Unit,
    onOpenLoginPortal: () -> Unit
) {
    val extended = LocalAbvmColors.current
    val strings = LocalAppStrings.current

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("school_header_hero_card"),
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            extended.heroGradientStart,
                            extended.heroGradientMid,
                            extended.heroGradientEnd
                        )
                    )
                )
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_campus_hero_1797267344547),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.25f,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                extended.heroGradientStart.copy(alpha = 0.94f),
                                extended.heroGradientMid.copy(alpha = 0.80f),
                                extended.heroGradientStart.copy(alpha = 0.68f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White,
                        border = BorderStroke(2.dp, extended.goldAccent),
                        shadowElevation = 4.dp,
                        modifier = Modifier.size(66.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_abvm_logo),
                            contentDescription = strings.cdSchoolLogo,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(3.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = extended.goldAccent.copy(alpha = 0.24f),
                            border = BorderStroke(1.dp, extended.goldAccent.copy(alpha = 0.7f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Verified,
                                    contentDescription = null,
                                    tint = extended.goldSoftContainer,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = strings.heroBadge,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = strings.schoolFullName,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )

                        Spacer(modifier = Modifier.height(3.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = null,
                                tint = extended.goldSoftContainer,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = strings.schoolAddress,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.88f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onOpenLoginPortal,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("home_login_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = extended.goldAccent,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Login,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.actionStudentStaffLogin,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = onVisitWebsiteDesktop,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("home_visit_website_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.White.copy(alpha = 0.14f),
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Language,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.actionVisitSchoolWebsite,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Clean Scrolling Notice Board with Student Image Banner.
 * Displays ONLY live WordPress / Weblizar notices & posts from abvm.42web.io
 * with smooth automatic scrolling and NO extra pause buttons or extra status text.
 */
@Composable
private fun CleanScrollingNoticeBoard(
    notices: List<SchoolNotice>,
    language: AppLanguage,
    isSyncing: Boolean,
    onNoticeClick: (SchoolNotice) -> Unit,
    onRefreshNotices: () -> Unit
) {
    val extended = LocalAbvmColors.current
    val strings = LocalAppStrings.current
    val listState = rememberLazyListState()
    val isUserDragging by listState.interactionSource.collectIsDraggedAsState()

    // Continuous smooth auto-scroll without extra pause controls or clutter
    LaunchedEffect(isUserDragging, notices.size) {
        if (!isUserDragging && notices.size > 1) {
            while (true) {
                delay(32L)
                val scrolled = listState.scrollBy(1.3f)
                if (scrolled == 0f) {
                    delay(1200L)
                    listState.animateScrollToItem(0)
                    delay(600L)
                }
            }
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("scrolling_notice_board_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        border = BorderStroke(1.dp, extended.cardBorder)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Student Image Header Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_school_students_1797300164717),
                    contentDescription = strings.scrollingBoardTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    extended.heroGradientStart.copy(alpha = 0.88f)
                                )
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(extended.goldAccent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Campaign,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = strings.scrollingBoardTitle,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Pure Auto-Scrolling Live Website Notices Viewport
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .background(MaterialTheme.colorScheme.surface)
                    .testTag("scrolling_notice_viewport"),
                contentAlignment = Alignment.Center
            ) {
                when {
                    notices.isEmpty() && isSyncing -> {
                        CircularProgressIndicator(
                            color = extended.goldAccent,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    notices.isEmpty() -> {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = strings.noticeEmptyTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            OutlinedButton(
                                onClick = onRefreshNotices,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag("scrolling_board_retry_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.cdRefresh)
                            }
                        }
                    }

                    else -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(vertical = 6.dp)
                        ) {
                            itemsIndexed(notices, key = { idx, item -> "${item.id}_$idx" }) { index, notice ->
                                CleanNoticeRow(
                                    notice = notice,
                                    language = language,
                                    isLatest = index < 2,
                                    onClick = { onNoticeClick(notice) }
                                )
                                if (index < notices.lastIndex) {
                                    HorizontalDivider(
                                        color = extended.cardBorder.copy(alpha = 0.7f),
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CleanNoticeRow(
    notice: SchoolNotice,
    language: AppLanguage,
    isLatest: Boolean,
    onClick: () -> Unit
) {
    val extended = LocalAbvmColors.current
    val strings = LocalAppStrings.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Column(
            modifier = Modifier
                .width(46.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    if (isLatest) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
                )
                .padding(vertical = 6.dp, horizontal = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = notice.dayOfMonth,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = if (isLatest) Color.White else MaterialTheme.colorScheme.primary
            )
            Text(
                text = notice.monthShort,
                style = MaterialTheme.typography.labelSmall,
                color = if (isLatest) extended.goldSoftContainer else MaterialTheme.colorScheme.onPrimaryContainer
            )
        }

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
                if (isLatest) {
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = extended.goldAccent
                    ) {
                        Text(
                            text = strings.badgeNew,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(5.dp))

            Text(
                text = notice.localizedTitle(language),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (notice.localizedSummary(language).isNotBlank() &&
                notice.localizedSummary(language) != notice.localizedTitle(language)
            ) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = notice.localizedSummary(language),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier
                .align(Alignment.CenterVertically)
                .size(20.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AboutUsHomeSection(
    websiteAboutParagraphs: List<String>
) {
    val extended = LocalAbvmColors.current
    val strings = LocalAppStrings.current

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = strings.sectionAboutUs,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(12.dp))

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("about_us_card"),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            border = BorderStroke(1.dp, extended.cardBorder)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(145.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_school_campus_1797267346506),
                        contentDescription = strings.schoolFullName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        extended.heroGradientStart.copy(alpha = 0.88f)
                                    )
                                )
                            )
                    )
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White,
                            border = BorderStroke(1.5.dp, extended.goldAccent),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_abvm_logo),
                                contentDescription = strings.cdSchoolLogo,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(2.dp)
                            )
                        }
                        Text(
                            text = strings.schoolFullName,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (websiteAboutParagraphs.isNotEmpty()) {
                        websiteAboutParagraphs.forEach { paragraph ->
                            Text(
                                text = paragraph,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Text(
                            text = strings.aboutMissionBody,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            strings.campusFacilities.forEach { item ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(1.dp, extended.cardBorder)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.School,
                                            contentDescription = null,
                                            tint = extended.goldAccent,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = item,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VisitWebsiteDesktopCard(
    onVisitWebsiteDesktop: () -> Unit
) {
    val extended = LocalAbvmColors.current
    val strings = LocalAppStrings.current

    Button(
        onClick = onVisitWebsiteDesktop,
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .testTag("open_desktop_website_cta"),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = Color.White
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 3.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.Language,
            contentDescription = null,
            tint = extended.goldSoftContainer,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = strings.actionVisitWebsiteDesktop,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
    }
}
