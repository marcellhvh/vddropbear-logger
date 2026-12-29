package io.github.marcellhvh.vddropbear.data

enum class ThemeMode(val id: String, val label: String) {
    CYBER_DARK("cyber", "Cyber Dark"),
    MATERIAL_YOU("material", "Material You")
}

enum class MainTab(val label: String) {
    IPS("Source IPs"),
    FEED("Live Feed"),
    LOGINS("Logins")
}

enum class IpFilter(val label: String) {
    ALL("All"),
    LOGINS("Logins"),
    PROBES("Probes"),
    USERS("Users")
}

enum class IpSort(val label: String) {
    ACTIVITY("Top Activity"),
    RECENT("Most Recent")
}

data class IpEntry(
    val score: Long,
    val ip: String,
    val conns: Long,
    val fails: Long,
    val ok: Long,
    val lastSeen: String,
    val users: List<String>,
    val userCount: Int
)

data class GeoInfo(
    val country: String = "",
    val city: String = "",
    val isp: String = "",
    val asn: String = "",
    val rawLabel: String = ""
) {
    fun locationLine(): String {
        val parts = listOf(city, country).filter { it.isNotBlank() }
        return if (parts.isNotEmpty()) parts.joinToString(", ") else rawLabel
    }

    fun detailLine(): String {
        val parts = mutableListOf<String>()
        if (isp.isNotBlank()) parts.add(isp)
        if (asn.isNotBlank()) parts.add("($asn)")
        return parts.joinToString(" ")
    }

    fun searchableText(): String = "$country $city $isp $asn $rawLabel".lowercase()
}

data class AbuseInfo(
    val score: Int,
    val totalReports: Int,
    val distinctUsers: Int,
    val lastReportedAt: String?,
    val isWhitelisted: Boolean,
    val usageType: String,
    val isp: String,
    val domain: String,
    val checkedAt: Long
)

data class AppSettings(
    val cacheEnabled: Boolean = true,
    val persistFastLog: Boolean = false,
    val bgSyncEnabled: Boolean = false,
    val bgSyncInterval: Int = 60,
    val top150Only: Boolean = true,
    val abuseAutoScan: Boolean = false,
    val ispWhitelistEnabled: Boolean = false
)

data class SettingsStatus(
    val settings: AppSettings = AppSettings(),
    val statsCacheBytes: Long = 0L,
    val summaryCacheBytes: Long = 0L,
    val fastLogBytes: Long = 0L,
    val fastCursorLine: Long = 0L,
    val fastCursorEpoch: Long = 0L,
    val syncPid: String = "",
    val abuseConfigured: Boolean = false,
    val abuseKeyLast4: String = "",
    val abuseCachedCount: Int = 0,
    val abuseQuotaToday: Int = 0
)

data class PendingShutdown(
    val targetEpoch: Long,
    val ip: String,
    val user: String,
    val loc: String
)

data class FastPollResult(
    val dropbearRunning: Boolean,
    val watcherRunning: Boolean,
    val ksArmed: Boolean,
    val ksBaseline: Long,
    val ksDelay: Int,
    val pending: PendingShutdown?,
    val cacheOk: Boolean,
    val summaryOk: Boolean,
    val locked: Boolean,
    val cacheEnabled: Boolean,
    val top150Only: Boolean,
    val hasAbuseKey: Boolean,
    val logBytes: Long,
    val authMeta: String,
    val cachedLogSize: Long,
    val feedLines: List<String>,
    val offendingLines: List<String>,
    val bgError: String = ""
)

data class StatsSnapshot(
    val totalConns: Long = 0L,
    val uniqueIps: Long = 0L,
    val totalFails: Long = 0L,
    val totalLogins: Long = 0L,
    val logBytes: Long = 0L,
    val logMtime: Long = 0L,
    val items: List<IpEntry> = emptyList()
)

data class AbuseModalState(
    val ip: String,
    val loading: Boolean = true,
    val reporting: Boolean = false,
    val info: AbuseInfo? = null,
    val noKey: Boolean = false,
    val error: String? = null,
    val notice: String? = null,
    val defaultComment: String = ""
)

data class MainUiState(
    val rootAvailable: Boolean? = null,
    val initialLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isBuildingCache: Boolean = false,
    val buildProgressPct: Int = 0,
    val buildProgressText: String = "",
    val dropbearRunning: Boolean = false,
    val watcherRunning: Boolean = false,
    val autoRefresh: Boolean = true,
    val lastSyncTime: String = "--:--:--",
    val logBytes: Long = 0L,
    val stats: StatsSnapshot = StatsSnapshot(),
    val filteredIps: List<IpEntry> = emptyList(),
    val pagedIps: List<IpEntry> = emptyList(),
    val currentPage: Int = 1,
    val totalPages: Int = 1,
    val geoMap: Map<String, GeoInfo> = emptyMap(),
    val abuseMap: Map<String, AbuseInfo> = emptyMap(),
    val feedLines: List<String> = emptyList(),
    val offendingLines: List<String> = emptyList(),
    val ksArmed: Boolean = false,
    val ksBaseline: Long = 0L,
    val ksDelay: Int = 10,
    val pendingShutdown: PendingShutdown? = null,
    val tab: MainTab = MainTab.IPS,
    val filter: IpFilter = IpFilter.ALL,
    val sort: IpSort = IpSort.ACTIVITY,
    val searchQuery: String = "",
    val showingSettings: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.CYBER_DARK,
    val settings: AppSettings = AppSettings(),
    val settingsStatus: SettingsStatus = SettingsStatus(),
    val ipWhitelist: Set<String> = emptySet(),
    val ispWhitelist: List<String> = emptyList(),
    val blockedIps: Set<String> = emptySet(),
    val showSafetyWarning: Boolean = false,
    val safetySecondsLeft: Int = 10,
    val showArmConfirm: Boolean = false,
    val showClearConfirm: Boolean = false,
    val abuseModal: AbuseModalState? = null,
    val errorMessage: String? = null
)

fun isPrivateIp(ip: String): Boolean {
    val s = canonIp(ip)
    if (s.startsWith("0.") || s.startsWith("10.") || s.startsWith("127.") ||
        s.startsWith("169.254.") || s.startsWith("192.168.")
    ) return true
    if (s.startsWith("172.")) {
        val parts = s.split('.')
        val second = parts.getOrNull(1)?.toIntOrNull() ?: return false
        if (second in 16..31) return true
    }
    if (s.startsWith("100.")) {
        val parts = s.split('.')
        val second = parts.getOrNull(1)?.toIntOrNull() ?: return false
        if (second in 64..127) return true
    }
    val low = s.lowercase()
    return low == "::" || low == "::1" || low == "0:0:0:0:0:0:0:1" ||
        low.startsWith("fc") || low.startsWith("fd") ||
        low.startsWith("fe8") || low.startsWith("fe9") ||
        low.startsWith("fea") || low.startsWith("feb")
}

fun canonIp(raw: String): String {
    val s = raw.trim()
    return if (s.matches(Regex("^::[fF]{4}:\\d{1,3}(\\.\\d{1,3}){3}$"))) s.substring(7) else s
}

fun isValidIp(raw: String): Boolean {
    val ip = canonIp(raw)
    if (ip.length !in 2..45) return false
    return ip.matches(Regex("^[0-9a-fA-F.:]+$")) && (ip.contains('.') || ip.contains(':'))
}

fun sanitizeIspEntry(raw: String): String {
    return raw
        .replace(Regex("[^A-Za-z0-9 .,_()/:+-]"), "")
        .replace(Regex("\\s+"), " ")
        .trim()
        .take(80)
}

fun sanitizeCacheField(raw: String?): String {
    return (raw ?: "")
        .replace(Regex("[|\\r\\n`$\"\\\\']"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
        .take(120)
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = 1024.0
    val mb = kb * 1024.0
    return when {
        bytes >= mb -> String.format("%.1f MB", bytes / mb)
        bytes >= kb -> String.format("%.0f KB", bytes / kb)
        else -> "$bytes B"
    }
}

fun formatCompact(n: Long): String {
    return when {
        n >= 1_000_000 -> String.format("%.1fM", n / 1_000_000.0)
        n >= 10_000 -> String.format("%.1fK", n / 1_000.0)
        else -> "%,d".format(n)
    }
}

fun formatBadgeCount(n: Long): String {
    return when {
        n >= 1_000_000 -> String.format("%.1fM", n / 1_000_000.0)
        n >= 1_000 -> String.format("%.1fK", n / 1_000.0)
        else -> n.toString()
    }
}

const val IPS_PER_PAGE = 20
