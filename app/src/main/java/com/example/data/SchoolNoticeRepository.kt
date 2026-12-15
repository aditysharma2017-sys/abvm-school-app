package com.example.data

import androidx.core.text.HtmlCompat
import com.example.model.NoticeCategory
import com.example.model.NoticeSource
import com.example.model.SchoolNotice
import com.example.model.SchoolPortalUrls
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

data class NoticeSyncResult(
    val notices: List<SchoolNotice>,
    val categoryNames: List<String>,
    val isLiveFromWordPress: Boolean,
    val lastSyncedLabel: String,
    val aboutParagraphs: List<String> = emptyList(),
    val mapLatitude: Double? = null,
    val mapLongitude: Double? = null
)

class SchoolNoticeRepository {

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    @Volatile
    private var cachedHostCookie: String = ""

    /**
     * Fetches ONLY real, live notices from Amar Bhartiya Vidhya Mandir's official website:
     * 1) School Management by Weblizar (wlsm) noticeboard
     * 2) All WordPress category posts (/wp-json/wp/v2/posts + /wp-json/wp/v2/categories)
     * Runs purely over OkHttp without initializing Chromium WebView on app startup.
     * Automatically solves InfinityFree/42web.io AES __test cookie verification if presented.
     */
    suspend fun fetchLiveNoticesOnly(): NoticeSyncResult = withContext(Dispatchers.IO) {
        val syncedTime = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(System.currentTimeMillis())

        // 1. Fetch homepage HTML first (and resolve 42web.io __test cookie if required)
        val homeHtml = fetchHtmlResolvingHostCookie(SchoolPortalUrls.OFFICIAL_WEBSITE)
        val cookieHeader = cachedHostCookie

        val liveNotices = mutableListOf<SchoolNotice>()
        val discoveredCategories = linkedSetOf<String>()

        // 2. Parse Weblizar School Management noticeboard items from live homepage HTML
        if (homeHtml.isNotBlank()) {
            val wlsmNotices = parseWeblizarNoticesFromHtml(homeHtml)
            if (wlsmNotices.isNotEmpty()) {
                liveNotices.addAll(wlsmNotices)
                discoveredCategories.add("Weblizar SM")
            }
        }

        // 3. Fetch all WordPress categories via WP REST API
        val categoryIdToName = fetchWordPressCategories(cookieHeader)
        discoveredCategories.addAll(categoryIdToName.values)

        // 4. Fetch all WordPress category posts via WP REST API
        val wpPosts = fetchWordPressPosts(cookieHeader, categoryIdToName)
        if (wpPosts.isNotEmpty()) {
            liveNotices.addAll(wpPosts)
            wpPosts.forEach { discoveredCategories.add(it.categoryDisplayName) }
        } else if (homeHtml.isNotBlank()) {
            // Backup: parse rendered WordPress article posts from homepage HTML if REST API is disabled
            val htmlPosts = parseWordPressArticlesFromHtml(homeHtml)
            if (htmlPosts.isNotEmpty()) {
                liveNotices.addAll(htmlPosts)
                htmlPosts.forEach { discoveredCategories.add(it.categoryDisplayName) }
            }
        }

        // 5. Fetch live About section content directly from abvm.42web.io (WP Pages API -> /about-us/ -> homepage HTML)
        val aboutParagraphs = fetchWebsiteAboutParagraphs(cookieHeader, homeHtml)

        // 6. Extract embedded school map coordinates from website HTML if available
        val coords = extractMapCoordinatesFromHtml(homeHtml)

        val deduplicated = liveNotices.distinctBy { it.title.lowercase(Locale.US) }
        NoticeSyncResult(
            notices = deduplicated,
            categoryNames = buildCategoryList(discoveredCategories),
            isLiveFromWordPress = deduplicated.isNotEmpty(),
            lastSyncedLabel = syncedTime,
            aboutParagraphs = aboutParagraphs,
            mapLatitude = coords?.first,
            mapLongitude = coords?.second
        )
    }

    /**
     * Parses live JSON collected when the user opens https://abvm.42web.io/ in the native WebView.
     */
    fun parseWebViewSyncPayload(rawJson: String): NoticeSyncResult? {
        val syncedTime = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(System.currentTimeMillis())
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty() || trimmed == "null" || trimmed == "\"\"") return null

        val unwrapped = if (trimmed.startsWith("\"") && trimmed.endsWith("\"")) {
            runCatching { JSONObject("{\"v\":$trimmed}").getString("v") }.getOrElse { trimmed }
        } else {
            trimmed
        }

        val root = runCatching { JSONObject(unwrapped) }.getOrNull() ?: return null
        val combined = mutableListOf<SchoolNotice>()
        val categories = linkedSetOf<String>()

        val wlsmArray = root.optJSONArray("wlsmNotices")
        if (wlsmArray != null) {
            for (i in 0 until wlsmArray.length()) {
                val item = wlsmArray.optJSONObject(i) ?: continue
                val title = item.optString("title").trim()
                if (title.length < 3) continue
                val dateText = item.optString("date").trim()
                val href = item.optString("url").trim().ifBlank { SchoolPortalUrls.OFFICIAL_WEBSITE }
                val (day, month, fullDate) = parseFlexibleDate(dateText)

                combined.add(
                    SchoolNotice(
                        id = "wlsm_live_${i}_${title.hashCode()}",
                        title = title,
                        summary = if (dateText.isNotBlank()) "Noticeboard • $dateText" else "School Noticeboard • Weblizar SM",
                        fullBody = title,
                        titleHi = title,
                        summaryHi = if (dateText.isNotBlank()) "सूचना पट्ट • $dateText" else "स्कूल सूचना पट्ट • वेब्लाइज़र SM",
                        fullBodyHi = title,
                        dayOfMonth = day,
                        monthShort = month,
                        fullDate = fullDate,
                        category = NoticeCategory.WEBLIZAR,
                        categoryDisplayName = "Weblizar SM",
                        source = NoticeSource.WEBLIZAR_SM,
                        isPinned = i == 0,
                        isUnread = i < 3,
                        portalUrl = href
                    )
                )
                categories.add("Weblizar SM")
            }
        }

        val catMap = mutableMapOf<Int, String>()
        val catsArray = root.optJSONArray("categories")
        if (catsArray != null) {
            for (i in 0 until catsArray.length()) {
                val c = catsArray.optJSONObject(i) ?: continue
                val id = c.optInt("id", -1)
                val name = stripHtml(c.optString("name"))
                if (id > 0 && name.isNotBlank()) {
                    catMap[id] = name
                    categories.add(name)
                }
            }
        }

        val postsArray = root.optJSONArray("posts")
        if (postsArray != null && postsArray.length() > 0) {
            val parsedPosts = parseWordPressPostsArray(postsArray, catMap)
            combined.addAll(parsedPosts)
            parsedPosts.forEach { categories.add(it.categoryDisplayName) }
        }

        val domPostsArray = root.optJSONArray("domPosts")
        if ((postsArray == null || postsArray.length() == 0) && domPostsArray != null) {
            for (i in 0 until domPostsArray.length()) {
                val item = domPostsArray.optJSONObject(i) ?: continue
                val title = item.optString("title").trim()
                if (title.length < 4) continue
                val summary = item.optString("excerpt").trim().ifBlank { title }
                val dateText = item.optString("date").trim()
                val href = item.optString("url").trim().ifBlank { SchoolPortalUrls.OFFICIAL_WEBSITE }
                val catName = item.optString("category").trim().ifBlank { "General" }
                val (day, month, fullDate) = parseFlexibleDate(dateText)
                val semanticCat = inferCategory("$catName $title $summary")

                combined.add(
                    SchoolNotice(
                        id = "wp_dom_${i}_${title.hashCode()}",
                        title = title,
                        summary = summary,
                        fullBody = summary,
                        titleHi = title,
                        summaryHi = summary,
                        fullBodyHi = summary,
                        dayOfMonth = day,
                        monthShort = month,
                        fullDate = fullDate,
                        category = semanticCat,
                        categoryDisplayName = catName,
                        source = NoticeSource.WP_CATEGORY_POST,
                        isPinned = false,
                        isUnread = i < 2,
                        portalUrl = href
                    )
                )
                categories.add(catName)
            }
        }

        val aboutParagraphs = mutableListOf<String>()
        val aboutArr = root.optJSONArray("aboutParagraphs")
        if (aboutArr != null) {
            for (i in 0 until aboutArr.length()) {
                val p = stripHtml(aboutArr.optString(i))
                if (p.length >= 20) aboutParagraphs.add(p)
            }
        }
        val latVal = root.optDouble("mapLat", Double.NaN).takeIf { !it.isNaN() }
        val lngVal = root.optDouble("mapLng", Double.NaN).takeIf { !it.isNaN() }

        val deduplicated = combined.distinctBy { it.title.lowercase(Locale.US) }
        return NoticeSyncResult(
            notices = deduplicated,
            categoryNames = buildCategoryList(categories),
            isLiveFromWordPress = true,
            lastSyncedLabel = syncedTime,
            aboutParagraphs = aboutParagraphs.distinct().take(6),
            mapLatitude = latVal,
            mapLongitude = lngVal
        )
    }

    private fun fetchHtmlResolvingHostCookie(url: String): String {
        val firstHtml = executeGet(url, cachedHostCookie, acceptJson = false) ?: return ""
        if (firstHtml.contains("toNumbers(", ignoreCase = true) && firstHtml.contains("slowAES", ignoreCase = true)) {
            val solvedCookie = solveInfinityFreeTestCookie(firstHtml)
            if (solvedCookie.isNotBlank()) {
                cachedHostCookie = solvedCookie
                return executeGet("$url?i=1", cachedHostCookie, acceptJson = false).orEmpty()
            }
        }
        return firstHtml
    }

    /**
     * Solves InfinityFree / 42web.io's AES-128-CBC __test verification cookie in pure Kotlin
     * without needing to spin up a background Chromium WebView.
     */
    private fun solveInfinityFreeTestCookie(html: String): String {
        return runCatching {
            val pattern = Pattern.compile("toNumbers\\(\"([0-9a-fA-F]{32})\"\\)")
            val matcher = pattern.matcher(html)
            val hexBlocks = mutableListOf<String>()
            while (matcher.find() && hexBlocks.size < 3) {
                matcher.group(1)?.let { hexBlocks.add(it) }
            }
            if (hexBlocks.size < 3) return ""

            val keyBytes = hexToBytes(hexBlocks[0])
            val ivBytes = hexToBytes(hexBlocks[1])
            val cipherBytes = hexToBytes(hexBlocks[2])

            val cipher = Cipher.getInstance("AES/CBC/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), IvParameterSpec(ivBytes))
            val decrypted = cipher.doFinal(cipherBytes)
            "__test=${bytesToHex(decrypted)}"
        }.getOrDefault("")
    }

    private fun hexToBytes(hex: String): ByteArray {
        val len = hex.length
        val data = ByteArray(len / 2)
        var i = 0
        while (i < len) {
            data[i / 2] = ((Character.digit(hex[i], 16) shl 4) + Character.digit(hex[i + 1], 16)).toByte()
            i += 2
        }
        return data
    }

    private fun bytesToHex(bytes: ByteArray): String {
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            sb.append(String.format(Locale.US, "%02x", b))
        }
        return sb.toString()
    }

    private fun executeGet(url: String, cookieHeader: String, acceptJson: Boolean): String? {
        return runCatching {
            val req = buildRequest(url, cookieHeader, acceptJson)
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        }.getOrNull()
    }

    private fun fetchWordPressCategories(cookieHeader: String): Map<Int, String> {
        val result = mutableMapOf<Int, String>()
        val body = executeGet(SchoolPortalUrls.WP_CATEGORIES_API, cookieHeader, acceptJson = true)?.trim()
        if (!body.isNullOrBlank() && body.startsWith("[")) {
            runCatching {
                val arr = JSONArray(body)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optInt("id", -1)
                    val name = stripHtml(obj.optString("name"))
                    if (id > 0 && name.isNotBlank()) {
                        result[id] = name
                    }
                }
            }
        }
        return result
    }

    private fun fetchWordPressPosts(
        cookieHeader: String,
        categoryIdToName: Map<Int, String>
    ): List<SchoolNotice> {
        val body = executeGet(SchoolPortalUrls.WP_POSTS_API, cookieHeader, acceptJson = true)?.trim()
        if (body.isNullOrBlank() || !body.startsWith("[")) return emptyList()
        return runCatching {
            parseWordPressPostsArray(JSONArray(body), categoryIdToName)
        }.getOrDefault(emptyList())
    }

    private fun fetchWebsiteAboutParagraphs(
        cookieHeader: String,
        homeHtml: String
    ): List<String> {
        // 1. Try WordPress Pages REST API for an About page
        val pagesBody = executeGet(SchoolPortalUrls.WP_PAGES_API, cookieHeader, acceptJson = true)?.trim()
        if (!pagesBody.isNullOrBlank() && pagesBody.startsWith("[")) {
            val fromApi = runCatching {
                val arr = JSONArray(pagesBody)
                for (i in 0 until arr.length()) {
                    val page = arr.optJSONObject(i) ?: continue
                    val slug = page.optString("slug").lowercase(Locale.US)
                    val title = stripHtml(page.optJSONObject("title")?.optString("rendered").orEmpty())
                        .lowercase(Locale.US)
                    if (slug.contains("about") || title.contains("about")) {
                        val contentHtml = page.optJSONObject("content")?.optString("rendered").orEmpty()
                        val paras = extractParagraphsFromHtml(contentHtml)
                        if (paras.isNotEmpty()) return@runCatching paras
                    }
                }
                emptyList<String>()
            }.getOrDefault(emptyList())
            if (fromApi.isNotEmpty()) return fromApi.take(5)
        }

        // 2. Try extracting About section directly from homepage HTML
        if (homeHtml.isNotBlank()) {
            val fromHome = extractAboutSectionFromHtml(homeHtml)
            if (fromHome.isNotEmpty()) return fromHome.take(5)
        }

        // 3. Try direct /about-us/ or /about/ page HTML
        for (path in listOf("about-us/", "about/")) {
            val pageHtml = executeGet(SchoolPortalUrls.OFFICIAL_WEBSITE + path, cookieHeader, acceptJson = false)
            if (!pageHtml.isNullOrBlank()) {
                val fromPage = extractAboutSectionFromHtml(pageHtml)
                    .ifEmpty { extractParagraphsFromHtml(pageHtml) }
                if (fromPage.isNotEmpty()) return fromPage.take(5)
            }
        }
        return emptyList()
    }

    private fun extractAboutSectionFromHtml(html: String): List<String> {
        val sectionPattern = Pattern.compile(
            "<(?:section|div)[^>]*(?:id|class)=[\"'][^\"']*about[^\"']*[\"'][^>]*>(.*?)</(?:section|div)>",
            Pattern.CASE_INSENSITIVE or Pattern.DOTALL
        )
        val matcher = sectionPattern.matcher(html)
        while (matcher.find()) {
            val paras = extractParagraphsFromHtml(matcher.group(1).orEmpty())
            if (paras.isNotEmpty()) return paras
        }
        return emptyList()
    }

    private fun extractParagraphsFromHtml(html: String): List<String> {
        val cleaned = html
            .replace(Regex("<script[^>]*>.*?</script>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "")
            .replace(Regex("<style[^>]*>.*?</style>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "")
        val pPattern = Pattern.compile("<p[^>]*>(.*?)</p>", Pattern.CASE_INSENSITIVE or Pattern.DOTALL)
        val matcher = pPattern.matcher(cleaned)
        val results = mutableListOf<String>()
        while (matcher.find()) {
            val text = stripHtml(matcher.group(1).orEmpty())
            if (text.length >= 25 &&
                !text.contains("copyright", ignoreCase = true) &&
                !text.contains("powered by", ignoreCase = true) &&
                !text.contains("cookie", ignoreCase = true)
            ) {
                results.add(text)
            }
        }
        return results.distinct()
    }

    private fun extractMapCoordinatesFromHtml(html: String): Pair<Double, Double>? {
        if (html.isBlank()) return null
        // Match Google Maps embed pb=!...!2dLNG!3dLAT
        val pbPattern = Pattern.compile("!2d(-?\\d+\\.\\d+)!3d(-?\\d+\\.\\d+)")
        val pbMatcher = pbPattern.matcher(html)
        if (pbMatcher.find()) {
            val lng = pbMatcher.group(1)?.toDoubleOrNull()
            val lat = pbMatcher.group(2)?.toDoubleOrNull()
            if (lat != null && lng != null && lat in 20.0..32.0 && lng in 70.0..86.0) {
                return lat to lng
            }
        }
        // Match @LAT,LNG or q=LAT,LNG
        val atPattern = Pattern.compile("(?:@|q=)(-?\\d+\\.\\d+),(-?\\d+\\.\\d+)")
        val atMatcher = atPattern.matcher(html)
        if (atMatcher.find()) {
            val lat = atMatcher.group(1)?.toDoubleOrNull()
            val lng = atMatcher.group(2)?.toDoubleOrNull()
            if (lat != null && lng != null && lat in 20.0..32.0 && lng in 70.0..86.0) {
                return lat to lng
            }
        }
        return null
    }

    private fun parseWeblizarNoticesFromHtml(html: String): List<SchoolNotice> {
        val notices = mutableListOf<SchoolNotice>()
        val patterns = listOf(
            Pattern.compile(
                "<a[^>]*class=[\"'][^\"']*wlsm-notice[^\"']*[\"'][^>]*href=[\"']([^\"']*)[\"'][^>]*>(.*?)</a>",
                Pattern.CASE_INSENSITIVE or Pattern.DOTALL
            ),
            Pattern.compile(
                "<li[^>]*class=[\"'][^\"']*wlsm-notice[^\"']*[\"'][^>]*>(.*?)</li>",
                Pattern.CASE_INSENSITIVE or Pattern.DOTALL
            )
        )

        var idx = 0
        for (pattern in patterns) {
            val matcher = pattern.matcher(html)
            while (matcher.find() && idx < 25) {
                val href: String
                val rawText: String
                if (matcher.groupCount() >= 2) {
                    href = matcher.group(1).orEmpty().ifBlank { SchoolPortalUrls.OFFICIAL_WEBSITE }
                    rawText = matcher.group(2).orEmpty()
                } else {
                    val innerHtml = matcher.group(1).orEmpty()
                    val hrefMatch = Pattern.compile("href=[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE)
                        .matcher(innerHtml)
                    href = if (hrefMatch.find()) hrefMatch.group(1).orEmpty() else SchoolPortalUrls.OFFICIAL_WEBSITE
                    rawText = innerHtml
                }
                val title = stripHtml(rawText)
                if (title.length >= 4) {
                    notices.add(
                        SchoolNotice(
                            id = "wlsm_html_${idx}_${title.hashCode()}",
                            title = title,
                            summary = "School Noticeboard • Weblizar SM",
                            fullBody = title,
                            titleHi = title,
                            summaryHi = "स्कूल सूचना पट्ट • वेब्लाइज़र SM",
                            fullBodyHi = title,
                            dayOfMonth = "SM",
                            monthShort = "LIVE",
                            fullDate = "Weblizar Noticeboard",
                            category = NoticeCategory.WEBLIZAR,
                            categoryDisplayName = "Weblizar SM",
                            source = NoticeSource.WEBLIZAR_SM,
                            isPinned = idx == 0,
                            isUnread = idx < 3,
                            portalUrl = if (href.startsWith("http")) href else SchoolPortalUrls.OFFICIAL_WEBSITE
                        )
                    )
                    idx++
                }
            }
        }
        return notices
    }

    private fun parseWordPressArticlesFromHtml(html: String): List<SchoolNotice> {
        val notices = mutableListOf<SchoolNotice>()
        val titlePattern = Pattern.compile(
            "<h[1-3][^>]*class=[\"'][^\"']*(?:entry-title|post-title)[^\"']*[\"'][^>]*>\\s*<a[^>]*href=[\"']([^\"']+)[\"'][^>]*>(.*?)</a>",
            Pattern.CASE_INSENSITIVE or Pattern.DOTALL
        )
        val matcher = titlePattern.matcher(html)
        var idx = 0
        while (matcher.find() && idx < 20) {
            val href = matcher.group(1).orEmpty().ifBlank { SchoolPortalUrls.OFFICIAL_WEBSITE }
            val title = stripHtml(matcher.group(2).orEmpty())
            if (title.length >= 4) {
                val semantic = inferCategory(title)
                notices.add(
                    SchoolNotice(
                        id = "wp_html_${idx}_${title.hashCode()}",
                        title = title,
                        summary = "Published on abvm.42web.io",
                        fullBody = title,
                        titleHi = title,
                        summaryHi = "abvm.42web.io पर प्रकाशित",
                        fullBodyHi = title,
                        dayOfMonth = "WP",
                        monthShort = "POST",
                        fullDate = "Website Post",
                        category = semantic,
                        categoryDisplayName = semantic.label,
                        source = NoticeSource.WP_CATEGORY_POST,
                        isPinned = false,
                        isUnread = idx < 2,
                        portalUrl = if (href.startsWith("http")) href else SchoolPortalUrls.OFFICIAL_WEBSITE
                    )
                )
                idx++
            }
        }
        return notices
    }

    private fun parseWordPressPostsArray(
        array: JSONArray,
        categoryIdToName: Map<Int, String>
    ): List<SchoolNotice> {
        val inputFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
        val dayFormat = SimpleDateFormat("dd", Locale.US)
        val monthFormat = SimpleDateFormat("MMM", Locale.US)
        val fullFormat = SimpleDateFormat("dd MMM yyyy", Locale.US)

        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.optString("id", "wp_$i")
                val rawTitle = obj.optJSONObject("title")?.optString("rendered")
                    ?: obj.optString("title")
                val rawExcerpt = obj.optJSONObject("excerpt")?.optString("rendered")
                    ?: obj.optString("excerpt")
                val rawContent = obj.optJSONObject("content")?.optString("rendered")
                    ?: obj.optString("content")
                val link = obj.optString("link", SchoolPortalUrls.OFFICIAL_WEBSITE)
                val dateStr = obj.optString("date", "")

                val cleanTitle = stripHtml(rawTitle).ifBlank { continue }
                val cleanSummary = stripHtml(rawExcerpt).ifBlank { stripHtml(rawContent).take(160) }
                val cleanBody = stripHtml(rawContent).ifBlank { cleanSummary }

                val parsedDate = runCatching { inputFormat.parse(dateStr) }.getOrNull()
                val day = parsedDate?.let { dayFormat.format(it) } ?: "--"
                val month = parsedDate?.let { monthFormat.format(it).uppercase(Locale.US) } ?: "POST"
                val fullDate = parsedDate?.let { fullFormat.format(it) } ?: "Latest Post"

                val wpCategoryName = resolveWordPressCategoryName(obj, categoryIdToName)
                val semanticCategory = inferCategory("$wpCategoryName $cleanTitle $cleanSummary")

                add(
                    SchoolNotice(
                        id = "wp_$id",
                        title = cleanTitle,
                        summary = cleanSummary,
                        fullBody = cleanBody,
                        titleHi = cleanTitle,
                        summaryHi = cleanSummary,
                        fullBodyHi = cleanBody,
                        dayOfMonth = day,
                        monthShort = month,
                        fullDate = fullDate,
                        category = semanticCategory,
                        categoryDisplayName = wpCategoryName.ifBlank { semanticCategory.label },
                        source = NoticeSource.WP_CATEGORY_POST,
                        isPinned = i == 0,
                        isUnread = i < 3,
                        portalUrl = link.ifBlank { SchoolPortalUrls.OFFICIAL_WEBSITE }
                    )
                )
            }
        }
    }

    private fun resolveWordPressCategoryName(
        postObj: JSONObject,
        categoryIdToName: Map<Int, String>
    ): String {
        val embedded = postObj.optJSONObject("_embedded")
        val termsOuter = embedded?.optJSONArray("wp:term")
        if (termsOuter != null && termsOuter.length() > 0) {
            val catArray = termsOuter.optJSONArray(0)
            if (catArray != null && catArray.length() > 0) {
                val firstName = stripHtml(catArray.optJSONObject(0)?.optString("name").orEmpty())
                if (firstName.isNotBlank()) return firstName
            }
        }
        val catIds = postObj.optJSONArray("categories")
        if (catIds != null) {
            for (i in 0 until catIds.length()) {
                val mapped = categoryIdToName[catIds.optInt(i)]
                if (!mapped.isNullOrBlank()) return mapped
            }
        }
        val directCat = postObj.optString("categoryName").trim()
        if (directCat.isNotBlank()) return directCat
        return ""
    }

    private fun parseFlexibleDate(dateText: String): Triple<String, String, String> {
        if (dateText.isBlank()) return Triple("SM", "NEW", "School Noticeboard")
        val patterns = listOf("dd-MM-yyyy", "dd/MM/yyyy", "yyyy-MM-dd", "MMM dd, yyyy", "dd MMM yyyy", "MMMM dd, yyyy")
        val dayFormat = SimpleDateFormat("dd", Locale.US)
        val monthFormat = SimpleDateFormat("MMM", Locale.US)
        val fullFormat = SimpleDateFormat("dd MMM yyyy", Locale.US)
        for (pattern in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).parse(dateText)
            }.getOrNull()
            if (parsed != null) {
                return Triple(
                    dayFormat.format(parsed),
                    monthFormat.format(parsed).uppercase(Locale.US),
                    fullFormat.format(parsed)
                )
            }
        }
        return Triple("SM", "NEW", dateText)
    }

    private fun buildRequest(url: String, cookieHeader: String, acceptJson: Boolean): Request {
        return Request.Builder()
            .url(url)
            .header("Accept", if (acceptJson) "application/json" else "text/html")
            .header(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
            )
            .apply {
                if (cookieHeader.isNotBlank()) {
                    header("Cookie", cookieHeader)
                }
            }
            .build()
    }

    private fun buildCategoryList(discovered: Collection<String>): List<String> {
        val list = linkedSetOf("All")
        discovered.filter { it.isNotBlank() && !it.equals("All", ignoreCase = true) }
            .forEach { list.add(it) }
        return list.toList()
    }

    private fun stripHtml(html: String): String {
        return HtmlCompat.fromHtml(html, HtmlCompat.FROM_HTML_MODE_LEGACY)
            .toString()
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun inferCategory(text: String): NoticeCategory {
        val lower = text.lowercase(Locale.US)
        return when {
            listOf("wlsm", "weblizar", "noticeboard").any { lower.contains(it) } -> NoticeCategory.WEBLIZAR
            listOf("exam", "admit", "result", "timetable", "board", "test", "practical", "marksheet")
                .any { lower.contains(it) } -> NoticeCategory.EXAM
            listOf("holiday", "vacation", "closed", "festival", "jayanti", "diwali", "holi", "break")
                .any { lower.contains(it) } -> NoticeCategory.HOLIDAY
            else -> NoticeCategory.GENERAL
        }
    }

    companion object {
        const val START_ASYNC_EXTRACTION_JS: String = """
            (function() {
              try {
                if (document.documentElement.innerHTML.indexOf('aes.js') !== -1 && !document.querySelector('body *')) {
                  window.__abvmSyncStatus = 'challenge';
                  return 'challenge';
                }
                window.__abvmSyncStatus = 'loading';
                window.__abvmSyncJson = '';

                var wlsmNotices = [];
                var seen = {};
                var selectors = [
                  '.wlsm-noticeboard-list li',
                  '.wlsm-notice-link',
                  '.wlsm-st-recent-notices li',
                  '.wlsm-notice-title',
                  '.wlsm-noticeboard li',
                  '[class*="wlsm-notice"] a',
                  '.wlsm-marquee a',
                  'marquee a'
                ];
                selectors.forEach(function(sel) {
                  document.querySelectorAll(sel).forEach(function(el) {
                    var linkEl = el.tagName === 'A' ? el : el.querySelector('a');
                    var rawText = (el.innerText || el.textContent || '').replace(/\s+/g, ' ').trim();
                    if (rawText.length >= 4 && !seen[rawText.toLowerCase()]) {
                      seen[rawText.toLowerCase()] = true;
                      var dateEl = el.querySelector('.wlsm-notice-date, .wlsm-font-small, time, small');
                      wlsmNotices.push({
                        title: rawText.substring(0, 220),
                        date: dateEl ? (dateEl.innerText || '').trim() : '',
                        url: (linkEl && linkEl.href) ? linkEl.href : window.location.href
                      });
                    }
                  });
                });

                var domPosts = [];
                var seenPosts = {};
                document.querySelectorAll('article, .post, .type-post').forEach(function(art) {
                  var titleLink = art.querySelector('h1 a, h2 a, h3 a, .entry-title a, .post-title a');
                  if (!titleLink) return;
                  var t = (titleLink.innerText || titleLink.textContent || '').replace(/\s+/g, ' ').trim();
                  if (t.length >= 4 && !seenPosts[t.toLowerCase()]) {
                    seenPosts[t.toLowerCase()] = true;
                    var exEl = art.querySelector('.entry-summary, .entry-content p, .post-excerpt, p');
                    var dtEl = art.querySelector('time, .entry-date, .posted-on');
                    var catEl = art.querySelector('.cat-links a, .category a, [rel="category tag"]');
                    domPosts.push({
                      title: t,
                      excerpt: exEl ? (exEl.innerText || '').replace(/\s+/g, ' ').trim().substring(0, 180) : '',
                      date: dtEl ? (dtEl.innerText || '').trim() : '',
                      category: catEl ? (catEl.innerText || '').trim() : 'General',
                      url: titleLink.href || window.location.href
                    });
                  }
                });

                var aboutParagraphs = [];
                var seenAbout = {};
                var aboutContainers = document.querySelectorAll('[id*="about" i], [class*="about" i]');
                aboutContainers.forEach(function(sec) {
                  sec.querySelectorAll('p').forEach(function(p) {
                    var txt = (p.innerText || p.textContent || '').replace(/\s+/g, ' ').trim();
                    if (txt.length >= 25 && !seenAbout[txt.toLowerCase()]) {
                      seenAbout[txt.toLowerCase()] = true;
                      aboutParagraphs.push(txt);
                    }
                  });
                });

                var mapLat = null;
                var mapLng = null;
                var iframes = document.querySelectorAll('iframe[src*="maps"]');
                for (var fi = 0; fi < iframes.length; fi++) {
                  var src = iframes[fi].getAttribute('src') || '';
                  var pbM = src.match(/!2d(-?\d+\.\d+)!3d(-?\d+\.\d+)/);
                  if (pbM) { mapLng = parseFloat(pbM[1]); mapLat = parseFloat(pbM[2]); break; }
                  var qM = src.match(/(?:@|q=)(-?\d+\.\d+),(-?\d+\.\d+)/);
                  if (qM) { mapLat = parseFloat(qM[1]); mapLng = parseFloat(qM[2]); break; }
                }

                Promise.all([
                  fetch('/wp-json/wp/v2/categories?per_page=50', { credentials: 'same-origin' })
                    .then(function(r) { return r.ok ? r.json() : []; })
                    .catch(function() { return []; }),
                  fetch('/wp-json/wp/v2/posts?_embed&per_page=30', { credentials: 'same-origin' })
                    .then(function(r) { return r.ok ? r.json() : []; })
                    .catch(function() { return []; }),
                  fetch('/wp-json/wp/v2/pages?per_page=20', { credentials: 'same-origin' })
                    .then(function(r) { return r.ok ? r.json() : []; })
                    .catch(function() { return []; })
                ]).then(function(results) {
                  var cats = Array.isArray(results[0]) ? results[0] : [];
                  var posts = Array.isArray(results[1]) ? results[1] : [];
                  var pages = Array.isArray(results[2]) ? results[2] : [];
                  if (aboutParagraphs.length === 0 && pages.length > 0) {
                    for (var pi = 0; pi < pages.length; pi++) {
                      var pg = pages[pi];
                      var sl = (pg.slug || '').toLowerCase();
                      var tt = ((pg.title && pg.title.rendered) || '').toLowerCase();
                      if (sl.indexOf('about') !== -1 || tt.indexOf('about') !== -1) {
                        var tmp = document.createElement('div');
                        tmp.innerHTML = (pg.content && pg.content.rendered) || '';
                        tmp.querySelectorAll('p').forEach(function(p) {
                          var tx = (p.innerText || p.textContent || '').replace(/\s+/g, ' ').trim();
                          if (tx.length >= 25) aboutParagraphs.push(tx);
                        });
                        if (aboutParagraphs.length > 0) break;
                      }
                    }
                  }
                  window.__abvmSyncJson = JSON.stringify({
                    wlsmNotices: wlsmNotices,
                    categories: cats,
                    posts: posts,
                    domPosts: domPosts,
                    aboutParagraphs: aboutParagraphs.slice(0, 6),
                    mapLat: mapLat,
                    mapLng: mapLng
                  });
                  window.__abvmSyncStatus = 'done';
                }).catch(function() {
                  window.__abvmSyncJson = JSON.stringify({
                    wlsmNotices: wlsmNotices,
                    categories: [],
                    posts: [],
                    domPosts: domPosts,
                    aboutParagraphs: aboutParagraphs.slice(0, 6),
                    mapLat: mapLat,
                    mapLng: mapLng
                  });
                  window.__abvmSyncStatus = 'done';
                });
                return 'started';
              } catch(err) {
                window.__abvmSyncStatus = 'error';
                return 'error';
              }
            })();
        """

        const val READ_ASYNC_EXTRACTION_JS: String = """
            (function() {
              if (window.__abvmSyncStatus === 'done') {
                return window.__abvmSyncJson || '';
              }
              return '';
            })();
        """
    }
}
