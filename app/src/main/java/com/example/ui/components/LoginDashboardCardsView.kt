package com.example.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import android.webkit.CookieManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Workspaces
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.model.PortalMenuCardItem
import com.example.model.SchoolPortalUrls
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.LocalAbvmColors

/**
 * Replaces the WordPress upper admin bar ("Post / + New") with a clean Staff/User Profile Header
 * displaying the logged-in user's real profile photo, name, and a Logout button that forwards to Home.
 */
@Composable
fun LoggedInProfileHeaderBar(
    userName: String,
    userPhotoUrl: String,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalAbvmColors.current
    val strings = LocalAppStrings.current

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("logged_in_staff_profile_header"),
        color = extended.heroGradientMid,
        shadowElevation = 3.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            UserAvatarPhoto(
                photoUrl = userPhotoUrl,
                userName = userName,
                size = 42.dp
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = userName.ifBlank { strings.loginCardsTitle },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = strings.schoolShortName,
                    style = MaterialTheme.typography.labelSmall,
                    color = extended.goldSoftContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Button(
                onClick = onLogout,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = extended.goldAccent,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .height(42.dp)
                    .testTag("staff_header_logout_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = strings.actionLogout,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = strings.actionLogout,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}

@Composable
fun UserAvatarPhoto(
    photoUrl: String,
    userName: String,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val extended = LocalAbvmColors.current
    val context = LocalContext.current
    val initials = remember(userName) {
        userName.split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
    }

    val decodedBitmap = remember(photoUrl) {
        if (photoUrl.startsWith("data:image/", ignoreCase = true) && photoUrl.contains(",")) {
            runCatching {
                val base64Part = photoUrl.substringAfter(",")
                val bytes = Base64.decode(base64Part, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        } else {
            null
        }
    }

    Surface(
        shape = CircleShape,
        color = Color.White,
        border = BorderStroke(1.8.dp, extended.goldAccent),
        shadowElevation = 2.dp,
        modifier = modifier.size(size)
    ) {
        when {
            decodedBitmap != null -> {
                Image(
                    bitmap = decodedBitmap,
                    contentDescription = userName.ifBlank { "Profile Photo" },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            photoUrl.startsWith("http", ignoreCase = true) -> {
                val cookieHeader = remember(photoUrl) {
                    runCatching { CookieManager.getInstance().getCookie(SchoolPortalUrls.OFFICIAL_WEBSITE) }.getOrNull().orEmpty()
                }
                val request = remember(photoUrl, cookieHeader) {
                    ImageRequest.Builder(context)
                        .data(photoUrl)
                        .apply {
                            if (cookieHeader.isNotBlank() && photoUrl.contains(SchoolPortalUrls.ALLOWED_HOST, ignoreCase = true)) {
                                addHeader("Cookie", cookieHeader)
                            }
                        }
                        .crossfade(true)
                        .build()
                }
                SubcomposeAsyncImage(
                    model = request,
                    contentDescription = userName.ifBlank { "Profile Photo" },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    error = {
                        AvatarFallbackContent(initials = initials)
                    },
                    loading = {
                        AvatarFallbackContent(initials = initials)
                    }
                )
            }

            else -> {
                AvatarFallbackContent(initials = initials)
            }
        }
    }
}

@Composable
private fun AvatarFallbackContent(initials: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        if (initials.isNotBlank()) {
            Text(
                text = initials,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
        } else {
            Icon(
                imageVector = Icons.Filled.Person,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

/**
 * Displays all logged-in WordPress / Weblizar left-sidebar options as sleek, touch-friendly
 * institutional Dashboard Cards with the logged-in user's Profile Photo, Name, and Logout button.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginDashboardCardsView(
    menuCards: List<PortalMenuCardItem>,
    loggedInUserName: String,
    loggedInUserPhotoUrl: String,
    onSelectUrl: (String) -> Unit,
    onViewCurrentPage: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalAbvmColors.current
    val strings = LocalAppStrings.current
    var expandedMenuCard by remember { mutableStateOf<PortalMenuCardItem?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("login_dashboard_cards_view"),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "portal_cards_header") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        extended.heroGradientStart,
                                        extended.heroGradientMid,
                                        extended.heroGradientEnd
                                    )
                                )
                            )
                            .padding(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                UserAvatarPhoto(
                                    photoUrl = loggedInUserPhotoUrl,
                                    userName = loggedInUserName,
                                    size = 54.dp
                                )

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = loggedInUserName.ifBlank { strings.loginCardsTitle },
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = strings.loginCardsSubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = extended.goldSoftContainer,
                                        maxLines = 1
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onViewCurrentPage,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.65f)),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("login_cards_view_page_button")
                                ) {
                                    Text(
                                        text = strings.actionViewWebPage,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                }

                                Button(
                                    onClick = onLogout,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = extended.goldAccent,
                                        contentColor = Color.White
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("login_cards_logout_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Logout,
                                        contentDescription = strings.actionLogout,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = strings.actionLogout,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "portal_cards_grid") {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val columns = when {
                        maxWidth >= 700.dp -> 4
                        maxWidth >= 500.dp -> 3
                        else -> 2
                    }
                    val rows = menuCards.chunked(columns)

                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        rows.forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                rowItems.forEachIndexed { colIndex, item ->
                                    PortalOptionCard(
                                        item = item,
                                        accentIndex = menuCards.indexOf(item),
                                        subOptionsSuffix = strings.subOptionsCountSuffix,
                                        onClick = {
                                            if (item.subItems.size > 1) {
                                                expandedMenuCard = item
                                            } else {
                                                onSelectUrl(item.url)
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(columns - rowItems.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            item(key = "cards_bottom_spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // Sub-options sheet when a Weblizar / WordPress module has multiple sub-pages
    expandedMenuCard?.let { parentCard ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { expandedMenuCard = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = iconForMenuOption(parentCard.iconKey),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = parentCard.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                HorizontalDivider(color = extended.cardBorder)

                parentCard.subItems.forEachIndexed { idx, sub ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("submenu_option_$idx")
                            .clip(MaterialTheme.shapes.medium)
                            .clickable {
                                expandedMenuCard = null
                                onSelectUrl(sub.url)
                            },
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background),
                        border = BorderStroke(1.dp, extended.cardBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = sub.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PortalOptionCard(
    item: PortalMenuCardItem,
    accentIndex: Int,
    subOptionsSuffix: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalAbvmColors.current
    val (badgeBg, iconTint) = when (accentIndex % 4) {
        0 -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
        1 -> extended.goldSoftContainer to extended.goldAccent
        2 -> extended.examBg to extended.examText
        else -> extended.holidayBg to extended.holidayText
    }

    Card(
        modifier = modifier
            .testTag("portal_menu_card_${item.id}")
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, extended.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(badgeBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = iconForMenuOption(item.iconKey),
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(23.dp)
                    )
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.size(17.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                minLines = 2
            )

            Spacer(modifier = Modifier.height(6.dp))

            if (item.subItems.size > 1) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = "${item.subItems.size} $subOptionsSuffix",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(18.dp))
            }
        }
    }
}

private fun iconForMenuOption(iconKey: String): ImageVector {
    val key = iconKey.lowercase()
    return when {
        key.contains("dashboard") -> Icons.Filled.Dashboard
        key.contains("school") || key.contains("academic") || key.contains("class") -> Icons.Filled.School
        key.contains("student") || key.contains("admission") || key.contains("id card") -> Icons.Filled.Badge
        key.contains("fee") || key.contains("account") || key.contains("invoice") || key.contains("payment") -> Icons.Filled.Payments
        key.contains("exam") || key.contains("admit") || key.contains("result") || key.contains("mark") -> Icons.AutoMirrored.Filled.Assignment
        key.contains("attendance") || key.contains("leave") -> Icons.Filled.EventAvailable
        key.contains("notice") || key.contains("announcement") || key.contains("event") -> Icons.Filled.Campaign
        key.contains("library") || key.contains("book") -> Icons.AutoMirrored.Filled.LibraryBooks
        key.contains("study") || key.contains("homework") || key.contains("subject") -> Icons.AutoMirrored.Filled.MenuBook
        key.contains("timetable") || key.contains("schedule") || key.contains("routine") -> Icons.Filled.CalendarMonth
        key.contains("transport") || key.contains("bus") || key.contains("route") -> Icons.Filled.DirectionsBus
        key.contains("hostel") || key.contains("room") -> Icons.Filled.Hotel
        key.contains("staff") || key.contains("teacher") || key.contains("user") || key.contains("admin") -> Icons.Filled.Groups
        key.contains("post") || key.contains("page") || key.contains("blog") -> Icons.Filled.Article
        key.contains("media") || key.contains("gallery") -> Icons.Filled.PermMedia
        key.contains("setting") || key.contains("tool") || key.contains("plugin") -> Icons.Filled.Settings
        key.contains("profile") -> Icons.Filled.Person
        key.contains("visit") || key.contains("site") -> Icons.Filled.Language
        key.contains("certificate") -> Icons.Filled.AccountBalance
        else -> Icons.Filled.Workspaces
    }
}
