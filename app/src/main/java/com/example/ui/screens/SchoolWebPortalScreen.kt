package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.SchoolNoticeRepository
import com.example.model.LoginSubmissionRequest
import com.example.model.SchoolPortalUrls
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.LocalAbvmColors
import kotlinx.coroutines.delay
import org.json.JSONObject

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SchoolWebPortalScreen(
    homeUrl: String,
    targetUrl: String,
    reloadTrigger: Int,
    isActive: Boolean,
    portalTag: String,
    desktopMode: Boolean = false,
    hideLeftSidebarAndExtractCards: Boolean = false,
    keepLaidOutInBackground: Boolean = false,
    logoutRequestCounter: Int = 0,
    logoutUrlHint: String = "",
    loginSubmissionRequest: LoginSubmissionRequest? = null,
    onPageDataExtracted: ((String) -> Unit)? = null,
    onLoginMenuExtracted: ((String, String) -> Unit)? = null,
    onLoginAuthError: ((String) -> Unit)? = null,
    onUserLoggedOut: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val extended = LocalAbvmColors.current
    val strings = LocalAppStrings.current

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var currentUrl by remember { mutableStateOf(targetUrl) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var isResolvingInitialLoad by remember { mutableStateOf(true) }
    var canGoBack by remember { mutableStateOf(false) }
    var hasMainFrameError by remember { mutableStateOf(false) }
    var isHandlingLogout by remember { mutableStateOf(false) }
    var lastLoadedTargetUrl by remember { mutableStateOf(targetUrl) }
    var lastHandledReload by remember { mutableIntStateOf(reloadTrigger) }
    var lastHandledLogout by remember { mutableIntStateOf(logoutRequestCounter) }
    var lastHandledLoginRequestId by remember { mutableIntStateOf(0) }
    var pendingLoginRequest by remember { mutableStateOf<LoginSubmissionRequest?>(null) }
    var activeAuthRequestId by remember { mutableIntStateOf(0) }
    var pendingFileChooserCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }

    val inspectPostLoginOutcome: (WebView, Int, String) -> Unit = { view, reqId, pageUrl ->
        if (activeAuthRequestId == reqId) {
            view.evaluateJavascript(HIDE_SIDEBAR_AND_EXTRACT_MENU_JS) { menuJson ->
                val cleanedMenu = menuJson.orEmpty()
                if (cleanedMenu.isNotBlank() && cleanedMenu != "null" && cleanedMenu != "\"\"") {
                    val isNowLoggedIn = cleanedMenu.contains("\"isLoggedIn\":true") ||
                        !cleanedMenu.contains("\"items\":[]")
                    if (isNowLoggedIn) {
                        activeAuthRequestId = 0
                        onLoginMenuExtracted?.invoke(cleanedMenu, pageUrl)
                        return@evaluateJavascript
                    }
                }
                view.evaluateJavascript(EXTRACT_LOGIN_ERROR_JS) { rawErr ->
                    val errText = unwrapJsJsonString(rawErr)
                    if (errText.isNotBlank() && activeAuthRequestId == reqId) {
                        activeAuthRequestId = 0
                        onLoginAuthError?.invoke(errText)
                    }
                }
            }
        }
    }

    val executeLoginSubmission: (WebView?, LoginSubmissionRequest) -> Unit = { view, req ->
        if (view != null) {
            activeAuthRequestId = req.requestId
            view.evaluateJavascript(buildAutoSubmitLoginJs(req)) { rawStatus ->
                val status = unwrapJsJsonString(rawStatus)
                if (status == "submitted") {
                    pendingLoginRequest = null
                    // Poll cleanly for both AJAX login responses (Weblizar) and form reloads
                    val pollDelays = listOf(1800L, 4000L, 7000L)
                    pollDelays.forEach { waitMs ->
                        view.postDelayed({
                            inspectPostLoginOutcome(view, req.requestId, view.url.orEmpty())
                        }, waitMs)
                    }
                } else {
                    // Page is still resolving InfinityFree cookie challenge or loading /login/ — queue it
                    pendingLoginRequest = req
                    val cur = view.url.orEmpty()
                    if (!cur.contains(SchoolPortalUrls.ALLOWED_HOST, ignoreCase = true)) {
                        view.loadUrl(homeUrl)
                    }
                }
            }
        } else {
            pendingLoginRequest = req
        }
    }

    val performCleanLogout: (WebView?, String?) -> Unit = { view, targetLogoutUrl ->
        if (!isHandlingLogout) {
            isHandlingLogout = true
            hasMainFrameError = false
            isLoading = false
            isResolvingInitialLoad = false
            pendingLoginRequest = null
            activeAuthRequestId = 0

            val urlToRevoke = targetLogoutUrl?.takeIf { it.startsWith("http", ignoreCase = true) }
                ?: logoutUrlHint.takeIf { it.startsWith("http", ignoreCase = true) }

            if (view != null) {
                if (!urlToRevoke.isNullOrBlank()) {
                    val escaped = urlToRevoke.replace("\\", "\\\\").replace("'", "\\'")
                    view.evaluateJavascript(
                        "(function(){try{fetch('$escaped',{credentials:'include',mode:'no-cors'});}catch(e){}})();",
                        null
                    )
                }
                view.evaluateJavascript(
                    "(function(){try{localStorage.clear();sessionStorage.clear();}catch(e){}})();",
                    null
                )
                view.stopLoading()
            }

            val cm = CookieManager.getInstance()
            cm.removeAllCookies {
                cm.flush()
                view?.post {
                    view.clearHistory()
                    lastLoadedTargetUrl = homeUrl
                    view.loadUrl(homeUrl)
                    isHandlingLogout = false
                }
            }
            if (view == null) {
                isHandlingLogout = false
            }
            onUserLoggedOut?.invoke()
        }
    }

    val fileChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        val callback = pendingFileChooserCallback
        pendingFileChooserCallback = null
        if (callback != null) {
            callback.onReceiveValue(if (uri != null) arrayOf(uri) else null)
        }
    }

    // Handle Android Back button inside the active WebView before returning to Home
    BackHandler(enabled = isActive && canGoBack) {
        webViewRef?.goBack()
    }

    // Respond to native Login Form submission (Student / Staff / Admin)
    LaunchedEffect(loginSubmissionRequest?.requestId) {
        val req = loginSubmissionRequest ?: return@LaunchedEffect
        if (req.requestId != lastHandledLoginRequestId) {
            lastHandledLoginRequestId = req.requestId
            hasMainFrameError = false
            executeLoginSubmission(webViewRef, req)
            // Safety timeout so the Sign In spinner never hangs indefinitely
            delay(15_000L)
            if (activeAuthRequestId == req.requestId) {
                activeAuthRequestId = 0
                pendingLoginRequest = null
                onLoginAuthError?.invoke(strings.loginFailedFallbackError)
            }
        }
    }

    // Respond to native Logout button click from Staff/Student profile header
    LaunchedEffect(logoutRequestCounter) {
        if (logoutRequestCounter != lastHandledLogout) {
            lastHandledLogout = logoutRequestCounter
            performCleanLogout(webViewRef, logoutUrlHint)
        }
    }

    // Respond to Top App Bar Refresh action
    LaunchedEffect(reloadTrigger) {
        if (reloadTrigger != lastHandledReload) {
            lastHandledReload = reloadTrigger
            hasMainFrameError = false
            webViewRef?.reload()
        }
    }

    // Respond to menu card clicks or deep-link URL changes
    LaunchedEffect(targetUrl) {
        if (targetUrl != lastLoadedTargetUrl) {
            lastLoadedTargetUrl = targetUrl
            hasMainFrameError = false
            webViewRef?.loadUrl(targetUrl)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            pendingFileChooserCallback?.onReceiveValue(null)
            pendingFileChooserCallback = null
            webViewRef?.stopLoading()
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    Column(
        modifier = (if (isActive || keepLaidOutInBackground) modifier.fillMaxSize() else Modifier.size(0.dp))
            .background(MaterialTheme.colorScheme.background)
            .testTag("webview_screen_$portalTag")
    ) {
        // Pure full-screen app experience — no browser URL/link preview header
        if (isActive) {
            AnimatedVisibility(visible = isLoading) {
                LinearProgressIndicator(
                    progress = { (loadProgress / 100f).coerceIn(0.08f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = extended.goldAccent,
                    trackColor = MaterialTheme.colorScheme.primaryContainer
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )

                        val cookieManager = CookieManager.getInstance()
                        cookieManager.setAcceptCookie(true)
                        cookieManager.setAcceptThirdPartyCookies(this, true)

                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            databaseEnabled = true
                            loadsImagesAutomatically = true
                            useWideViewPort = true
                            loadWithOverviewMode = true
                            builtInZoomControls = true
                            displayZoomControls = false
                            setSupportZoom(true)
                            javaScriptCanOpenWindowsAutomatically = true
                            cacheMode = WebSettings.LOAD_DEFAULT
                            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            // Responsive mobile Chrome UA for fit-to-app Home; Desktop UA for Desktop Login
                            userAgentString = if (desktopMode) {
                                SchoolPortalUrls.DESKTOP_USER_AGENT
                            } else {
                                MOBILE_CHROME_USER_AGENT
                            }
                            if (!desktopMode) {
                                textZoom = 100
                            }
                        }

                        if (!desktopMode) {
                            setInitialScale(0)
                        }

                        setDownloadListener { url, _, _, _, _ ->
                            runCatching {
                                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }
                        }

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                loadProgress = newProgress
                                isLoading = newProgress < 100
                            }

                            override fun onShowFileChooser(
                                webView: WebView?,
                                filePathCallback: ValueCallback<Array<Uri>>?,
                                fileChooserParams: FileChooserParams?
                            ): Boolean {
                                pendingFileChooserCallback?.onReceiveValue(null)
                                pendingFileChooserCallback = filePathCallback
                                return runCatching {
                                    fileChooserLauncher.launch("*/*")
                                    true
                                }.getOrDefault(false)
                            }
                        }

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val uri = request?.url ?: return false
                                val urlStr = uri.toString()
                                val scheme = uri.scheme?.lowercase() ?: return false
                                val host = uri.host?.lowercase().orEmpty()

                                // Intercept Student/Staff/Admin Logout links cleanly — prevents "Unable to Reach School Portal"
                                // and forwards EVERY role directly to the School App Dashboard.
                                if (onUserLoggedOut != null && isLogoutNavigationUrl(urlStr)) {
                                    performCleanLogout(view, urlStr)
                                    return true
                                }

                                if (scheme == "http" || scheme == "https") {
                                    if (host == SchoolPortalUrls.ALLOWED_HOST ||
                                        host.endsWith(".${SchoolPortalUrls.ALLOWED_HOST}")
                                    ) {
                                        return false
                                    }
                                    runCatching {
                                        ctx.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                    }
                                    return true
                                }

                                runCatching {
                                    ctx.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                }
                                return true
                            }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                val startedUrl = url.orEmpty()
                                if (onUserLoggedOut != null && isLogoutNavigationUrl(startedUrl)) {
                                    performCleanLogout(view, startedUrl)
                                    return
                                }
                                hasMainFrameError = false
                                isLoading = true
                                if (startedUrl.isNotBlank()) {
                                    currentUrl = startedUrl
                                }
                                canGoBack = view?.canGoBack() == true
                            }

                            override fun onPageCommitVisible(view: WebView?, url: String?) {
                                super.onPageCommitVisible(view, url)
                                if (view != null) {
                                    applyViewportFit(view, ctx, desktopMode)
                                    if (hideLeftSidebarAndExtractCards) {
                                        view.evaluateJavascript(HIDE_WP_CHROME_EARLY_JS, null)
                                    }
                                }
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                isLoading = false
                                val resolvedUrl = url.orEmpty()
                                if (onUserLoggedOut != null && isLogoutNavigationUrl(resolvedUrl)) {
                                    performCleanLogout(view, resolvedUrl)
                                    return
                                }
                                if (resolvedUrl.isNotBlank()) {
                                    currentUrl = resolvedUrl
                                }
                                canGoBack = view?.canGoBack() == true
                                CookieManager.getInstance().flush()

                                if (view != null) {
                                    applyViewportFit(view, ctx, desktopMode)

                                    // Keep smooth loading cover during brief host JS cookie verification redirect
                                    view.evaluateJavascript(CHECK_HOST_CHALLENGE_JS) { state ->
                                        val isChallenge = state.orEmpty().contains("challenge")
                                        if (!isChallenge) {
                                            isResolvingInitialLoad = false
                                        }
                                    }
                                } else {
                                    isResolvingInitialLoad = false
                                }

                                // On Login portal: hide left-hand sidebar + WP upper "Post" admin bar & extract role menu + profile photo/name
                                if (view != null &&
                                    hideLeftSidebarAndExtractCards &&
                                    resolvedUrl.contains(SchoolPortalUrls.ALLOWED_HOST, ignoreCase = true)
                                ) {
                                    // If a native login request was queued while host challenge loaded, submit it now!
                                    val queued = pendingLoginRequest
                                    if (queued != null) {
                                        view.evaluateJavascript(CHECK_HOST_CHALLENGE_JS) { state ->
                                            if (!state.orEmpty().contains("challenge")) {
                                                executeLoginSubmission(view, queued)
                                            }
                                        }
                                    }

                                    val extractBlock = {
                                        view.evaluateJavascript(HIDE_SIDEBAR_AND_EXTRACT_MENU_JS) { menuJson ->
                                            if (!menuJson.isNullOrBlank() && menuJson != "null" && menuJson != "\"\"") {
                                                val isNowLoggedIn = menuJson.contains("\"isLoggedIn\":true") ||
                                                    !menuJson.contains("\"items\":[]")
                                                if (isNowLoggedIn) {
                                                    activeAuthRequestId = 0
                                                    pendingLoginRequest = null
                                                }
                                                onLoginMenuExtracted?.invoke(menuJson, resolvedUrl)
                                            }
                                        }
                                    }
                                    extractBlock()
                                    // Re-run once after images finish loading so Staff profile photo is captured cleanly
                                    view.postDelayed({ extractBlock() }, 900L)

                                    // Check for server-rendered WordPress login error after submit reload
                                    if (activeAuthRequestId != 0) {
                                        val reqSnapshot = activeAuthRequestId
                                        view.postDelayed({
                                            if (activeAuthRequestId == reqSnapshot) {
                                                view.evaluateJavascript(EXTRACT_LOGIN_ERROR_JS) { rawErr ->
                                                    val errText = unwrapJsJsonString(rawErr)
                                                    if (errText.isNotBlank() && activeAuthRequestId == reqSnapshot) {
                                                        activeAuthRequestId = 0
                                                        onLoginAuthError?.invoke(errText)
                                                    }
                                                }
                                            }
                                        }, 500L)
                                    }
                                }

                                // Sync live Weblizar notices & WordPress posts for notification alerts
                                if (view != null &&
                                    onPageDataExtracted != null &&
                                    resolvedUrl.contains(SchoolPortalUrls.ALLOWED_HOST, ignoreCase = true)
                                ) {
                                    view.evaluateJavascript(
                                        SchoolNoticeRepository.START_ASYNC_EXTRACTION_JS
                                    ) { startState ->
                                        if (startState.orEmpty().contains("started")) {
                                            view.postDelayed({
                                                view.evaluateJavascript(
                                                    SchoolNoticeRepository.READ_ASYNC_EXTRACTION_JS
                                                ) { rawResult ->
                                                    if (!rawResult.isNullOrBlank() && rawResult != "null" && rawResult != "\"\"") {
                                                        onPageDataExtracted.invoke(rawResult)
                                                    }
                                                }
                                            }, 1200L)
                                        }
                                    }
                                }
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                if (request?.isForMainFrame == true) {
                                    val failingUrl = request.url?.toString().orEmpty()
                                    val desc = error?.description?.toString().orEmpty()

                                    // Never show "Unable to Reach School Portal" during Logout or aborted redirects
                                    if (isHandlingLogout ||
                                        (onUserLoggedOut != null && isLogoutNavigationUrl(failingUrl))
                                    ) {
                                        performCleanLogout(view, failingUrl)
                                        return
                                    }
                                    if (desc.contains("ERR_ABORTED", ignoreCase = true) ||
                                        desc.contains("ERR_CACHE_MISS", ignoreCase = true)
                                    ) {
                                        return
                                    }

                                    isLoading = false
                                    isResolvingInitialLoad = false
                                    hasMainFrameError = true
                                }
                            }
                        }

                        webViewRef = this
                        loadUrl(targetUrl)
                    }
                },
                update = { view ->
                    webViewRef = view
                    view.visibility = if (isActive) View.VISIBLE else View.GONE
                }
            )

            // Smooth branded loading cover while initial host verification resolves (prevents visible reload jump)
            if (isActive && isResolvingInitialLoad && !hasMainFrameError) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(
                            color = extended.goldAccent,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(38.dp)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = strings.portalTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Clean offline / connection error recovery view
            if (isActive && hasMainFrameError) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WifiOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = strings.webviewErrorTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = strings.webviewErrorSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(
                                onClick = {
                                    hasMainFrameError = false
                                    webViewRef?.reload()
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("webview_retry_$portalTag"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.actionRetry)
                            }
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl.ifBlank { homeUrl }))
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("webview_open_browser_$portalTag"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(strings.actionOpenExternal)
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val MOBILE_CHROME_USER_AGENT: String =
    "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

private fun applyViewportFit(view: WebView, ctx: android.content.Context, desktopMode: Boolean) {
    if (desktopMode) {
        val density = ctx.resources.displayMetrics.density.coerceAtLeast(1f)
        val rawWidth = if (view.width > 0) view.width else ctx.resources.displayMetrics.widthPixels
        val dipWidth = (rawWidth / density).coerceIn(320f, 1280f)
        val desktopWidth = 1024
        val scale = (dipWidth / desktopWidth.toFloat()).coerceIn(0.30f, 1.0f)
        view.evaluateJavascript(buildDesktopComfortViewportJs(desktopWidth, scale), null)
    } else {
        view.evaluateJavascript(APP_FIT_RESPONSIVE_VIEWPORT_JS, null)
    }
}

private const val CHECK_HOST_CHALLENGE_JS: String = """
    (function() {
      try {
        var html = document.documentElement ? document.documentElement.innerHTML : '';
        var text = document.body ? (document.body.innerText || '').trim() : '';
        if (html.indexOf('aes.js') !== -1 && text.length < 40) {
          return 'challenge';
        }
        return 'ready';
      } catch(e) {
        return 'ready';
      }
    })();
"""

/**
 * Fits the ABVM Home website cleanly to the exact app screen width so there is zero
 * horizontal overflow, zero zoomed-out desktop shrinkage, and comfortable readability.
 */
private const val APP_FIT_RESPONSIVE_VIEWPORT_JS: String = """
    (function() {
      try {
        var meta = document.querySelector('meta[name="viewport"]');
        if (!meta) {
          meta = document.createElement('meta');
          meta.name = 'viewport';
          document.head.appendChild(meta);
        }
        meta.setAttribute('content', 'width=device-width, initial-scale=1.0, maximum-scale=3.0, user-scalable=yes');
        if (!document.getElementById('abvm-app-fit-style')) {
          var style = document.createElement('style');
          style.id = 'abvm-app-fit-style';
          style.textContent = [
            'html, body { max-width: 100% !important; width: 100% !important; overflow-x: hidden !important; box-sizing: border-box !important; }',
            'img, video, iframe, embed, object, svg { max-width: 100% !important; }',
            'table { max-width: 100% !important; }',
            '.container, .wrapper, .site, #page, main { max-width: 100% !important; box-sizing: border-box !important; }'
          ].join(' ');
          document.head.appendChild(style);
        }
      } catch(e) {}
    })();
"""

/**
 * Scales the Desktop Login portal cleanly using true Android DIP width so it fits
 * edge-to-edge inside the app screen without overflowing horizontally.
 */
private fun buildDesktopComfortViewportJs(desiredWidth: Int, scale: Float): String {
    val scaleFormatted = String.format(java.util.Locale.US, "%.3f", scale)
    return """
        (function() {
          try {
            var meta = document.querySelector('meta[name="viewport"]');
            if (!meta) {
              meta = document.createElement('meta');
              meta.name = 'viewport';
              document.head.appendChild(meta);
            }
            meta.setAttribute('content', 'width=$desiredWidth, initial-scale=$scaleFormatted, minimum-scale=0.25, maximum-scale=3.0, user-scalable=yes');
            if (!document.getElementById('abvm-desktop-comfort-style')) {
              var style = document.createElement('style');
              style.id = 'abvm-desktop-comfort-style';
              style.textContent = 'html, body { min-width: ${desiredWidth}px !important; overflow-x: auto !important; -webkit-text-size-adjust: 100%; }';
              document.head.appendChild(style);
            }
          } catch(e) {}
        })();
    """.trimIndent()
}

private fun unwrapJsJsonString(raw: String?): String {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty() || trimmed == "null" || trimmed == "\"\"") return ""
    return if (trimmed.startsWith("\"") && trimmed.endsWith("\"")) {
        runCatching { JSONObject("{\"v\":$trimmed}").getString("v") }.getOrElse { trimmed.trim('"') }
    } else {
        trimmed
    }
}

/**
 * Fills and submits the live WordPress / Weblizar login form on abvm.42web.io/login/
 * so Student, Staff, and Admin credentials authenticate directly through the real site
 * and forward straight into their existing role Dashboard.
 */
private fun buildAutoSubmitLoginJs(req: LoginSubmissionRequest): String {
    val userJson = JSONObject.quote(req.username)
    val passJson = JSONObject.quote(req.password)
    val rememberFlag = if (req.rememberMe) "true" else "false"
    return """
        (function() {
          try {
            var html = document.documentElement ? document.documentElement.innerHTML : '';
            if (html.indexOf('aes.js') !== -1 && (document.body.innerText || '').trim().length < 40) {
              return 'challenge';
            }

            var userInput =
              document.querySelector('input[name="log"]') ||
              document.querySelector('#user_login') ||
              document.querySelector('input[name="username"]') ||
              document.querySelector('input[name="user_login"]') ||
              document.querySelector('.wlsm-login-form input[type="text"], .wlsm-login-form input[type="email"]') ||
              document.querySelector('form input[type="text"], form input[type="email"]');

            var passInput =
              document.querySelector('input[name="pwd"]') ||
              document.querySelector('#user_pass') ||
              document.querySelector('input[name="password"]') ||
              document.querySelector('input[name="user_pass"]') ||
              document.querySelector('.wlsm-login-form input[type="password"]') ||
              document.querySelector('form input[type="password"]');

            if (!userInput || !passInput) {
              return 'no_form';
            }

            var setNativeValue = function(el, value) {
              var proto = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value');
              if (proto && proto.set) {
                proto.set.call(el, value);
              } else {
                el.value = value;
              }
              el.dispatchEvent(new Event('input', { bubbles: true }));
              el.dispatchEvent(new Event('change', { bubbles: true }));
            };

            setNativeValue(userInput, $userJson);
            setNativeValue(passInput, $passJson);

            var rem = document.querySelector('input[name="rememberme"], #rememberme');
            if (rem) {
              rem.checked = $rememberFlag;
            }

            var form = passInput.closest('form') || userInput.closest('form') || document.querySelector('#loginform, .wlsm-login-form');
            var submitBtn = form
              ? form.querySelector('button[type="submit"], input[type="submit"], #wp-submit, .wlsm-login-btn')
              : document.querySelector('#wp-submit, button[type="submit"], input[type="submit"]');

            if (submitBtn) {
              submitBtn.click();
            } else if (form) {
              form.submit();
            } else {
              return 'no_form';
            }
            return 'submitted';
          } catch(e) {
            return 'error';
          }
        })();
    """.trimIndent()
}

private const val EXTRACT_LOGIN_ERROR_JS: String = """
    (function() {
      try {
        var selectors = [
          '#login_error',
          '.wlsm-alert-danger',
          '.wlsm-error',
          '.alert-danger',
          '.login-error',
          '.toast-error .toast-message',
          '.toastr-error',
          '.text-danger',
          '.error'
        ];
        for (var i = 0; i < selectors.length; i++) {
          var el = document.querySelector(selectors[i]);
          if (el) {
            var style = window.getComputedStyle(el);
            if (style && (style.display === 'none' || style.visibility === 'hidden')) continue;
            var txt = (el.innerText || el.textContent || '').replace(/\s+/g, ' ').trim();
            if (txt.length >= 4 && txt.toLowerCase() !== 'error') {
              return txt.substring(0, 220);
            }
          }
        }
        return '';
      } catch(e) {
        return '';
      }
    })();
"""

private fun isLogoutNavigationUrl(url: String): Boolean {
    if (url.isBlank()) return false
    val lower = url.lowercase(java.util.Locale.US)
    return lower.contains("action=logout") ||
        lower.contains("loggedout=true") ||
        lower.contains("wlsm-logout") ||
        lower.contains("wlsm_logout") ||
        lower.contains("logout=1") ||
        lower.contains("logout=true") ||
        lower.endsWith("/logout") ||
        lower.endsWith("/logout/") ||
        lower.contains("/logout?") ||
        lower.startsWith("abvm://logout")
}

private const val HIDE_WP_CHROME_EARLY_JS: String = """
    (function() {
      try {
        var styleId = 'abvm-hide-left-sidebar-style';
        if (!document.getElementById(styleId)) {
          var st = document.createElement('style');
          st.id = styleId;
          st.textContent = [
            '#wpadminbar, #wp-admin-bar-new-content, #wp-admin-bar-site-name { display: none !important; height: 0 !important; visibility: hidden !important; }',
            'html.wp-toolbar, body.admin-bar { padding-top: 0 !important; margin-top: 0 !important; }',
            '#adminmenumain, #adminmenuback, #adminmenuwrap, #collapse-menu, #wp-admin-bar-menu-toggle { display: none !important; width: 0 !important; visibility: hidden !important; }',
            '#wpcontent, #wpfooter { margin-left: 0 !important; padding-left: 16px !important; padding-right: 16px !important; width: 100% !important; box-sizing: border-box !important; }',
            '.auto-fold #wpcontent, .auto-fold #wpfooter, .folded #wpcontent, .folded #wpfooter { margin-left: 0 !important; }',
            '.wlsm-st-menu, .wlsm-sidebar-menu { display: none !important; }',
            '.wlsm-st-content, .wlsm-main-content { width: 100% !important; max-width: 100% !important; margin-left: 0 !important; }'
          ].join(' ');
          document.head.appendChild(st);
        }
      } catch(e) {}
    })();
"""

/**
 * On logged-in WordPress / Weblizar dashboards:
 * 1) Completely hides the WordPress upper admin bar (#wpadminbar with "+ New / Post") and left-hand sidebar menu.
 * 2) Expands main content to 100% full desktop width.
 * 3) Extracts every real role menu option, Staff/Student display name, profile photo, and logout URL.
 * 4) Intercepts any JS-driven Logout button clicks so every role forwards cleanly to the School App Dashboard.
 */
private const val HIDE_SIDEBAR_AND_EXTRACT_MENU_JS: String = """
    (function() {
      try {
        var styleId = 'abvm-hide-left-sidebar-style';
        if (!document.getElementById(styleId)) {
          var st = document.createElement('style');
          st.id = styleId;
          st.textContent = [
            '#wpadminbar, #wp-admin-bar-new-content, #wp-admin-bar-site-name { display: none !important; height: 0 !important; visibility: hidden !important; }',
            'html.wp-toolbar, body.admin-bar { padding-top: 0 !important; margin-top: 0 !important; }',
            '#adminmenumain, #adminmenuback, #adminmenuwrap, #collapse-menu, #wp-admin-bar-menu-toggle { display: none !important; width: 0 !important; visibility: hidden !important; }',
            '#wpcontent, #wpfooter { margin-left: 0 !important; padding-left: 16px !important; padding-right: 16px !important; width: 100% !important; box-sizing: border-box !important; }',
            '.auto-fold #wpcontent, .auto-fold #wpfooter, .folded #wpcontent, .folded #wpfooter { margin-left: 0 !important; }',
            '.wlsm-st-menu, .wlsm-sidebar-menu { display: none !important; }',
            '.wlsm-st-content, .wlsm-main-content { width: 100% !important; max-width: 100% !important; margin-left: 0 !important; }'
          ].join(' ');
          document.head.appendChild(st);
        }

        // Intercept JS/form-driven Logout clicks cleanly so Student/Staff logout never errors
        if (!window.__abvmLogoutHooked) {
          window.__abvmLogoutHooked = true;
          document.addEventListener('click', function(ev) {
            var target = ev.target && ev.target.closest ? ev.target.closest('a, button') : null;
            if (!target) return;
            var href = (target.getAttribute('href') || '').toLowerCase();
            var cls = (target.className || '').toString().toLowerCase();
            var txt = (target.innerText || target.textContent || '').replace(/\s+/g, ' ').trim().toLowerCase();
            if (href.indexOf('logout') !== -1 || cls.indexOf('logout') !== -1 || txt === 'logout' || txt === 'log out' || txt === 'sign out') {
              ev.preventDefault();
              ev.stopPropagation();
              window.location.href = (target.href && target.href.indexOf('http') === 0) ? target.href : 'abvm://logout';
            }
          }, true);
        }

        var items = [];
        var seen = {};
        var cleanLabel = function(el) {
          if (!el) return '';
          var clone = el.cloneNode(true);
          clone.querySelectorAll('.awaiting-mod, .update-plugins, .screen-reader-text').forEach(function(n) { n.remove(); });
          return (clone.innerText || clone.textContent || '').replace(/\s+/g, ' ').trim();
        };

        // 1. WordPress Admin & Weblizar Admin/Staff left sidebar (#adminmenu)
        document.querySelectorAll('#adminmenu > li.menu-top').forEach(function(li) {
          if (li.id === 'collapse-menu') return;
          var mainA = li.querySelector(':scope > a');
          if (!mainA || !mainA.href) return;
          var nameEl = mainA.querySelector('.wp-menu-name') || mainA;
          var title = cleanLabel(nameEl);
          if (!title || title.length < 2 || seen[title.toLowerCase()]) return;
          seen[title.toLowerCase()] = true;

          var iconEl = mainA.querySelector('.wp-menu-image');
          var iconKey = (iconEl ? iconEl.className : '') + ' ' + (li.id || '') + ' ' + title;

          var subItems = [];
          var seenSub = {};
          li.querySelectorAll('ul.wp-submenu li a').forEach(function(subA) {
            var sTitle = cleanLabel(subA);
            var sHref = subA.href || '';
            if (sTitle && sHref && !seenSub[sHref]) {
              seenSub[sHref] = true;
              subItems.push({ title: sTitle, url: sHref });
            }
          });

          items.push({
            title: title,
            url: mainA.href,
            iconKey: iconKey.toLowerCase(),
            subItems: subItems
          });
        });

        // 2. Weblizar Student Frontend Dashboard sidebar/tabs (excluding Logout which is handled in header)
        if (items.length === 0) {
          var studentSelectors = [
            '.wlsm-st-menu a',
            '.wlsm-student-nav a',
            '.wlsm-st-tabs a',
            '.wlsm-nav-link',
            '.wlsm-menu a'
          ];
          studentSelectors.forEach(function(sel) {
            document.querySelectorAll(sel).forEach(function(a) {
              var title = cleanLabel(a);
              var href = a.href || '';
              if (title && href && href.indexOf('javascript:') !== 0 &&
                  title.toLowerCase().indexOf('logout') === -1 &&
                  href.toLowerCase().indexOf('logout') === -1 &&
                  !seen[title.toLowerCase()]) {
                seen[title.toLowerCase()] = true;
                items.push({
                  title: title,
                  url: href,
                  iconKey: title.toLowerCase(),
                  subItems: []
                });
              }
            });
          });
        }

        // Extract Staff / Student Name cleanly
        var nameSelectors = [
          '#wp-admin-bar-user-info .display-name',
          '#wp-admin-bar-my-account .display-name',
          '#wp-admin-bar-my-account > a',
          '.wlsm-st-details-heading',
          '.wlsm-student-name',
          '.wlsm-logged-in-name'
        ];
        var userName = '';
        for (var ni = 0; ni < nameSelectors.length; ni++) {
          var nEl = document.querySelector(nameSelectors[ni]);
          if (nEl) {
            var rawN = (nEl.innerText || nEl.textContent || '').replace(/\s+/g, ' ').trim();
            rawN = rawN.replace(/^howdy,\s*/i, '').trim();
            if (rawN.length >= 2) {
              userName = rawN;
              break;
            }
          }
        }

        // Extract Staff / Student Profile Photo (inline data URI if same-origin, or URL for Gravatar)
        var photoSelectors = [
          '#wp-admin-bar-user-info img.avatar',
          '#wp-admin-bar-my-account img.avatar',
          '.wlsm-student-photo img',
          '.wlsm-st-avatar img',
          '.wlsm-avatar img',
          'img.avatar'
        ];
        var userPhoto = '';
        for (var pi = 0; pi < photoSelectors.length; pi++) {
          var pImg = document.querySelector(photoSelectors[pi]);
          if (pImg && pImg.src) {
            userPhoto = pImg.src;
            try {
              if (pImg.complete && pImg.naturalWidth > 0 && pImg.naturalWidth <= 512) {
                var cv = document.createElement('canvas');
                cv.width = pImg.naturalWidth;
                cv.height = pImg.naturalHeight;
                var c2d = cv.getContext('2d');
                c2d.drawImage(pImg, 0, 0);
                var dataUri = cv.toDataURL('image/png');
                if (dataUri && dataUri.length > 60 && dataUri.length < 180000) {
                  userPhoto = dataUri;
                }
              }
            } catch(corsErr) {
              // Cross-origin (e.g. Gravatar) — keep direct HTTPS URL for Coil
            }
            break;
          }
        }

        // Extract real WordPress / Weblizar Logout URL with nonce
        var logoutEl = document.querySelector('#wp-admin-bar-logout a, a[href*="action=logout"], a[href*="wlsm-logout"], a[href*="logout"], .wlsm-logout-link');
        var logoutUrl = (logoutEl && logoutEl.href) ? logoutEl.href : '';

        var path = (window.location.pathname || '').toLowerCase();
        var search = (window.location.search || '').toLowerCase();
        var isLoginForm = !!document.querySelector('#loginform, form[name="loginform"], input[name="pwd"], .wlsm-login-form');
        var isLoggedIn = !isLoginForm && (
          !!document.getElementById('wpadminbar') ||
          !!document.getElementById('adminmenu') ||
          logoutUrl.length > 0 ||
          items.length > 0 ||
          (document.body && document.body.classList.contains('logged-in'))
        );

        var isDashboardHome =
          ((path.endsWith('/wp-admin/') || path.endsWith('/wp-admin') || path.endsWith('/wp-admin/index.php')) && search === '') ||
          (document.body && document.body.classList.contains('index-php') && search === '');

        return JSON.stringify({
          items: items,
          userName: userName,
          userPhoto: userPhoto,
          logoutUrl: logoutUrl,
          isLoggedIn: isLoggedIn,
          isDashboardHome: isDashboardHome
        });
      } catch(err) {
        return '';
      }
    })();
"""
