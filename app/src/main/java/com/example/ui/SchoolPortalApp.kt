package com.example.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.model.PortalTab
import com.example.model.SchoolPortalUrls
import com.example.ui.components.LoggedInProfileHeaderBar
import com.example.ui.components.LoginDashboardCardsView
import com.example.ui.components.NoticeDetailSheet
import com.example.ui.components.NotificationsBottomSheet
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.stringsForLanguage
import com.example.ui.screens.SchoolHomeScreen
import com.example.ui.screens.SchoolLoginScreen
import com.example.ui.screens.SchoolWebPortalScreen
import com.example.ui.theme.LocalAbvmColors
import com.example.viewmodel.SchoolPortalViewModel
import kotlinx.coroutines.launch

private enum class FooterAction {
    HOME,
    WHATSAPP_CONNECT,
    STUDENT_LOGIN
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SchoolPortalApp(
    viewModel: SchoolPortalViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = remember(uiState.language) { stringsForLanguage(uiState.language) }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val extended = LocalAbvmColors.current

    // Lazy-mount Desktop Website & Login WebViews on demand and keep sessions alive across tab switches
    var hasMountedWebsite by rememberSaveable { mutableStateOf(false) }
    var hasMountedLogin by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(uiState.selectedTab) {
        when (uiState.selectedTab) {
            PortalTab.WEBSITE_DESKTOP -> hasMountedWebsite = true
            PortalTab.STUDENT_LOGIN -> hasMountedLogin = true
            else -> Unit
        }
    }

    // Back from Desktop Website returns cleanly to Home
    BackHandler(enabled = uiState.selectedTab == PortalTab.WEBSITE_DESKTOP) {
        viewModel.selectTab(PortalTab.HOME)
    }

    // Back from Login sub-page returns to Login Dashboard Cards first; Back from Login returns to Home
    BackHandler(enabled = uiState.selectedTab == PortalTab.STUDENT_LOGIN) {
        if (!uiState.showLoginCardsOverlay && uiState.loginMenuCards.isNotEmpty()) {
            viewModel.setLoginCardsOverlayVisible(true)
        } else {
            viewModel.selectTab(PortalTab.HOME)
        }
    }

    val openWhatsAppWithMessage: (String, String) -> Unit = { message, toastMsg ->
        val launched = launchWhatsAppChat(context, message)
        coroutineScope.launch {
            snackbarHostState.showSnackbar(
                if (launched) toastMsg
                else "WhatsApp: +91 ${SchoolPortalUrls.WHATSAPP_PHONE_LOCAL}"
            )
        }
    }

    val openWhatsAppConnect: () -> Unit = {
        openWhatsAppWithMessage(strings.whatsappPrefillMessage, strings.whatsappOpeningToast)
    }

    val handleFooterAction: (FooterAction) -> Unit = { action ->
        when (action) {
            FooterAction.HOME -> viewModel.selectTab(PortalTab.HOME)
            FooterAction.WHATSAPP_CONNECT -> openWhatsAppConnect()
            FooterAction.STUDENT_LOGIN -> viewModel.selectTab(PortalTab.STUDENT_LOGIN)
        }
    }

    CompositionLocalProvider(LocalAppStrings provides strings) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 680.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            titleContentColor = Color.White,
                            actionIconContentColor = Color.White
                        ),
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White,
                                    border = BorderStroke(1.5.dp, extended.goldAccent),
                                    modifier = Modifier.size(38.dp)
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
                                Column {
                                    Text(
                                        text = strings.portalTitle,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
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
                            }
                        },
                        actions = {
                            // English / Hindi Instant Translator Toggle (Default: English)
                            Surface(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        val nextLang = viewModel.toggleLanguage()
                                        val nextStrings = stringsForLanguage(nextLang)
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar(nextStrings.languageSwitchedMessage)
                                        }
                                    }
                                    .semantics { contentDescription = strings.cdTranslateToggle }
                                    .testTag("top_bar_language_toggle"),
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, extended.goldAccent.copy(alpha = 0.85f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Translate,
                                        contentDescription = null,
                                        tint = extended.goldSoftContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = strings.languageToggleLabel,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                }
                            }

                            IconButton(
                                onClick = { viewModel.setNotificationsSheetVisible(true) },
                                modifier = Modifier.testTag("top_bar_notifications_button")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (uiState.unreadCount > 0) {
                                            Badge(
                                                containerColor = extended.goldAccent,
                                                contentColor = Color.White
                                            ) {
                                                Text(
                                                    text = uiState.unreadCount.toString(),
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (uiState.unreadCount > 0) {
                                            Icons.Filled.Notifications
                                        } else {
                                            Icons.Outlined.Notifications
                                        },
                                        contentDescription = strings.cdNotifications
                                    )
                                }
                            }

                            IconButton(
                                onClick = {
                                    viewModel.refreshActiveTab()
                                    coroutineScope.launch {
                                        val msg = when (uiState.selectedTab) {
                                            PortalTab.HOME -> strings.refreshingNoticesMsg
                                            PortalTab.WEBSITE_DESKTOP -> strings.reloadingWebsiteMsg
                                            PortalTab.STUDENT_LOGIN -> strings.reloadingLoginMsg
                                        }
                                        snackbarHostState.showSnackbar(msg)
                                    }
                                },
                                modifier = Modifier.testTag("top_bar_refresh_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = strings.cdRefresh
                                )
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!useNavigationRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 4.dp,
                            modifier = Modifier.testTag("bottom_navigation_bar")
                        ) {
                            FooterAction.entries.forEach { action ->
                                val selected = isFooterSelected(action, uiState.selectedTab)
                                val label = footerLabel(action, strings)
                                val isWhatsApp = action == FooterAction.WHATSAPP_CONNECT

                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { handleFooterAction(action) },
                                    modifier = Modifier.testTag("nav_tab_${action.name.lowercase()}"),
                                    icon = {
                                        FooterActionIcon(
                                            action = action,
                                            selected = selected,
                                            contentDescription = label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (selected || isWhatsApp) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = if (isWhatsApp) extended.holidayText else MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = if (isWhatsApp) extended.holidayText else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavigationRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxHeight()
                                .testTag("navigation_rail")
                        ) {
                            Spacer(modifier = Modifier.size(12.dp))
                            FooterAction.entries.forEach { action ->
                                val selected = isFooterSelected(action, uiState.selectedTab)
                                val label = footerLabel(action, strings)
                                val isWhatsApp = action == FooterAction.WHATSAPP_CONNECT

                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { handleFooterAction(action) },
                                    modifier = Modifier.testTag("nav_tab_${action.name.lowercase()}"),
                                    icon = {
                                        FooterActionIcon(
                                            action = action,
                                            selected = selected,
                                            contentDescription = label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = if (isWhatsApp) extended.holidayText else MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = if (isWhatsApp) extended.holidayText else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        // 1. Native App-Formatted Home Screen
                        if (uiState.selectedTab == PortalTab.HOME) {
                            SchoolHomeScreen(
                                uiState = uiState,
                                onVisitWebsiteDesktop = { viewModel.openWebsitePortal() },
                                onOpenLoginPortal = { viewModel.openLoginPortal() },
                                onOpenWhatsApp = openWhatsAppConnect,
                                onSubmitAdmissionEnquiry = { studentName, parentName, phone, className, note ->
                                    val formatted = buildString {
                                        append("Admission Enquiry — Amar Bhartiya Vidhya Mandir H.S. School\n")
                                        append("Student Name: $studentName\n")
                                        append("Parent Name: $parentName\n")
                                        append("Class Applying For: $className\n")
                                        append("Mobile: $phone")
                                        if (note.isNotBlank()) {
                                            append("\nVillage / Note: $note")
                                        }
                                    }
                                    openWhatsAppWithMessage(formatted, strings.enquirySubmittedToast)
                                },
                                onRefreshNotices = { viewModel.refreshNotices() },
                                onNoticeClick = { viewModel.openNoticeDetail(it) }
                            )
                        }

                        // 2. Official Website opened inside app in Desktop Mode when user taps "Visit Website"
                        if (hasMountedWebsite) {
                            val isWebsiteActive = uiState.selectedTab == PortalTab.WEBSITE_DESKTOP
                            SchoolWebPortalScreen(
                                homeUrl = SchoolPortalUrls.OFFICIAL_WEBSITE,
                                targetUrl = uiState.websiteCurrentUrl,
                                reloadTrigger = uiState.websiteReloadTrigger,
                                isActive = isWebsiteActive,
                                portalTag = "website_desktop",
                                desktopMode = true,
                                hideLeftSidebarAndExtractCards = false,
                                onPageDataExtracted = { viewModel.ingestWebViewNoticePayload(it) },
                                onUserLoggedOut = {
                                    viewModel.onLogoutCompleted()
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(strings.loggedOutSuccessMsg)
                                    }
                                }
                            )

                            if (isWebsiteActive) {
                                ExtendedFloatingActionButton(
                                    onClick = { viewModel.selectTab(PortalTab.HOME) },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = null
                                        )
                                    },
                                    text = {
                                        Text(
                                            text = strings.actionBackToHome,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    },
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = Color.White,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(16.dp)
                                        .testTag("website_back_to_home_fab")
                                )
                            }
                        }

                        // 3. Native App-Formatted Login Page (Student / Staff / Admin) -> Forwards to Existing Dashboard
                        if (hasMountedLogin) {
                            val isLoginTabActive = uiState.selectedTab == PortalTab.STUDENT_LOGIN
                            val showNativeLoginPage = isLoginTabActive && !uiState.isUserLoggedIn
                            val isLoginWebViewVisible =
                                isLoginTabActive && uiState.isUserLoggedIn && !uiState.showLoginCardsOverlay

                            Column(
                                modifier = if (isLoginWebViewVisible || showNativeLoginPage) Modifier.fillMaxSize() else Modifier.size(0.dp)
                            ) {
                                if (isLoginWebViewVisible && uiState.isUserLoggedIn) {
                                    LoggedInProfileHeaderBar(
                                        userName = uiState.loggedInUserName,
                                        userPhotoUrl = uiState.loggedInUserPhotoUrl,
                                        onLogout = { viewModel.triggerNativeLogout() }
                                    )
                                }

                                SchoolWebPortalScreen(
                                    homeUrl = SchoolPortalUrls.LOGIN_PORTAL,
                                    targetUrl = uiState.loginCurrentUrl,
                                    reloadTrigger = uiState.loginReloadTrigger,
                                    isActive = isLoginWebViewVisible,
                                    portalTag = "login",
                                    desktopMode = true,
                                    hideLeftSidebarAndExtractCards = true,
                                    keepLaidOutInBackground = showNativeLoginPage,
                                    logoutRequestCounter = uiState.logoutRequestCounter,
                                    logoutUrlHint = uiState.loggedInLogoutUrl,
                                    loginSubmissionRequest = uiState.loginSubmissionRequest,
                                    onLoginMenuExtracted = { json, url ->
                                        viewModel.onLoginPortalMenuExtracted(json, url)
                                    },
                                    onLoginAuthError = { errMsg ->
                                        viewModel.onLoginAuthError(errMsg)
                                    },
                                    onUserLoggedOut = {
                                        viewModel.onLogoutCompleted()
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar(strings.loggedOutSuccessMsg)
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (showNativeLoginPage) {
                                SchoolLoginScreen(
                                    selectedRole = uiState.selectedLoginRole,
                                    isAuthenticating = uiState.isAuthenticating,
                                    errorMessage = uiState.loginErrorMessage,
                                    onSelectRole = { viewModel.selectLoginRole(it) },
                                    onClearError = { viewModel.clearLoginError() },
                                    onSubmitLogin = { user, pass, remember ->
                                        viewModel.submitNativeLogin(user, pass, remember)
                                    }
                                )
                            }

                            if (isLoginTabActive &&
                                uiState.isUserLoggedIn &&
                                uiState.showLoginCardsOverlay &&
                                uiState.loginMenuCards.isNotEmpty()
                            ) {
                                LoginDashboardCardsView(
                                    menuCards = uiState.loginMenuCards,
                                    loggedInUserName = uiState.loggedInUserName,
                                    loggedInUserPhotoUrl = uiState.loggedInUserPhotoUrl,
                                    onSelectUrl = { url -> viewModel.openLoginMenuDestination(url) },
                                    onViewCurrentPage = { viewModel.setLoginCardsOverlayVisible(false) },
                                    onLogout = { viewModel.triggerNativeLogout() }
                                )
                            }

                            if (isLoginTabActive &&
                                uiState.isUserLoggedIn &&
                                !uiState.showLoginCardsOverlay &&
                                uiState.loginMenuCards.isNotEmpty()
                            ) {
                                ExtendedFloatingActionButton(
                                    onClick = { viewModel.setLoginCardsOverlayVisible(true) },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Filled.GridView,
                                            contentDescription = null
                                        )
                                    },
                                    text = {
                                        Text(
                                            text = strings.actionShowMenuCards,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    },
                                    containerColor = extended.goldAccent,
                                    contentColor = Color.White,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(16.dp)
                                        .testTag("open_login_cards_fab")
                                )
                            }
                        }
                    }
                }
            }

            // Modal Bottom Sheets (Notifications & Notice Detail)
            uiState.selectedNoticeDetail?.let { notice ->
                NoticeDetailSheet(
                    notice = notice,
                    language = uiState.language,
                    onDismiss = { viewModel.closeNoticeDetail() },
                    onOpenInPortal = { url ->
                        if (url.contains("/login", ignoreCase = true)) {
                            viewModel.openLoginPortal(url)
                        } else {
                            viewModel.openWebsitePortal(url)
                        }
                    }
                )
            }

            if (uiState.showNotificationsSheet) {
                NotificationsBottomSheet(
                    notices = uiState.notices,
                    language = uiState.language,
                    onDismiss = { viewModel.setNotificationsSheetVisible(false) },
                    onMarkAllRead = { viewModel.markAllNoticesRead() },
                    onNoticeSelected = { viewModel.openNoticeDetail(it) }
                )
            }
        }
    }
}

private fun isFooterSelected(action: FooterAction, activeTab: PortalTab): Boolean = when (action) {
    FooterAction.HOME -> activeTab == PortalTab.HOME || activeTab == PortalTab.WEBSITE_DESKTOP
    FooterAction.WHATSAPP_CONNECT -> false
    FooterAction.STUDENT_LOGIN -> activeTab == PortalTab.STUDENT_LOGIN
}

private fun footerLabel(action: FooterAction, strings: AppStrings): String = when (action) {
    FooterAction.HOME -> strings.tabHome
    FooterAction.WHATSAPP_CONNECT -> strings.tabWhatsApp
    FooterAction.STUDENT_LOGIN -> strings.tabStudentLogin
}

@Composable
private fun FooterActionIcon(
    action: FooterAction,
    selected: Boolean,
    contentDescription: String
) {
    when (action) {
        FooterAction.HOME -> Icon(
            imageVector = if (selected) Icons.Filled.Home else Icons.Outlined.Home,
            contentDescription = contentDescription
        )
        FooterAction.WHATSAPP_CONNECT -> Icon(
            painter = painterResource(id = R.drawable.ic_whatsapp),
            contentDescription = contentDescription,
            modifier = Modifier.size(23.dp)
        )
        FooterAction.STUDENT_LOGIN -> Icon(
            imageVector = if (selected) Icons.AutoMirrored.Filled.Login else Icons.AutoMirrored.Outlined.Login,
            contentDescription = contentDescription
        )
    }
}

private fun launchWhatsAppChat(context: Context, prefillMessage: String): Boolean {
    val encodedText = Uri.encode(prefillMessage)
    val whatsappUri = Uri.parse("${SchoolPortalUrls.WHATSAPP_BASE_URL}?text=$encodedText")
    val intent = Intent(Intent.ACTION_VIEW, whatsappUri)
    return runCatching {
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}
