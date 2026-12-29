package io.github.marcellhvh.vddropbear.data

import android.content.Context
import android.util.Base64
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

class RootRepository(context: Context) {

    private val prefs = context.getSharedPreferences("vddropbear_prefs", Context.MODE_PRIVATE)
    private val geoSemaphore = Semaphore(2)

    companion object {
        const val AUTH_LOG = "/data/adb/vddropbear-auth.log"
        const val STATS_CACHE = "/data/adb/vddropbear-stats.cache"
        const val SUMMARY_CACHE = "/data/adb/vddropbear-summary.cache"
        const val FAST_LOG = "/data/adb/vddropbear-fast.log"
        const val FAST_CURSOR = "/data/adb/vddropbear-fast.cursor"
        const val SETTINGS_FILE = "/data/adb/vddropbear-settings.conf"
        const val ABUSE_KEY_FILE = "/data/adb/vddropbear-abuseipdb.key"
        const val ABUSE_CACHE_FILE = "/data/adb/vddropbear-abuse.cache"
        const val ABUSE_QUOTA_FILE = "/data/adb/vddropbear-abuse.quota"
        const val ABUSE_LOCK_DIR = "/dev/.vddropbear-abuse.lock"
        const val ABUSE_DAILY_CAP = 800
        const val IP_WHITELIST_FILE = "/data/adb/vddropbear-ip-whitelist.txt"
        const val ISP_WHITELIST_FILE = "/data/adb/vddropbear-isp-whitelist.txt"
        const val BLOCKED_IPS_FILE = "/data/adb/vddropbear-blocked-ips.txt"
        const val GEO_CACHE_FILE = "/data/adb/vddropbear-geo.cache"
        const val ARM_FLAG = "/data/adb/vddropbear-killswitch.armed"
        const val BASELINE_FILE = "/data/adb/vddropbear-last-login-count"
        const val DELAY_FILE = "/data/adb/vddropbear-shutdown-delay"
        const val PENDING_FILE = "/data/adb/vddropbear-shutdown.pending"
        const val SDCARD_OFF_LOG = "/storage/emulated/0/vddropbear-offending-ips.log"
        const val ADB_OFF_LOG = "/data/adb/vddropbear-offending-ips.log"
        const val DBG_LOG = "/data/adb/vddropbear-logger.debug"
        const val WATCHER_PID_FILE = "/dev/.vddropbear-logger.pid"
        const val SYNC_PID_FILE = "/dev/.vddropbear-sync.pid"
        const val LOCK_DIR = "/dev/.vddropbear-agg.lock"
        const val PROG_FILE = "/data/adb/vddropbear-agg.progress"
        const val BG_ERR_FILE = "/data/adb/vddropbear-agg.bgerr"
        const val AGG_SCRIPT = "/data/adb/modules/vddropbear-logger/aggregate.sh"
        const val SYNC_SCRIPT = "/data/adb/modules/vddropbear-logger/sync-cache.sh"
        const val LARGE_DELTA_BYTES = 524_288L

        private const val PREF_THEME = "theme_mode"
        private const val PREF_WARN_ACK = "ks_warning_ack_v1"
        private const val PREF_GEO_JSON = "geo_cache_v1"
    }

    fun getThemeMode(): ThemeMode {
        val id = prefs.getString(PREF_THEME, ThemeMode.CYBER_DARK.id)
        return ThemeMode.entries.firstOrNull { it.id == id } ?: ThemeMode.CYBER_DARK
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(PREF_THEME, mode.id).apply()
    }

    fun isWarningAcked(): Boolean = prefs.getBoolean(PREF_WARN_ACK, false)

    fun setWarningAcked() {
        prefs.edit().putBoolean(PREF_WARN_ACK, true).apply()
    }

    fun loadLocalGeoCache(): Map<String, GeoInfo> {
        val raw = prefs.getString(PREF_GEO_JSON, null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val map = HashMap<String, GeoInfo>(obj.length())
            val keys = obj.keys()
            while (keys.hasNext()) {
                val ip = keys.next()
                val g = obj.optJSONObject(ip) ?: continue
                map[ip] = GeoInfo(
                    country = g.optString("c"),
                    city = g.optString("ci"),
                    isp = g.optString("i"),
                    asn = g.optString("a"),
                    rawLabel = g.optString("r")
                )
            }
            map
        }.getOrDefault(emptyMap())
    }

    fun saveLocalGeoCache(map: Map<String, GeoInfo>) {
        if (map.isEmpty()) return
        val capped = if (map.size > 1200) map.entries.toList().takeLast(1200) else map.entries.toList()
        val obj = JSONObject()
        for ((ip, g) in capped) {
            obj.put(
                ip,
                JSONObject()
                    .put("c", g.country)
                    .put("ci", g.city)
                    .put("i", g.isp)
                    .put("a", g.asn)
                    .put("r", g.rawLabel)
            )
        }
        prefs.edit().putString(PREF_GEO_JSON, obj.toString()).apply()
    }

    private suspend fun exec(script: String): Shell.Result = withContext(Dispatchers.IO) {
        Shell.cmd(script).exec()
    }

    suspend fun checkRoot(): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val r = Shell.cmd("id -u").exec()
            r.isSuccess && r.out.any { it.trim() == "0" }
        }.getOrDefault(false)
    }

    suspend fun fastPoll(): FastPollResult? {
        val cmd = """
            export PATH=/data/adb/ap/bin:/data/adb/ksu/bin:/data/adb/magisk:/system/bin:/system/xbin:${'$'}PATH
            _bb=""
            for _b in /data/adb/ap/bin/busybox /data/adb/ksu/bin/busybox /data/adb/magisk/busybox; do
                [ -x "${'$'}_b" ] && { _bb="${'$'}_b"; break; }
            done
            _stat_sz() { [ -f "${'$'}1" ] && ( [ -n "${'$'}_bb" ] && "${'$'}_bb" stat -c '%s' "${'$'}1" 2>/dev/null || toybox stat -c '%s' "${'$'}1" 2>/dev/null ) || echo 0; }
            _stat_mt() { [ -f "${'$'}1" ] && ( [ -n "${'$'}_bb" ] && "${'$'}_bb" stat -c '%Y' "${'$'}1" 2>/dev/null || toybox stat -c '%Y' "${'$'}1" 2>/dev/null ) || echo 0; }
            _tail() { [ -n "${'$'}_bb" ] && "${'$'}_bb" tail "${'$'}@" 2>/dev/null || toybox tail "${'$'}@" 2>/dev/null; }
            _head() { [ -n "${'$'}_bb" ] && "${'$'}_bb" head "${'$'}@" 2>/dev/null || toybox head "${'$'}@" 2>/dev/null; }

            if pidof vddropbear >/dev/null 2>&1; then
                echo "PID=RUNNING"
            else
                echo "PID=STOPPED"
            fi

            _wp=$(tr -cd '0-9' < "$WATCHER_PID_FILE" 2>/dev/null)
            _wup=0
            if [ -n "${'$'}_wp" ] && [ -d "/proc/${'$'}_wp" ]; then
                _wc=$(tr '\000' ' ' < "/proc/${'$'}_wp/cmdline" 2>/dev/null)
                case "${'$'}_wc" in *service.sh*) _wup=1 ;; esac
            fi
            [ "${'$'}_wup" = "1" ] && echo "WATCHER=RUNNING" || echo "WATCHER=STOPPED"

            [ -f "$ARM_FLAG" ] && echo "ARM=ARMED" || echo "ARM=DISARMED"
            echo "BASE=$(tr -cd '0-9' < "$BASELINE_FILE" 2>/dev/null || echo 0)"
            echo "DELAY=$(tr -cd '0-9' < "$DELAY_FILE" 2>/dev/null || echo 15)"
            [ -s "$PENDING_FILE" ] && echo "PEND=$(_head -n 1 "$PENDING_FILE")" || echo "PEND=NONE"
            [ -s "$STATS_CACHE" ] && echo "CACHE_OK=1" || echo "CACHE_OK=0"
            [ -s "$SUMMARY_CACHE" ] && echo "SUM_OK=1" || echo "SUM_OK=0"
            [ -d "$LOCK_DIR" ] && echo "LOCKED=1" || echo "LOCKED=0"
            [ -s "$ABUSE_KEY_FILE" ] && echo "ABUSE_KEY=1" || echo "ABUSE_KEY=0"
            [ -s "$BG_ERR_FILE" ] && echo "BGERR=$(_head -n 1 "$BG_ERR_FILE" | tr '\r\n' ' ')" || echo "BGERR="

            _cc=1; _t150=1
            if [ -s "$SETTINGS_FILE" ]; then
                while IFS= read -r _sl || [ -n "${'$'}_sl" ]; do
                    case "${'$'}_sl" in
                        CACHE_ENABLED=0) _cc=0 ;;
                        CACHE_ENABLED=1) _cc=1 ;;
                        TOP150_ONLY=0) _t150=0 ;;
                        TOP150_ONLY=1) _t150=1 ;;
                    esac
                done < "$SETTINGS_FILE"
            fi
            echo "CFG_CACHE=${'$'}_cc"
            echo "CFG_TOP150=${'$'}_t150"

            _asz=$(_stat_sz "$AUTH_LOG")
            _amt=$(_stat_mt "$AUTH_LOG")
            echo "AMETA=${'$'}_asz|${'$'}_amt"

            _csz=0
            if [ -s "$STATS_CACHE" ]; then
                _sl1=$(_head -n 1 "$STATS_CACHE")
                case "${'$'}_sl1" in
                    META\|*) _csz=$(printf '%s' "${'$'}_sl1" | cut -d'|' -f2 | tr -cd '0-9') ;;
                    STATS\|*) _csz=$(printf '%s' "${'$'}_sl1" | cut -d'|' -f6 | tr -cd '0-9') ;;
                esac
            fi
            echo "CSIZE=${'$'}{_csz:-0}"

            echo "__OFF_START__"
            if [ -s "$SDCARD_OFF_LOG" ]; then
                _tail -n 200 "$SDCARD_OFF_LOG"
            elif [ -s "$ADB_OFF_LOG" ]; then
                _tail -n 200 "$ADB_OFF_LOG"
            fi
            echo "__OFF_END__"

            echo "__FEED_START__"
            [ -s "$AUTH_LOG" ] && _tail -n 150 "$AUTH_LOG"
            echo "__FEED_END__"
        """.trimIndent()

        val res = exec(cmd)
        if (!res.isSuccess && res.out.isEmpty()) return null

        val kv = HashMap<String, String>()
        val off = ArrayList<String>()
        val feed = ArrayList<String>()
        var mode = 0
        for (raw in res.out) {
            val line = raw.trimEnd('\r')
            when (line) {
                "__OFF_START__" -> mode = 1
                "__OFF_END__" -> mode = 0
                "__FEED_START__" -> mode = 2
                "__FEED_END__" -> mode = 0
                else -> when (mode) {
                    1 -> if (line.isNotBlank()) off.add(line)
                    2 -> if (line.isNotBlank()) feed.add(line)
                    else -> {
                        val eq = line.indexOf('=')
                        if (eq > 0) kv[line.substring(0, eq)] = line.substring(eq + 1)
                    }
                }
            }
        }

        val ameta = kv["AMETA"] ?: "0|0"
        val logBytes = ameta.substringBefore('|').toLongOrNull() ?: 0L
        val pendRaw = kv["PEND"] ?: "NONE"
        val pending = if (pendRaw != "NONE" && pendRaw.contains('|')) {
            val p = pendRaw.split('|')
            PendingShutdown(
                targetEpoch = p.getOrNull(0)?.toLongOrNull() ?: 0L,
                ip = p.getOrNull(1) ?: "unknown",
                user = p.getOrNull(2) ?: "root",
                loc = p.getOrNull(3) ?: "Unknown"
            )
        } else null

        return FastPollResult(
            dropbearRunning = kv["PID"] == "RUNNING",
            watcherRunning = kv["WATCHER"] == "RUNNING",
            ksArmed = kv["ARM"] == "ARMED",
            ksBaseline = kv["BASE"]?.toLongOrNull() ?: 0L,
            ksDelay = (kv["DELAY"]?.toIntOrNull() ?: 15).coerceIn(3, 120),
            pending = pending,
            cacheOk = kv["CACHE_OK"] == "1",
            summaryOk = kv["SUM_OK"] == "1",
            locked = kv["LOCKED"] == "1",
            cacheEnabled = kv["CFG_CACHE"] != "0",
            top150Only = kv["CFG_TOP150"] != "0",
            hasAbuseKey = kv["ABUSE_KEY"] == "1",
            logBytes = logBytes,
            authMeta = ameta,
            cachedLogSize = kv["CSIZE"]?.toLongOrNull() ?: 0L,
            feedLines = feed.asReversed(),
            offendingLines = off.asReversed(),
            bgError = kv["BGERR"] ?: ""
        )
    }

    suspend fun triggerBgAggregate() {
        exec(
            """
            export PATH=/data/adb/ap/bin:/data/adb/ksu/bin:/data/adb/magisk:/system/bin:/system/xbin:${'$'}PATH
            if [ ! -d "$LOCK_DIR" ] && [ -f "$AGG_SCRIPT" ]; then
                rm -f "$BG_ERR_FILE" 2>/dev/null
                echo "1|0|100|0|Starting indexer..." > "$PROG_FILE"
                setsid sh "$AGG_SCRIPT" --quiet </dev/null >/dev/null 2>"$BG_ERR_FILE" &
            fi
            echo STARTED
            """.trimIndent()
        )
    }

    suspend fun pollBuildProgress(): Triple<Boolean, Int, String> {
        val res = exec(
            """
            [ -d "$LOCK_DIR" ] && echo "L=1" || echo "L=0"
            [ -s "$PROG_FILE" ] && head -n 1 "$PROG_FILE" || echo "P=0|0|0|0|Indexing..."
            """.trimIndent()
        )
        var locked = false
        var pct = 0
        var msg = "Indexing..."
        for (raw in res.out) {
            val line = raw.trim()
            if (line == "L=1") locked = true
            else if (line.startsWith("L=")) locked = false
            else {
                val p = line.removePrefix("P=").split('|')
                if (p.size >= 5) {
                    pct = (p[0].toIntOrNull() ?: 0).coerceIn(0, 100)
                    msg = p[4].ifBlank { "Indexing..." }
                }
            }
        }
        return Triple(locked, pct, msg)
    }

    suspend fun loadStatsCache(freshNoCache: Boolean = false): StatsSnapshot? {
        val cmd = if (freshNoCache) {
            """
            export PATH=/data/adb/ap/bin:/data/adb/ksu/bin:/data/adb/magisk:/system/bin:/system/xbin:${'$'}PATH
            if [ -f "$AGG_SCRIPT" ]; then
                sh "$AGG_SCRIPT" --limit 150 --no-sync 2>/dev/null
            fi
            """.trimIndent()
        } else {
            """[ -s "$STATS_CACHE" ] && cat "$STATS_CACHE" 2>/dev/null || echo "EMPTY""""
        }
        val res = exec(cmd)
        if (!res.isSuccess && res.out.isEmpty()) return null
        if (res.out.isEmpty() || res.out[0].trim() == "EMPTY") return StatsSnapshot()

        var totC = 0L
        var totU = 0L
        var totF = 0L
        var totOk = 0L
        var logBytes = 0L
        var logMtime = 0L
        val items = ArrayList<IpEntry>(256)

        for (raw in res.out) {
            val line = raw.trimEnd('\r')
            if (line.startsWith("META|")) {
                // stats.cache format: META|<bytes>|<mtime>|<totConns>|<totFails>|<totOk>
                val p = line.split('|')
                logBytes = p.getOrNull(1)?.toLongOrNull() ?: 0L
                logMtime = p.getOrNull(2)?.toLongOrNull() ?: 0L
                totC = p.getOrNull(3)?.toLongOrNull() ?: 0L
                totF = p.getOrNull(4)?.toLongOrNull() ?: 0L
                totOk = p.getOrNull(5)?.toLongOrNull() ?: 0L
            } else if (line.startsWith("STATS|")) {
                val p = line.split('|')
                totC = p.getOrNull(1)?.toLongOrNull() ?: 0L
                totU = p.getOrNull(2)?.toLongOrNull() ?: 0L
                totF = p.getOrNull(3)?.toLongOrNull() ?: 0L
                totOk = p.getOrNull(4)?.toLongOrNull() ?: 0L
                logBytes = p.getOrNull(5)?.toLongOrNull() ?: 0L
                logMtime = p.getOrNull(6)?.toLongOrNull() ?: 0L
            } else if (line.startsWith("IP|")) {
                val p = line.split('|')
                // stats.cache format: IP|<ip>|<conns>|<fails>|<ok>|<lastSeen>|<users>|<userCount>
                // aggregate.sh stdout format: IP|<score>|<ip>|<conns>|<fails>|<ok>|<lastSeen>|<users>|<userCount>
                if (freshNoCache && p.size >= 8) {
                    val users = (p.getOrNull(7) ?: "").split(',').filter { it.isNotBlank() }
                    val uc = p.getOrNull(8)?.toIntOrNull() ?: users.size
                    val c = p.getOrNull(3)?.toLongOrNull() ?: 0L
                    val f = p.getOrNull(4)?.toLongOrNull() ?: 0L
                    val ok = p.getOrNull(5)?.toLongOrNull() ?: 0L
                    items.add(
                        IpEntry(
                            score = p.getOrNull(1)?.toLongOrNull() ?: (c + f + ok),
                            ip = canonIp(p.getOrNull(2) ?: ""),
                            conns = c,
                            fails = f,
                            ok = ok,
                            lastSeen = p.getOrNull(6) ?: "",
                            users = users,
                            userCount = maxOf(users.size, uc)
                        )
                    )
                } else if (p.size >= 7) {
                    val c = p.getOrNull(2)?.toLongOrNull() ?: 0L
                    val f = p.getOrNull(3)?.toLongOrNull() ?: 0L
                    val ok = p.getOrNull(4)?.toLongOrNull() ?: 0L
                    val users = (p.getOrNull(6) ?: "").split(',').filter { it.isNotBlank() }
                    val uc = p.getOrNull(7)?.toIntOrNull() ?: users.size
                    items.add(
                        IpEntry(
                            score = c + f + ok,
                            ip = canonIp(p.getOrNull(1) ?: ""),
                            conns = c,
                            fails = f,
                            ok = ok,
                            lastSeen = p.getOrNull(5) ?: "",
                            users = users,
                            userCount = maxOf(users.size, uc)
                        )
                    )
                }
            }
        }

        return StatsSnapshot(
            totalConns = totC,
            uniqueIps = if (totU > 0) totU else items.size.toLong(),
            totalFails = totF,
            totalLogins = totOk,
            logBytes = logBytes,
            logMtime = logMtime,
            items = items
        )
    }

    suspend fun loadServerGeoCache(): Map<String, GeoInfo> {
        val res = exec("""[ -s "$GEO_CACHE_FILE" ] && cat "$GEO_CACHE_FILE" 2>/dev/null""")
        if (!res.isSuccess) return emptyMap()
        val map = HashMap<String, GeoInfo>(res.out.size)
        for (raw in res.out) {
            val idx = raw.indexOf('|')
            if (idx <= 1) continue
            val ip = canonIp(raw.substring(0, idx))
            val label = raw.substring(idx + 1).trim()
            if (ip.isBlank() || label.isBlank() || label == "Unknown location") continue
            map[ip] = parseServerGeoLabel(label)
        }
        return map
    }

    private fun parseServerGeoLabel(label: String): GeoInfo {
        // Format: "Country (City) - ISP [Org] (AS12345 Name)"
        val dashIdx = label.indexOf(" - ")
        val left = if (dashIdx >= 0) label.substring(0, dashIdx).trim() else label.trim()
        val right = if (dashIdx >= 0) label.substring(dashIdx + 3).trim() else ""

        var country = left
        var city = ""
        val lp = left.indexOf('(')
        val rp = left.lastIndexOf(')')
        if (lp >= 0 && rp > lp) {
            country = left.substring(0, lp).trim()
            city = left.substring(lp + 1, rp).trim()
        }

        var isp = right
        var asn = ""
        val al = right.lastIndexOf("(AS")
        if (al >= 0 && right.endsWith(')')) {
            asn = right.substring(al + 1, right.length - 1).trim()
            isp = right.substring(0, al).trim()
        }
        return GeoInfo(country = country, city = city, isp = isp, asn = asn, rawLabel = label)
    }

    suspend fun fetchGeoIpWho(ip: String): GeoInfo? = geoSemaphore.withPermit {
        withContext(Dispatchers.IO) {
            var conn: HttpURLConnection? = null
            try {
                val enc = URLEncoder.encode(canonIp(ip), "UTF-8")
                conn = (URL("https://ipwho.is/$enc").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 6000
                    readTimeout = 6000
                    requestMethod = "GET"
                    setRequestProperty("Accept", "application/json")
                }
                if (conn.responseCode !in 200..299) return@withContext null
                val body = conn.inputStream.bufferedReader().use(BufferedReader::readText)
                val obj = JSONObject(body)
                if (!obj.optBoolean("success", false)) return@withContext null
                val c = obj.optJSONObject("connection")
                val asnNum = c?.optInt("asn", 0) ?: 0
                val isp = c?.optString("isp")?.ifBlank { c.optString("org") } ?: ""
                val asnStr = if (asnNum > 0) "AS$asnNum" else ""
                GeoInfo(
                    country = obj.optString("country"),
                    city = obj.optString("city"),
                    isp = isp,
                    asn = asnStr
                )
            } catch (_: Exception) {
                null
            } finally {
                conn?.disconnect()
            }
        }
    }

    suspend fun loadAbuseCache(): Map<String, AbuseInfo> {
        val res = exec("""[ -s "$ABUSE_CACHE_FILE" ] && cat "$ABUSE_CACHE_FILE" 2>/dev/null""")
        if (!res.isSuccess) return emptyMap()
        val map = HashMap<String, AbuseInfo>(res.out.size)
        for (raw in res.out) {
            val p = raw.trimEnd('\r').split('|')
            if (p.size < 9) continue
            val ip = canonIp(p[0])
            if (!isValidIp(ip)) continue
            val sc = p[1].toIntOrNull() ?: continue
            fun cleanNull(s: String?): String = if (s.isNullOrBlank() || s == "null") "" else s
            map[ip] = AbuseInfo(
                score = sc.coerceIn(0, 100),
                totalReports = p[2].toIntOrNull() ?: 0,
                distinctUsers = p[3].toIntOrNull() ?: 0,
                lastReportedAt = cleanNull(p[4]).ifBlank { null },
                isWhitelisted = p[5] == "1",
                usageType = cleanNull(p[6]),
                isp = cleanNull(p[7]),
                domain = cleanNull(p[8]),
                checkedAt = p.getOrNull(9)?.toLongOrNull() ?: 0L
            )
        }
        return map
    }

    private suspend fun readAbuseApiKey(): String? {
        val res = exec("""[ -s "$ABUSE_KEY_FILE" ] && tr -cd 'A-Za-z0-9_-' < "$ABUSE_KEY_FILE" 2>/dev/null""")
        val key = res.out.joinToString("").trim()
        return key.takeIf { it.length >= 20 }
    }

    suspend fun saveAbuseCacheEntry(ip: String, info: AbuseInfo) {
        val cleanIp = canonIp(ip)
        if (!isValidIp(cleanIp)) return
        val line = listOf(
            cleanIp,
            info.score.coerceIn(0, 100).toString(),
            info.totalReports.coerceAtLeast(0).toString(),
            info.distinctUsers.coerceAtLeast(0).toString(),
            sanitizeCacheField(info.lastReportedAt),
            if (info.isWhitelisted) "1" else "0",
            sanitizeCacheField(info.usageType),
            sanitizeCacheField(info.isp),
            sanitizeCacheField(info.domain),
            info.checkedAt.toString()
        ).joinToString("|") + "\n"
        val b64 = Base64.encodeToString(line.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
        exec(
            """
            export PATH=/data/adb/ap/bin:/data/adb/ksu/bin:/data/adb/magisk:/system/bin:/system/xbin:${'$'}PATH
            _bb=""
            for _b in /data/adb/ap/bin/busybox /data/adb/ksu/bin/busybox /data/adb/magisk/busybox; do
                [ -x "${'$'}_b" ] && { _bb="${'$'}_b"; break; }
            done
            _dec() { [ -n "${'$'}_bb" ] && "${'$'}_bb" base64 -d || base64 -d; }
            _awk() { [ -n "${'$'}_bb" ] && "${'$'}_bb" awk "${'$'}@" || toybox awk "${'$'}@"; }
            _at=0; _lk=0
            while [ "${'$'}_at" -lt 10 ]; do
                if mkdir "$ABUSE_LOCK_DIR" 2>/dev/null; then _lk=1; break; fi
                sleep 1; _at=${'$'}((_at + 1))
            done
            [ "${'$'}_lk" = "1" ] || exit 0
            _tmp="$ABUSE_CACHE_FILE.tmp.${'$'}${'$'}"
            if [ -s "$ABUSE_CACHE_FILE" ]; then
                _awk -F'|' -v ip="$cleanIp" '${'$'}1 != ip' "$ABUSE_CACHE_FILE" > "${'$'}_tmp" 2>/dev/null
            else
                : > "${'$'}_tmp"
            fi
            printf '%s' '$b64' | _dec >> "${'$'}_tmp" 2>/dev/null && mv -f "${'$'}_tmp" "$ABUSE_CACHE_FILE" && chmod 600 "$ABUSE_CACHE_FILE" || rm -f "${'$'}_tmp" 2>/dev/null
            rmdir "$ABUSE_LOCK_DIR" 2>/dev/null
            """.trimIndent()
        )
    }

    suspend fun checkAbuseIp(ip: String): Result<AbuseInfo?> = withContext(Dispatchers.IO) {
        val key = readAbuseApiKey() ?: return@withContext Result.success(null)
        val cleanIp = canonIp(ip)
        var conn: HttpURLConnection? = null
        try {
            val encIp = URLEncoder.encode(cleanIp, "UTF-8")
            conn = (URL("https://api.abuseipdb.com/api/v2/check?ipAddress=$encIp&maxAgeInDays=90").openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 12_000
                requestMethod = "GET"
                setRequestProperty("Key", key)
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use(BufferedReader::readText) ?: ""
            if (code !in 200..299) {
                val msg = extractApiError(body, code)
                return@withContext Result.failure(IllegalStateException(msg))
            }
            val data = JSONObject(body).getJSONObject("data")
            fun optClean(k: String): String =
                if (data.isNull(k)) "" else data.optString(k, "").let { if (it == "null") "" else it }
            val info = AbuseInfo(
                score = data.optInt("abuseConfidenceScore", 0).coerceIn(0, 100),
                totalReports = data.optInt("totalReports", 0),
                distinctUsers = data.optInt("numDistinctUsers", 0),
                lastReportedAt = optClean("lastReportedAt").ifBlank { null },
                isWhitelisted = data.optBoolean("isWhitelisted", false),
                usageType = optClean("usageType"),
                isp = optClean("isp"),
                domain = optClean("domain"),
                checkedAt = System.currentTimeMillis() / 1000L
            )
            saveAbuseCacheEntry(cleanIp, info)
            Result.success(info)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun reportAbuseIp(
        ip: String,
        categories: List<Int>,
        comment: String,
        previous: AbuseInfo?
    ): Result<AbuseInfo> = withContext(Dispatchers.IO) {
        val key = readAbuseApiKey() ?: return@withContext Result.failure(IllegalStateException("NO_KEY"))
        val cleanIp = canonIp(ip)
        val cats = categories.filter { it > 0 }.joinToString(",")
        val bodyStr = "ip=${URLEncoder.encode(cleanIp, "UTF-8")}&categories=${URLEncoder.encode(cats, "UTF-8")}&comment=${URLEncoder.encode(comment.take(250), "UTF-8")}"
        var conn: HttpURLConnection? = null
        try {
            conn = (URL("https://api.abuseipdb.com/api/v2/report").openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 12_000
                requestMethod = "POST"
                doOutput = true
                setRequestProperty("Key", key)
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            }
            conn.outputStream.use { it.write(bodyStr.toByteArray(StandardCharsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val resp = stream?.bufferedReader()?.use(BufferedReader::readText) ?: ""
            if (code !in 200..299) {
                return@withContext Result.failure(IllegalStateException(extractApiError(resp, code)))
            }
            val data = JSONObject(resp).getJSONObject("data")
            val newScore = data.optInt("abuseConfidenceScore", previous?.score ?: 0).coerceIn(0, 100)
            val updated = (previous ?: AbuseInfo(newScore, 0, 0, null, false, "", "", "", 0L)).copy(
                score = newScore,
                totalReports = (previous?.totalReports ?: 0) + 1,
                lastReportedAt = java.time.Instant.now().toString(),
                checkedAt = System.currentTimeMillis() / 1000L
            )
            saveAbuseCacheEntry(cleanIp, updated)
            Result.success(updated)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }

    private fun extractApiError(body: String, httpCode: Int): String {
        val fromJson = runCatching {
            val errs = JSONObject(body).optJSONArray("errors")
            errs?.optJSONObject(0)?.optString("detail")
        }.getOrNull()
        if (!fromJson.isNullOrBlank()) return fromJson
        return when (httpCode) {
            401 -> "Unauthorized (HTTP 401): check your AbuseIPDB API key in Settings."
            429 -> "Already reported recently or daily limit reached (HTTP 429)."
            else -> "AbuseIPDB request failed (HTTP $httpCode)"
        }
    }

    suspend fun loadSecurityLists(): Triple<Set<String>, List<String>, Set<String>> {
        val res = exec(
            """
            echo "__IPWL_START__"
            [ -s "$IP_WHITELIST_FILE" ] && cat "$IP_WHITELIST_FILE" 2>/dev/null | tr -d '\r'
            echo "__IPWL_END__"
            echo "__ISPWL_START__"
            [ -s "$ISP_WHITELIST_FILE" ] && cat "$ISP_WHITELIST_FILE" 2>/dev/null | tr -d '\r'
            echo "__ISPWL_END__"
            echo "__BLK_START__"
            [ -s "$BLOCKED_IPS_FILE" ] && cat "$BLOCKED_IPS_FILE" 2>/dev/null | tr -d '\r'
            echo "__BLK_END__"
            """.trimIndent()
        )
        val ipWl = linkedSetOf<String>()
        val ispWl = mutableListOf<String>()
        val blk = linkedSetOf<String>()
        var sec = ""
        for (raw in res.out) {
            val line = raw.trimEnd('\r').trim()
            when (line) {
                "__IPWL_START__" -> sec = "ipwl"
                "__ISPWL_START__" -> sec = "ispwl"
                "__BLK_START__" -> sec = "blk"
                "__IPWL_END__", "__ISPWL_END__", "__BLK_END__" -> sec = ""
                else -> if (line.isNotEmpty() && !line.startsWith("#")) {
                    when (sec) {
                        "ipwl" -> if (isValidIp(line)) ipWl.add(canonIp(line))
                        "ispwl" -> ispWl.add(line)
                        "blk" -> if (isValidIp(line)) blk.add(canonIp(line))
                    }
                }
            }
        }
        return Triple(ipWl, ispWl, blk)
    }

    suspend fun writeLinesBase64(path: String, lines: List<String>): Boolean {
        val body = if (lines.isEmpty()) "" else lines.joinToString("\n", postfix = "\n")
        val b64 = Base64.encodeToString(body.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
        val res = exec(
            """
            export PATH=/data/adb/ap/bin:/data/adb/ksu/bin:/data/adb/magisk:/system/bin:/system/xbin:${'$'}PATH
            _dec() {
                for _b in /data/adb/ap/bin/busybox /data/adb/ksu/bin/busybox /data/adb/magisk/busybox; do
                    [ -x "${'$'}_b" ] && { "${'$'}_b" base64 -d; return ${'$'}?; }
                done
                base64 -d
            }
            _tmp="$path.tmp.${'$'}${'$'}"
            if printf '%s' '$b64' | _dec > "${'$'}_tmp" 2>/dev/null; then
                mv -f "${'$'}_tmp" "$path" && chmod 600 "$path" && echo WRITE_OK
            else
                rm -f "${'$'}_tmp" 2>/dev/null
                echo WRITE_FAIL
            fi
            """.trimIndent()
        )
        return res.isSuccess && res.out.any { it.contains("WRITE_OK") }
    }

    suspend fun toggleBlockIp(rawIp: String, currentlyBlocked: Boolean, nextBlockedSet: Set<String>): Result<Unit> {
        val ip = canonIp(rawIp)
        if (!isValidIp(ip)) return Result.failure(IllegalArgumentException("Invalid IP address"))
        if (isPrivateIp(ip)) return Result.failure(IllegalArgumentException("Refusing to block private/LAN IP"))

        val isV6 = ip.contains(':')
        val toolSetup = if (isV6) {
            """[ -x /system/bin/ip6tables ] && T="/system/bin/ip6tables -w 5" || T="ip6tables -w 5""""
        } else {
            """[ -x /system/bin/iptables ] && T="/system/bin/iptables -w 5" || T="iptables -w 5""""
        }
        val fwCmd = if (currentlyBlocked) {
            """$toolSetup; while ${'$'}T -D INPUT -s "$ip" -j DROP 2>/dev/null; do :; done; while ${'$'}T -D OUTPUT -d "$ip" -j DROP 2>/dev/null; do :; done; _fw_rc=0"""
        } else {
            """$toolSetup; _fw_rc=0; (${'$'}T -C INPUT -s "$ip" -j DROP 2>/dev/null || ${'$'}T -I INPUT -s "$ip" -j DROP 2>/dev/null) || _fw_rc=1; (${'$'}T -C OUTPUT -d "$ip" -j DROP 2>/dev/null || ${'$'}T -I OUTPUT -d "$ip" -j DROP 2>/dev/null) || _fw_rc=1"""
        }
        val body = if (nextBlockedSet.isEmpty()) "" else nextBlockedSet.joinToString("\n", postfix = "\n")
        val b64 = Base64.encodeToString(body.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)

        val res = exec(
            """
            export PATH=/system/bin:/system/xbin:/data/adb/ap/bin:/data/adb/ksu/bin:/data/adb/magisk:${'$'}PATH
            $fwCmd
            if [ "${'$'}_fw_rc" -ne 0 ]; then echo "BLK_FW_FAIL"; exit 0; fi
            _dec() {
                for _b in /data/adb/ap/bin/busybox /data/adb/ksu/bin/busybox /data/adb/magisk/busybox; do
                    [ -x "${'$'}_b" ] && { "${'$'}_b" base64 -d; return ${'$'}?; }
                done
                base64 -d
            }
            _tmp="$BLOCKED_IPS_FILE.tmp.${'$'}${'$'}"
            if printf '%s' '$b64' | _dec > "${'$'}_tmp" 2>/dev/null; then
                mv -f "${'$'}_tmp" "$BLOCKED_IPS_FILE" && chmod 600 "$BLOCKED_IPS_FILE" && echo BLK_OK
            else
                rm -f "${'$'}_tmp" 2>/dev/null
                echo BLK_FAIL
            fi
            """.trimIndent()
        )
        return when {
            res.out.any { it.contains("BLK_OK") } -> Result.success(Unit)
            res.out.any { it.contains("BLK_FW_FAIL") } -> Result.failure(IllegalStateException("iptables/ip6tables rejected rule"))
            else -> Result.failure(IllegalStateException("Firewall update failed"))
        }
    }

    suspend fun unblockAllIps(ips: Set<String>): Boolean {
        if (ips.isEmpty()) return true
        val delCmds = ips.filter { isValidIp(it) }.joinToString("\n") { ip ->
            val bin = if (ip.contains(':')) {
                "/system/bin/ip6tables -w 5"
            } else {
                "/system/bin/iptables -w 5"
            }
            """while $bin -D INPUT -s "$ip" -j DROP 2>/dev/null; do :; done; while $bin -D OUTPUT -d "$ip" -j DROP 2>/dev/null; do :; done"""
        }
        val res = exec(
            """
            export PATH=/system/bin:/system/xbin:/data/adb/ap/bin:/data/adb/ksu/bin:/data/adb/magisk:${'$'}PATH
            $delCmds
            : > "$BLOCKED_IPS_FILE" && chmod 600 "$BLOCKED_IPS_FILE" && echo UNBLK_ALL_OK
            """.trimIndent()
        )
        return res.isSuccess && res.out.any { it.contains("UNBLK_ALL_OK") }
    }

    suspend fun loadSettingsStatus(): SettingsStatus {
        val res = exec(
            """
            export PATH=/data/adb/ap/bin:/data/adb/ksu/bin:/data/adb/magisk:/system/bin:/system/xbin:${'$'}PATH
            _bb=""
            for _b in /data/adb/ap/bin/busybox /data/adb/ksu/bin/busybox /data/adb/magisk/busybox; do
                [ -x "${'$'}_b" ] && { _bb="${'$'}_b"; break; }
            done
            _sz() { [ -f "${'$'}1" ] && ( [ -n "${'$'}_bb" ] && "${'$'}_bb" stat -c '%s' "${'$'}1" 2>/dev/null || toybox stat -c '%s' "${'$'}1" 2>/dev/null ) || echo 0; }
            _head() { [ -n "${'$'}_bb" ] && "${'$'}_bb" head "${'$'}@" 2>/dev/null || toybox head "${'$'}@" 2>/dev/null; }

            C_EN=1; P_FL=0; B_EN=0; B_IV=60; T150=1; A_AS=0; I_WL=0
            if [ -s "$SETTINGS_FILE" ]; then
                while IFS= read -r _sl || [ -n "${'$'}_sl" ]; do
                    case "${'$'}_sl" in
                        CACHE_ENABLED=0) C_EN=0 ;;
                        CACHE_ENABLED=1) C_EN=1 ;;
                        PERSIST_FAST_LOG=0) P_FL=0 ;;
                        PERSIST_FAST_LOG=1) P_FL=1 ;;
                        BG_SYNC_ENABLED=0) B_EN=0 ;;
                        BG_SYNC_ENABLED=1) B_EN=1 ;;
                        BG_SYNC_INTERVAL=*) B_IV=$(printf '%s' "${'$'}_sl" | tr -cd '0-9') ;;
                        TOP150_ONLY=0) T150=0 ;;
                        TOP150_ONLY=1) T150=1 ;;
                        ABUSE_AUTOSCAN=0) A_AS=0 ;;
                        ABUSE_AUTOSCAN=1) A_AS=1 ;;
                        ISP_WHITELIST_ENABLED=0) I_WL=0 ;;
                        ISP_WHITELIST_ENABLED=1) I_WL=1 ;;
                    esac
                done < "$SETTINGS_FILE"
            fi
            echo "C_EN=${'$'}C_EN"; echo "P_FL=${'$'}P_FL"; echo "B_EN=${'$'}B_EN"; echo "B_IV=${'$'}B_IV"
            echo "T150=${'$'}T150"; echo "A_AS=${'$'}A_AS"; echo "I_WL=${'$'}I_WL"

            _acnt=0; [ -s "$ABUSE_CACHE_FILE" ] && _acnt=$(wc -l < "$ABUSE_CACHE_FILE" 2>/dev/null | tr -cd '0-9')
            echo "ABUSE_CNT=${'$'}{_acnt:-0}"

            _aq=0; _today=$(date '+%Y-%m-%d' 2>/dev/null)
            if [ -s "$ABUSE_QUOTA_FILE" ]; then
                _ql=$(_head -n 1 "$ABUSE_QUOTA_FILE" 2>/dev/null)
                _qd="${'$'}{_ql%%|*}"; _qr="${'$'}{_ql#*|}"
                case "${'$'}_qr" in ''|*[!0-9]*) _qr=0 ;; esac
                [ "${'$'}_qd" = "${'$'}_today" ] && _aq="${'$'}_qr"
            fi
            echo "ABUSE_QUOTA=${'$'}_aq"
            echo "ST_SZ=$(_sz "$STATS_CACHE")"
            echo "SUM_SZ=$(_sz "$SUMMARY_CACHE")"
            echo "FL_SZ=$(_sz "$FAST_LOG")"
            echo "CUR=$([ -s "$FAST_CURSOR" ] && _head -n 1 "$FAST_CURSOR" 2>/dev/null || echo NONE)"

            SPID=""
            if [ -f "$SYNC_PID_FILE" ]; then
                _sp=$(tr -cd '0-9' < "$SYNC_PID_FILE" 2>/dev/null)
                if [ -n "${'$'}_sp" ] && [ -d "/proc/${'$'}_sp" ]; then
                    _scmd=$(tr '\000' ' ' < "/proc/${'$'}_sp/cmdline" 2>/dev/null)
                    case "${'$'}_scmd" in *sync-cache.sh*) SPID="${'$'}_sp" ;; esac
                fi
            fi
            echo "SPID=${'$'}SPID"

            if [ -s "$ABUSE_KEY_FILE" ]; then
                _ak=$(tr -cd 'A-Za-z0-9_-' < "$ABUSE_KEY_FILE" 2>/dev/null)
                if [ -n "${'$'}_ak" ]; then
                    echo "ABUSE_OK=1"
                    echo "ABUSE_LAST4=$(printf '%s' "${'$'}_ak" | tail -c 4)"
                else
                    echo "ABUSE_OK=0"
                fi
            else
                echo "ABUSE_OK=0"
            fi
            """.trimIndent()
        )
        val kv = HashMap<String, String>()
        for (raw in res.out) {
            val eq = raw.indexOf('=')
            if (eq > 0) kv[raw.substring(0, eq)] = raw.substring(eq + 1).trim()
        }
        val cur = kv["CUR"] ?: "NONE"
        val curParts = if (cur != "NONE" && cur.contains('|')) cur.split('|') else emptyList()
        val iv = kv["B_IV"]?.toIntOrNull()?.takeIf { it in listOf(30, 60, 120, 300) } ?: 60

        return SettingsStatus(
            settings = AppSettings(
                cacheEnabled = kv["C_EN"] != "0",
                persistFastLog = kv["P_FL"] == "1",
                bgSyncEnabled = kv["B_EN"] == "1",
                bgSyncInterval = iv,
                top150Only = kv["T150"] != "0",
                abuseAutoScan = kv["A_AS"] == "1",
                ispWhitelistEnabled = kv["I_WL"] == "1"
            ),
            statsCacheBytes = kv["ST_SZ"]?.toLongOrNull() ?: 0L,
            summaryCacheBytes = kv["SUM_SZ"]?.toLongOrNull() ?: 0L,
            fastLogBytes = kv["FL_SZ"]?.toLongOrNull() ?: 0L,
            fastCursorLine = curParts.getOrNull(0)?.toLongOrNull() ?: 0L,
            fastCursorEpoch = curParts.getOrNull(2)?.toLongOrNull() ?: 0L,
            syncPid = kv["SPID"] ?: "",
            abuseConfigured = kv["ABUSE_OK"] == "1",
            abuseKeyLast4 = kv["ABUSE_LAST4"] ?: "",
            abuseCachedCount = kv["ABUSE_CNT"]?.toIntOrNull() ?: 0,
            abuseQuotaToday = kv["ABUSE_QUOTA"]?.toIntOrNull() ?: 0
        )
    }

    suspend fun saveSettings(s: AppSettings): Boolean {
        val ok = writeLinesBase64(
            SETTINGS_FILE,
            listOf(
                "CACHE_ENABLED=${if (s.cacheEnabled) 1 else 0}",
                "PERSIST_FAST_LOG=${if (s.persistFastLog) 1 else 0}",
                "BG_SYNC_ENABLED=${if (s.bgSyncEnabled) 1 else 0}",
                "BG_SYNC_INTERVAL=${s.bgSyncInterval}",
                "TOP150_ONLY=${if (s.top150Only) 1 else 0}",
                "ABUSE_AUTOSCAN=${if (s.abuseAutoScan) 1 else 0}",
                "ISP_WHITELIST_ENABLED=${if (s.ispWhitelistEnabled) 1 else 0}"
            )
        )
        if (ok) {
            val daemonCmd = if (s.persistFastLog && s.bgSyncEnabled) {
                """[ -f "$SYNC_SCRIPT" ] && sh "$SYNC_SCRIPT" --daemon >/dev/null 2>&1"""
            } else {
                """[ -f "$SYNC_SCRIPT" ] && sh "$SYNC_SCRIPT" --stop-daemon >/dev/null 2>&1"""
            }
            exec(daemonCmd)
        }
        return ok
    }

    suspend fun saveAbuseApiKey(rawKey: String): Boolean {
        val key = rawKey.trim()
        if (!key.matches(Regex("^[A-Za-z0-9_-]{20,256}$"))) return false
        val res = exec("""printf '%s' '$key' > "$ABUSE_KEY_FILE" && chmod 600 "$ABUSE_KEY_FILE" && echo KEY_SAVED""")
        return res.isSuccess && res.out.any { it.contains("KEY_SAVED") }
    }

    suspend fun removeAbuseApiKey(): Boolean {
        val res = exec("""rm -f "$ABUSE_KEY_FILE" && echo KEY_REMOVED""")
        return res.isSuccess && res.out.any { it.contains("KEY_REMOVED") }
    }

    suspend fun setKillSwitchDelay(seconds: Int) {
        val clamped = seconds.coerceIn(3, 120)
        exec("""echo "$clamped" > "$DELAY_FILE" && chmod 600 "$DELAY_FILE"""")
    }

    suspend fun armKillSwitch(delaySeconds: Int): Long? {
        val res = exec(
            """
            export PATH=/data/adb/ap/bin:/data/adb/ksu/bin:/data/adb/magisk:/system/bin:/system/xbin:${'$'}PATH
            _awk() {
                for _b in /data/adb/ap/bin/busybox /data/adb/ksu/bin/busybox /data/adb/magisk/busybox; do
                    [ -x "${'$'}_b" ] && { "${'$'}_b" awk "${'$'}@"; return ${'$'}?; }
                done
                toybox awk "${'$'}@"
            }
            _base=0
            if [ -s "$AUTH_LOG" ]; then
                _base=$(_awk '
                    index(${'$'}0, "Exit before auth") > 0 || index(${'$'}0, "Login attempt for nonexistent user") > 0 || index(${'$'}0, "Bad password attempt") > 0 || index(${'$'}0, "Bad PAM password") > 0 || index(${'$'}0, "Exit (") > 0 { next }
                    index(${'$'}0, "Password auth succeeded for ") > 0 || index(${'$'}0, "Pubkey auth succeeded for ") > 0 || index(${'$'}0, "PAM password auth succeeded for ") > 0 || index(${'$'}0, "Auth succeeded with blank password for ") > 0 { n++ }
                    END { print n + 0 }
                ' "$AUTH_LOG" 2>/dev/null | tr -cd '0-9')
            fi
            _base=${'$'}{_base:-0}
            echo "${'$'}_base" > "$BASELINE_FILE" && chmod 600 "$BASELINE_FILE"
            : > "$ARM_FLAG" && chmod 600 "$ARM_FLAG"
            printf '[%s] KS_ARMED_APP baseline=%s delay=%s\n' "$(date '+%Y-%m-%d %H:%M:%S')" "${'$'}_base" "$delaySeconds" >> "$DBG_LOG"
            echo "ARMED_OK|${'$'}_base"
            """.trimIndent()
        )
        val hit = res.out.firstOrNull { it.startsWith("ARMED_OK|") } ?: return null
        return hit.substringAfter('|').toLongOrNull() ?: 0L
    }

    suspend fun disarmKillSwitch(): Boolean {
        val res = exec(
            """
            rm -f "$ARM_FLAG" "$PENDING_FILE" 2>/dev/null
            printf '[%s] KS_DISARMED_APP\n' "$(date '+%Y-%m-%d %H:%M:%S')" >> "$DBG_LOG"
            echo DISARMED_OK
            """.trimIndent()
        )
        return res.isSuccess && res.out.any { it.contains("DISARMED_OK") }
    }

    suspend fun cancelPendingShutdown(): Boolean {
        val res = exec(
            """
            rm -f "$PENDING_FILE" 2>/dev/null
            cmd wifi set-wifi-enabled enabled 2>/dev/null
            svc wifi enable 2>/dev/null
            svc data enable 2>/dev/null
            printf '[%s] SHUTDOWN_CANCELLED_APP\n' "$(date '+%Y-%m-%d %H:%M:%S')" >> "$DBG_LOG"
            echo CANCEL_OK
            """.trimIndent()
        )
        return res.isSuccess && res.out.any { it.contains("CANCEL_OK") }
    }

    suspend fun purgeCaches() {
        exec(
            """
            rmdir "$LOCK_DIR" 2>/dev/null || true
            rm -f "$STATS_CACHE" "$SUMMARY_CACHE" "$FAST_LOG" "$FAST_CURSOR" "$PROG_FILE" "$BG_ERR_FILE" 2>/dev/null
            """.trimIndent()
        )
    }

    suspend fun clearAllLogs() {
        exec(
            """
            rmdir "$LOCK_DIR" 2>/dev/null || true
            : > "$AUTH_LOG" && chmod 600 "$AUTH_LOG"
            : > "$ADB_OFF_LOG" && chmod 600 "$ADB_OFF_LOG"
            [ -d "/storage/emulated/0" ] && : > "$SDCARD_OFF_LOG"
            echo "0" > "$BASELINE_FILE"
            rm -f "$STATS_CACHE" "$SUMMARY_CACHE" "$FAST_LOG" "$FAST_CURSOR" "$PROG_FILE" "$BG_ERR_FILE" 2>/dev/null
            """.trimIndent()
        )
    }
}
