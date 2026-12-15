package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SchoolNoticeRepository
import com.example.model.AppLanguage
import com.example.model.LoginRole
import com.example.model.LoginSubmissionRequest
import com.example.model.PortalMenuCardItem
import com.example.model.PortalMenuSubItem
import com.example.model.PortalTab
import com.example.model.SchoolNotice
import com.example.model.SchoolPortalUrls
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

data class PortalUiState(
    val selectedTab: PortalTab = PortalTab.HOME,        // Native App-Formatted Home Page
    val language: AppLanguage = AppLanguage.ENGLISH,     // Default is English
    val notices: List<SchoolNotice> = emptyList(),
    val isRefreshingNotices: Boolean = false,
    val lastSyncedLabel: String = "",
    val selectedNoticeDetail: SchoolNotice? = null,
    val showNotificationsSheet: Boolean = false,
    val websiteCurrentUrl: String = SchoolPortalUrls.OFFICIAL_WEBSITE,
    val loginCurrentUrl: String = SchoolPortalUrls.LOGIN_PORTAL,
    val websiteReloadTrigger: Int = 0,
    val loginReloadTrigger: Int = 0,
    // Native App-Formatted Login Page state (Student, Staff, Admin)
    val selectedLoginRole: LoginRole = LoginRole.STUDENT,
    val isAuthenticating: Boolean = false,
    val loginErrorMessage: String? = null,
    val loginSubmissionRequest: LoginSubmissionRequest? = null,
    // Logged-in WordPress/Weblizar sidebar menu converted into Dashboard Cards & Staff Profile Header
    val loginMenuCards: List<PortalMenuCardItem> = emptyList(),
    val showLoginCardsOverlay: Boolean = false,
    val loggedInUserName: String = "",
    val loggedInUserPhotoUrl: String = "",
    val loggedInLogoutUrl: String = "",
    val isUserLoggedIn: Boolean = false,
    val logoutRequestCounter: Int = 0,
    // Live About Us content & map coordinates synced directly from abvm.42web.io
    val websiteAboutParagraphs: List<String> = emptyList(),
    val mapLat: Double = SchoolPortalUrls.DEFAULT_SCHOOL_LAT,
    val mapLng: Double = SchoolPortalUrls.DEFAULT_SCHOOL_LNG
) {
    val unreadCount: Int
        get() = notices.count { it.isUnread }
}

class SchoolPortalViewModel(
    private val repository: SchoolNoticeRepository = SchoolNoticeRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(PortalUiState())
    val uiState: StateFlow<PortalUiState> = _uiState.asStateFlow()

    init {
        refreshNotices()
        startAutomaticLiveSyncLoop()
    }

    private fun startAutomaticLiveSyncLoop() {
        viewModelScope.launch {
            while (isActive) {
                delay(75_000L)
                refreshNotices(silent = true)
            }
        }
    }

    fun selectTab(tab: PortalTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun toggleLanguage(): AppLanguage {
        val next = if (_uiState.value.language == AppLanguage.ENGLISH) {
            AppLanguage.HINDI
        } else {
            AppLanguage.ENGLISH
        }
        _uiState.update { it.copy(language = next) }
        return next
    }

    fun openWebsitePortal(url: String = SchoolPortalUrls.OFFICIAL_WEBSITE) {
        _uiState.update {
            it.copy(
                selectedTab = PortalTab.WEBSITE_DESKTOP,
                websiteCurrentUrl = url,
                showNotificationsSheet = false,
                selectedNoticeDetail = null
            )
        }
    }

    fun openLoginPortal(url: String = SchoolPortalUrls.LOGIN_PORTAL) {
        _uiState.update {
            it.copy(
                selectedTab = PortalTab.STUDENT_LOGIN,
                loginCurrentUrl = url,
                showLoginCardsOverlay = false,
                showNotificationsSheet = false,
                selectedNoticeDetail = null
            )
        }
    }

    fun openLoginMenuDestination(url: String) {
        _uiState.update {
            it.copy(
                selectedTab = PortalTab.STUDENT_LOGIN,
                loginCurrentUrl = url,
                showLoginCardsOverlay = false
            )
        }
    }

    fun setLoginCardsOverlayVisible(visible: Boolean) {
        _uiState.update { it.copy(showLoginCardsOverlay = visible) }
    }

    fun selectLoginRole(role: LoginRole) {
        _uiState.update {
            it.copy(
                selectedLoginRole = role,
                loginErrorMessage = null
            )
        }
    }

    fun clearLoginError() {
        _uiState.update { it.copy(loginErrorMessage = null) }
    }

    fun submitNativeLogin(username: String, password: String, rememberMe: Boolean) {
        val nextId = (_uiState.value.loginSubmissionRequest?.requestId ?: 0) + 1
        _uiState.update { state ->
            state.copy(
                isAuthenticating = true,
                loginErrorMessage = null,
                loginSubmissionRequest = LoginSubmissionRequest(
                    requestId = nextId,
                    username = username.trim(),
                    password = password,
                    rememberMe = rememberMe,
                    role = state.selectedLoginRole
                )
            )
        }
    }

    fun onLoginAuthError(message: String) {
        _uiState.update {
            it.copy(
                isAuthenticating = false,
                loginErrorMessage = message.ifBlank { null }
            )
        }
    }

    fun triggerNativeLogout() {
        _uiState.update { it.copy(logoutRequestCounter = it.logoutRequestCounter + 1) }
    }

    /**
     * Called whenever ANY role (Student, Staff, Admin) logs out either via the web portal
     * or via the app's Logout button — clears login state and forwards directly to Home Dashboard.
     */
    fun onLogoutCompleted() {
        _uiState.update {
            it.copy(
                selectedTab = PortalTab.HOME,
                loginCurrentUrl = SchoolPortalUrls.LOGIN_PORTAL,
                loginMenuCards = emptyList(),
                showLoginCardsOverlay = false,
                loggedInUserName = "",
                loggedInUserPhotoUrl = "",
                loggedInLogoutUrl = "",
                isUserLoggedIn = false,
                isAuthenticating = false,
                loginErrorMessage = null,
                loginSubmissionRequest = null
            )
        }
    }

    fun onLoginPortalMenuExtracted(rawJson: String, currentPageUrl: String) {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty() || trimmed == "null" || trimmed == "\"\"") return

        val unwrapped = if (trimmed.startsWith("\"") && trimmed.endsWith("\"")) {
            runCatching { JSONObject("{\"v\":$trimmed}").getString("v") }.getOrElse { trimmed }
        } else {
            trimmed
        }

        val root = runCatching { JSONObject(unwrapped) }.getOrNull() ?: return
        val itemsArray = root.optJSONArray("items") ?: JSONArray()
        val userName = root.optString("userName").trim()
        val userPhoto = root.optString("userPhoto").trim()
        val logoutUrl = root.optString("logoutUrl").trim()
        val isLoggedIn = root.optBoolean("isLoggedIn", false)
        val isDashboardHome = root.optBoolean("isDashboardHome", false)

        val parsedCards = buildList {
            for (i in 0 until itemsArray.length()) {
                val obj = itemsArray.optJSONObject(i) ?: continue
                val title = obj.optString("title").trim()
                val url = obj.optString("url").trim()
                val iconKey = obj.optString("iconKey").trim()
                if (title.isBlank() || url.isBlank()) continue

                val subList = mutableListOf<PortalMenuSubItem>()
                val subsArray = obj.optJSONArray("subItems")
                if (subsArray != null) {
                    for (j in 0 until subsArray.length()) {
                        val sub = subsArray.optJSONObject(j) ?: continue
                        val sTitle = sub.optString("title").trim()
                        val sUrl = sub.optString("url").trim()
                        if (sTitle.isNotBlank() && sUrl.isNotBlank()) {
                            subList.add(PortalMenuSubItem(title = sTitle, url = sUrl))
                        }
                    }
                }

                add(
                    PortalMenuCardItem(
                        id = "menu_${i}_${title.hashCode()}",
                        title = title,
                        url = url,
                        iconKey = iconKey,
                        subItems = subList
                    )
                )
            }
        }

        val isLoginFormUrl = currentPageUrl.contains("/login", ignoreCase = true) ||
            currentPageUrl.contains("wp-login.php", ignoreCase = true)

        if (parsedCards.isNotEmpty() || isLoggedIn || userName.isNotBlank()) {
            val shouldOpenCardsAutomatically = parsedCards.isNotEmpty() && (
                isDashboardHome ||
                    currentPageUrl.endsWith("/wp-admin/") ||
                    currentPageUrl.endsWith("/wp-admin") ||
                    currentPageUrl.contains("/wp-admin/index.php", ignoreCase = true)
                )

            _uiState.update { state ->
                state.copy(
                    loginMenuCards = parsedCards.ifEmpty { state.loginMenuCards },
                    loggedInUserName = userName.ifBlank { state.loggedInUserName },
                    loggedInUserPhotoUrl = userPhoto.ifBlank { state.loggedInUserPhotoUrl },
                    loggedInLogoutUrl = logoutUrl.ifBlank { state.loggedInLogoutUrl },
                    isUserLoggedIn = true,
                    isAuthenticating = false,
                    loginErrorMessage = null,
                    showLoginCardsOverlay = if (shouldOpenCardsAutomatically) true else state.showLoginCardsOverlay
                )
            }
        } else if (isLoginFormUrl) {
            _uiState.update {
                it.copy(
                    loginMenuCards = emptyList(),
                    showLoginCardsOverlay = false,
                    loggedInUserName = "",
                    loggedInUserPhotoUrl = "",
                    loggedInLogoutUrl = "",
                    isUserLoggedIn = false
                )
            }
        }
    }

    fun openNoticeDetail(notice: SchoolNotice) {
        _uiState.update { state ->
            state.copy(
                selectedNoticeDetail = notice.copy(isUnread = false),
                showNotificationsSheet = false,
                notices = state.notices.map {
                    if (it.id == notice.id) it.copy(isUnread = false) else it
                }
            )
        }
    }

    fun closeNoticeDetail() {
        _uiState.update { it.copy(selectedNoticeDetail = null) }
    }

    fun setNotificationsSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showNotificationsSheet = visible) }
    }

    fun markAllNoticesRead() {
        _uiState.update { state ->
            state.copy(notices = state.notices.map { it.copy(isUnread = false) })
        }
    }

    fun refreshActiveTab() {
        when (_uiState.value.selectedTab) {
            PortalTab.HOME -> refreshNotices()
            PortalTab.WEBSITE_DESKTOP -> {
                _uiState.update { it.copy(websiteReloadTrigger = it.websiteReloadTrigger + 1) }
                refreshNotices(silent = true)
            }
            PortalTab.STUDENT_LOGIN -> {
                _uiState.update { it.copy(loginReloadTrigger = it.loginReloadTrigger + 1) }
            }
        }
    }

    fun ingestWebViewNoticePayload(rawJson: String) {
        viewModelScope.launch {
            val parsed = repository.parseWebViewSyncPayload(rawJson) ?: return@launch
            val readIds = _uiState.value.notices.filter { !it.isUnread }.map { it.id }.toSet()
            val merged = parsed.notices.map { notice ->
                if (notice.id in readIds) notice.copy(isUnread = false) else notice
            }
            _uiState.update { state ->
                state.copy(
                    notices = merged,
                    lastSyncedLabel = parsed.lastSyncedLabel,
                    isRefreshingNotices = false,
                    websiteAboutParagraphs = parsed.aboutParagraphs.ifEmpty { state.websiteAboutParagraphs },
                    mapLat = parsed.mapLatitude ?: state.mapLat,
                    mapLng = parsed.mapLongitude ?: state.mapLng
                )
            }
        }
    }

    fun refreshNotices(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) {
                _uiState.update { it.copy(isRefreshingNotices = true) }
            }
            val result = repository.fetchLiveNoticesOnly()
            val previouslyReadIds = _uiState.value.notices.filter { !it.isUnread }.map { it.id }.toSet()
            val mergedNotices = result.notices.map { notice ->
                if (notice.id in previouslyReadIds) notice.copy(isUnread = false) else notice
            }
            _uiState.update { state ->
                val finalNotices = if (mergedNotices.isNotEmpty() || !silent) mergedNotices else state.notices
                state.copy(
                    notices = finalNotices,
                    lastSyncedLabel = result.lastSyncedLabel,
                    isRefreshingNotices = false,
                    websiteAboutParagraphs = result.aboutParagraphs.ifEmpty { state.websiteAboutParagraphs },
                    mapLat = result.mapLatitude ?: state.mapLat,
                    mapLng = result.mapLongitude ?: state.mapLng
                )
            }
        }
    }
}
