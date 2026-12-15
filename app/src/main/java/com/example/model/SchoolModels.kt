package com.example.model

enum class AppLanguage {
    ENGLISH,
    HINDI
}

enum class PortalTab(val routeId: String) {
    HOME("home"),
    WEBSITE_DESKTOP("website_desktop"),
    STUDENT_LOGIN("student_login")
}

enum class LoginRole {
    STUDENT,
    STAFF,
    ADMIN
}

data class LoginSubmissionRequest(
    val requestId: Int,
    val username: String,
    val password: String,
    val rememberMe: Boolean,
    val role: LoginRole
)

enum class NoticeCategory(val label: String, val labelHi: String) {
    ALL("All", "सभी"),
    WEBLIZAR("Weblizar SM", "वेब्लाइज़र SM"),
    EXAM("Exam", "परीक्षा"),
    HOLIDAY("Holiday", "अवकाश"),
    GENERAL("General", "सामान्य")
}

enum class NoticeSource {
    WEBLIZAR_SM,
    WP_CATEGORY_POST,
    INSTITUTIONAL
}

data class PortalMenuSubItem(
    val title: String,
    val url: String
)

data class PortalMenuCardItem(
    val id: String,
    val title: String,
    val url: String,
    val iconKey: String,
    val subItems: List<PortalMenuSubItem> = emptyList()
)

data class SchoolNotice(
    val id: String,
    val title: String,
    val summary: String,
    val fullBody: String,
    val titleHi: String = title,
    val summaryHi: String = summary,
    val fullBodyHi: String = fullBody,
    val dayOfMonth: String,
    val monthShort: String,
    val fullDate: String,
    val category: NoticeCategory,
    val categoryDisplayName: String = category.label,
    val source: NoticeSource = NoticeSource.INSTITUTIONAL,
    val isPinned: Boolean = false,
    val isUnread: Boolean = true,
    val portalUrl: String = SchoolPortalUrls.OFFICIAL_WEBSITE
) {
    fun localizedTitle(language: AppLanguage): String =
        if (language == AppLanguage.HINDI && titleHi.isNotBlank()) titleHi else title

    fun localizedSummary(language: AppLanguage): String =
        if (language == AppLanguage.HINDI && summaryHi.isNotBlank()) summaryHi else summary

    fun localizedBody(language: AppLanguage): String =
        if (language == AppLanguage.HINDI && fullBodyHi.isNotBlank()) fullBodyHi else fullBody
}

object SchoolPortalUrls {
    const val OFFICIAL_WEBSITE = "https://abvm.42web.io/"
    const val LOGIN_PORTAL = "https://abvm.42web.io/login/"
    const val WP_POSTS_API = "https://abvm.42web.io/wp-json/wp/v2/posts?_embed&per_page=25"
    const val WP_CATEGORIES_API = "https://abvm.42web.io/wp-json/wp/v2/categories?per_page=50"
    const val WP_PAGES_API = "https://abvm.42web.io/wp-json/wp/v2/pages?per_page=20"
    const val ALLOWED_HOST = "abvm.42web.io"
    const val WHATSAPP_PHONE_LOCAL = "9926517606"
    const val WHATSAPP_PHONE_E164 = "919926517606"
    const val WHATSAPP_BASE_URL = "https://wa.me/919926517606"
    const val SCHOOL_EMAIL = "admin@abvm.42web.io"
    const val DEFAULT_SCHOOL_LAT = 26.4964
    const val DEFAULT_SCHOOL_LNG = 78.6136
    const val MAPS_QUERY =
        "geo:26.4964,78.6136?q=Amar+Bhartiya+Vidhya+Mandir+Higher+Secondary+School+Kheriya+Mehgaon+Bhind+Madhya+Pradesh"
    const val DESKTOP_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
}
