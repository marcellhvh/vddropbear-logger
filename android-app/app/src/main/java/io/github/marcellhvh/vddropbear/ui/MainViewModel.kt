package io.github.marcellhvh.vddropbear.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.marcellhvh.vddropbear.data.AbuseInfo
import io.github.marcellhvh.vddropbear.data.AbuseModalState
import io.github.marcellhvh.vddropbear.data.AppSettings
import io.github.marcellhvh.vddropbear.data.GeoInfo
import io.github.marcellhvh.vddropbear.data.IPS_PER_PAGE
import io.github.marcellhvh.vddropbear.data.IpEntry
import io.github.marcellhvh.vddropbear.data.IpFilter
import io.github.marcellhvh.vddropbear.data.IpSort
import io.github.marcellhvh.vddropbear.data.MainTab
import io.github.marcellhvh.vddropbear.data.MainUiState
import io.github.marcellhvh.vddropbear.data.RootRepository
import io.github.marcellhvh.vddropbear.data.StatsSnapshot
import io.github.marcellhvh.vddropbear.data.ThemeMode
import io.github.marcellhvh.vddropbear.widget.DropbearStatsWidget
import io.github.marcellhvh.vddropbear.data.canonIp
import io.github.marcellhvh.vddropbear.data.isPrivateIp
import io.github.marcellhvh.vddropbear.data.isValidIp
import io.github.marcellhvh.vddropbear.data.sanitizeIspEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = RootRepository(app)
    private val _state = MutableStateFlow(
        MainUiState(
            themeMode = repo.getThemeMode(),
            geoMap = repo.loadLocalGeoCache()
        )
    )
    val state: StateFlow<MainUiState> = _state.asStateFlow()

    private val _toasts = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val toasts: SharedFlow<String> = _toasts.asSharedFlow()

    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm:ss")
    private val geoRequested = mutableSetOf<String>()
    private var lastAuthMeta = ""
    private var lastStatsMeta = ""
    private var abuseReqSeq = 0L
    private var safetyJob: Job? = null
    private var filterJob: Job? = null
    private var isBootstrapping = false
    private var isPolling = false

    private fun toast(msg: String) {
        _toasts.tryEmit(msg)
    }

    fun onForegroundStart() {
        if (isBootstrapping) return
        isBootstrapping = true
        viewModelScope.launch {
            try {
                val hasRoot = repo.checkRoot()
                _state.update { it.copy(rootAvailable = hasRoot) }
                if (!hasRoot) return@launch

                if (!repo.isWarningAcked() && !_state.value.showSafetyWarning) {
                    startSafetyCountdown()
                }

                // Parallel bulk loads for instant startup
                val geoJob = launch {
                    val serverGeo = repo.loadServerGeoCache()
                    if (serverGeo.isNotEmpty()) {
                        _state.update { cur ->
                            val merged = cur.geoMap.toMutableMap().apply { putAll(serverGeo) }
                            cur.copy(geoMap = merged)
                        }
                        recomputeFiltered()
                    }
                }
                val abuseJob = launch {
                    val abuse = repo.loadAbuseCache()
                    if (abuse.isNotEmpty()) _state.update { it.copy(abuseMap = abuse) }
                }
                val listsJob = launch {
                    val (ipWl, ispWl, blk) = repo.loadSecurityLists()
                    _state.update { it.copy(ipWhitelist = ipWl, ispWhitelist = ispWl, blockedIps = blk) }
                }
                val settingsJob = launch {
                    val ss = repo.loadSettingsStatus()
                    _state.update { it.copy(settings = ss.settings, settingsStatus = ss) }
                }
                geoJob.join()
                abuseJob.join()
                listsJob.join()
                settingsJob.join()

                refreshAll(force = true)
            } finally {
                isBootstrapping = false
                _state.update { it.copy(initialLoading = false) }
            }
        }
    }

    private fun startSafetyCountdown() {
        safetyJob?.cancel()
        _state.update { it.copy(showSafetyWarning = true, safetySecondsLeft = 10) }
        safetyJob = viewModelScope.launch {
            for (s in 9 downTo 0) {
                delay(1000)
                _state.update { it.copy(safetySecondsLeft = s) }
            }
        }
    }

    fun dismissSafetyWarning() {
        if (_state.value.safetySecondsLeft > 0) return
        safetyJob?.cancel()
        repo.setWarningAcked()
        _state.update { it.copy(showSafetyWarning = false) }
    }

    fun pollTick() {
        if (!_state.value.autoRefresh || _state.value.rootAvailable != true) return
        if (isPolling || _state.value.isBuildingCache) return
        viewModelScope.launch { refreshAll(force = false) }
    }

    fun manualRefresh() {
        viewModelScope.launch {
            _state.update { it.copy(isRefreshing = true) }
            try {
                val (ipWl, ispWl, blk) = repo.loadSecurityLists()
                val abuse = repo.loadAbuseCache()
                val ss = repo.loadSettingsStatus()
                _state.update {
                    it.copy(
                        ipWhitelist = ipWl,
                        ispWhitelist = ispWl,
                        blockedIps = blk,
                        abuseMap = abuse,
                        settings = ss.settings,
                        settingsStatus = ss
                    )
                }
                refreshAll(force = true)
            } finally {
                _state.update { it.copy(isRefreshing = false) }
            }
        }
    }

    private suspend fun refreshAll(force: Boolean) {
        if (isPolling) return
        isPolling = true
        try {
            val poll = repo.fastPoll() ?: return
            lastAuthMeta = poll.authMeta
            val now = LocalTime.now().format(timeFmt)

            _state.update {
                it.copy(
                    dropbearRunning = poll.dropbearRunning,
                    watcherRunning = poll.watcherRunning,
                    ksArmed = poll.ksArmed,
                    ksBaseline = poll.ksBaseline,
                    ksDelay = poll.ksDelay,
                    pendingShutdown = poll.pending,
                    logBytes = poll.logBytes,
                    feedLines = poll.feedLines,
                    offendingLines = poll.offendingLines,
                    lastSyncTime = now,
                    settings = it.settings.copy(
                        cacheEnabled = poll.cacheEnabled,
                        top150Only = poll.top150Only
                    )
                )
            }

            if (poll.logBytes == 0L) {
                lastStatsMeta = lastAuthMeta
                _state.update {
                    it.copy(
                        stats = StatsSnapshot(),
                        filteredIps = emptyList(),
                        pagedIps = emptyList(),
                        currentPage = 1,
                        totalPages = 1,
                        errorMessage = null
                    )
                }
                return
            }

            if (!force && lastAuthMeta == lastStatsMeta && _state.value.stats.items.isNotEmpty()) {
                return
            }

            val delta = poll.logBytes - poll.cachedLogSize
            val needsBg = poll.cacheEnabled && (
                poll.locked || !poll.cacheOk || !poll.summaryOk ||
                    poll.cachedLogSize == 0L || delta < 0 || delta >= RootRepository.LARGE_DELTA_BYTES
                )

            if (needsBg) {
                waitForBackgroundBuild(poll.locked)
            }

            val snap = repo.loadStatsCache(freshNoCache = !poll.cacheEnabled)
            if (snap == null) {
                _state.update { it.copy(errorMessage = "Could not read stats cache.") }
                return
            }
            lastStatsMeta = lastAuthMeta
            _state.update { it.copy(stats = snap, errorMessage = null) }
            DropbearStatsWidget.saveAndPush(
                context = getApplication(),
                healthy = poll.dropbearRunning && poll.watcherRunning,
                armed = poll.ksArmed,
                conns = snap.totalConns,
                ips = snap.uniqueIps,
                fails = snap.totalFails,
                logins = snap.totalLogins
            )
            recomputeFiltered()
        } finally {
            isPolling = false
        }
    }

    private suspend fun waitForBackgroundBuild(alreadyLocked: Boolean) {
        _state.update { it.copy(isBuildingCache = true, buildProgressPct = 2, buildProgressText = "Indexing Dropbear log...") }
        if (!alreadyLocked) repo.triggerBgAggregate()
        var attempts = 0
        while (attempts < 120) {
            delay(800)
            val (locked, pct, msg) = repo.pollBuildProgress()
            _state.update { it.copy(buildProgressPct = pct, buildProgressText = msg) }
            if (!locked && attempts >= 1) break
            attempts++
        }
        _state.update { it.copy(isBuildingCache = false, buildProgressPct = 100) }
    }

    fun toggleAutoRefresh() {
        _state.update { it.copy(autoRefresh = !it.autoRefresh) }
    }

    fun setTab(tab: MainTab) {
        _state.update { it.copy(tab = tab) }
    }

    fun setFilter(filter: IpFilter) {
        _state.update { it.copy(filter = filter, currentPage = 1) }
        recomputeFiltered(resetPage = true)
    }

    fun setSort(sort: IpSort) {
        _state.update { it.copy(sort = sort, currentPage = 1) }
        recomputeFiltered(resetPage = true)
    }

    fun setSearchQuery(q: String) {
        _state.update { it.copy(searchQuery = q, currentPage = 1) }
        filterJob?.cancel()
        filterJob = viewModelScope.launch {
            delay(120)
            recomputeFiltered(resetPage = true)
        }
    }

    fun goToPage(page: Int) {
        _state.update { cur ->
            val maxP = maxOf(1, (cur.filteredIps.size + IPS_PER_PAGE - 1) / IPS_PER_PAGE)
            val safe = page.coerceIn(1, maxP)
            val from = (safe - 1) * IPS_PER_PAGE
            val to = minOf(from + IPS_PER_PAGE, cur.filteredIps.size)
            cur.copy(
                currentPage = safe,
                totalPages = maxP,
                pagedIps = if (from < to) cur.filteredIps.subList(from, to) else emptyList()
            )
        }
    }

    private fun recomputeFiltered(resetPage: Boolean = false) {
        val snap = _state.value
        val items = snap.stats.items
        val filter = snap.filter
        val sort = snap.sort
        val q = snap.searchQuery.trim().lowercase()
        val geo = snap.geoMap
        val top150 = snap.settings.top150Only
        val requestedPage = if (resetPage) 1 else snap.currentPage

        viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                var list = if (top150 && items.size > 150) {
                    val logins = items.filter { it.ok > 0 }
                    val rest = items.filter { it.ok == 0L }.sortedByDescending { it.score }
                    (logins + rest).take(maxOf(150, logins.size))
                } else {
                    items
                }

                list = when (filter) {
                    IpFilter.ALL -> list
                    IpFilter.LOGINS -> list.filter { it.ok > 0 }
                    IpFilter.PROBES -> list.filter { it.fails > 0 && it.ok == 0L }
                    IpFilter.USERS -> list.filter { it.userCount > 0 || it.users.isNotEmpty() }
                }

                if (q.isNotEmpty()) {
                    list = list.filter { x ->
                        x.ip.lowercase().contains(q) ||
                            x.users.any { it.lowercase().contains(q) } ||
                            (geo[x.ip]?.searchableText()?.contains(q) == true)
                    }
                }

                when (sort) {
                    IpSort.RECENT -> list.sortedWith(
                        compareByDescending<IpEntry> { it.lastSeen }.thenByDescending { it.score }
                    )
                    IpSort.ACTIVITY -> list.sortedWith(
                        compareByDescending<IpEntry> { it.ok > 0 }.thenByDescending { it.score }
                    )
                }
            }
            val maxP = maxOf(1, (result.size + IPS_PER_PAGE - 1) / IPS_PER_PAGE)
            val safe = requestedPage.coerceIn(1, maxP)
            val from = (safe - 1) * IPS_PER_PAGE
            val to = minOf(from + IPS_PER_PAGE, result.size)
            val slice = if (from < to) result.subList(from, to) else emptyList()
            _state.update {
                it.copy(
                    filteredIps = result,
                    pagedIps = slice,
                    currentPage = safe,
                    totalPages = maxP
                )
            }
        }
    }

    fun requestGeoLookup(ip: String) {
        val clean = canonIp(ip)
        if (clean.isBlank() || isPrivateIp(clean)) return
        if (_state.value.geoMap.containsKey(clean)) return
        synchronized(geoRequested) {
            if (!geoRequested.add(clean)) return
        }
        viewModelScope.launch {
            val info = repo.fetchGeoIpWho(clean) ?: return@launch
            var updatedMap: Map<String, GeoInfo>? = null
            _state.update { cur ->
                val m = cur.geoMap.toMutableMap()
                m[clean] = info
                updatedMap = m
                cur.copy(geoMap = m)
            }
            updatedMap?.let { repo.saveLocalGeoCache(it) }
        }
    }

    fun copyIp(ip: String) {
        val cm = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("IP", ip))
        toast("Copied $ip")
    }

    fun setShowingSettings(show: Boolean) {
        _state.update { it.copy(showingSettings = show) }
        if (show) {
            viewModelScope.launch {
                val ss = repo.loadSettingsStatus()
                val (ipWl, ispWl, blk) = repo.loadSecurityLists()
                _state.update {
                    it.copy(
                        settings = ss.settings,
                        settingsStatus = ss,
                        ipWhitelist = ipWl,
                        ispWhitelist = ispWl,
                        blockedIps = blk
                    )
                }
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        repo.setThemeMode(mode)
        _state.update { it.copy(themeMode = mode) }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val next = transform(_state.value.settings)
        val prevTop = _state.value.settings.top150Only
        _state.update { it.copy(settings = next) }
        if (next.top150Only != prevTop) recomputeFiltered(resetPage = true)
        viewModelScope.launch {
            if (repo.saveSettings(next)) {
                val ss = repo.loadSettingsStatus()
                _state.update { it.copy(settingsStatus = ss, settings = ss.settings) }
                toast("Settings saved")
            } else {
                toast("Failed to save settings")
            }
        }
    }

    fun saveAbuseKey(key: String) {
        viewModelScope.launch {
            if (repo.saveAbuseApiKey(key)) {
                val ss = repo.loadSettingsStatus()
                _state.update { it.copy(settingsStatus = ss) }
                toast("AbuseIPDB API key saved")
            } else {
                toast("Invalid API key format (20–256 chars)")
            }
        }
    }

    fun removeAbuseKey() {
        viewModelScope.launch {
            if (repo.removeAbuseApiKey()) {
                val ss = repo.loadSettingsStatus()
                _state.update { it.copy(settingsStatus = ss) }
                toast("AbuseIPDB API key removed")
            } else {
                toast("Failed to remove key")
            }
        }
    }

    fun addIpWhitelist(raw: String) {
        val ip = canonIp(raw)
        if (!isValidIp(ip)) { toast("Invalid IPv4/IPv6 address"); return }
        if (_state.value.blockedIps.contains(ip)) { toast("Unblock this IP before whitelisting"); return }
        if (_state.value.ipWhitelist.contains(ip)) { toast("IP already whitelisted"); return }
        val next = _state.value.ipWhitelist + ip
        viewModelScope.launch {
            val lines = listOf("# VD Dropbear IP Whitelist (one exact IPv4/IPv6 per line)") + next.sorted()
            if (repo.writeLinesBase64(RootRepository.IP_WHITELIST_FILE, lines)) {
                _state.update { it.copy(ipWhitelist = next) }
                toast("Whitelisted $ip")
            } else {
                toast("Failed to save IP whitelist")
            }
        }
    }

    fun removeIpWhitelist(raw: String) {
        val ip = canonIp(raw)
        if (!_state.value.ipWhitelist.contains(ip)) return
        val next = _state.value.ipWhitelist - ip
        viewModelScope.launch {
            val lines = listOf("# VD Dropbear IP Whitelist (one exact IPv4/IPv6 per line)") + next.sorted()
            if (repo.writeLinesBase64(RootRepository.IP_WHITELIST_FILE, lines)) {
                _state.update { it.copy(ipWhitelist = next) }
                toast("Removed $ip from whitelist")
            } else {
                toast("Failed to update IP whitelist")
            }
        }
    }

    fun toggleWhitelistIp(ip: String) {
        if (_state.value.ipWhitelist.contains(canonIp(ip))) removeIpWhitelist(ip)
        else addIpWhitelist(ip)
    }

    fun addIspWhitelist(raw: String) {
        val pat = sanitizeIspEntry(raw)
        if (pat.length < 2) { toast("Enter at least 2 valid characters"); return }
        if (_state.value.ispWhitelist.any { it.equals(pat, ignoreCase = true) }) {
            toast("ISP entry already exists")
            return
        }
        val next = _state.value.ispWhitelist + pat
        viewModelScope.launch {
            val lines = listOf("# VD Dropbear ISP/Country Whitelist") + next
            if (repo.writeLinesBase64(RootRepository.ISP_WHITELIST_FILE, lines)) {
                _state.update { it.copy(ispWhitelist = next) }
                toast("Added ISP: $pat")
            } else {
                toast("Failed to save ISP whitelist")
            }
        }
    }

    fun removeIspWhitelist(index: Int) {
        val cur = _state.value.ispWhitelist
        if (index !in cur.indices) return
        val removed = cur[index]
        val next = cur.filterIndexed { i, _ -> i != index }
        viewModelScope.launch {
            val lines = listOf("# VD Dropbear ISP/Country Whitelist") + next
            if (repo.writeLinesBase64(RootRepository.ISP_WHITELIST_FILE, lines)) {
                _state.update { it.copy(ispWhitelist = next) }
                toast("Removed ISP: $removed")
            } else {
                toast("Failed to update ISP whitelist")
            }
        }
    }

    fun toggleBlockIp(raw: String) {
        val ip = canonIp(raw)
        if (!isValidIp(ip)) { toast("Invalid IP address"); return }
        if (isPrivateIp(ip)) { toast("Refusing to block private/LAN IP"); return }
        val isBlk = _state.value.blockedIps.contains(ip)
        if (!isBlk && _state.value.ipWhitelist.contains(ip)) {
            toast("Remove from whitelist before blocking")
            return
        }
        val next = if (isBlk) _state.value.blockedIps - ip else _state.value.blockedIps + ip
        viewModelScope.launch {
            val r = repo.toggleBlockIp(ip, isBlk, next)
            if (r.isSuccess) {
                _state.update { it.copy(blockedIps = next) }
                toast(if (isBlk) "Unblocked $ip" else "Blocked $ip (persistent)")
            } else {
                toast(r.exceptionOrNull()?.message ?: "Firewall update failed")
            }
        }
    }

    fun unblockAllIps() {
        val cur = _state.value.blockedIps
        if (cur.isEmpty()) { toast("No IPs are blocked"); return }
        viewModelScope.launch {
            if (repo.unblockAllIps(cur)) {
                _state.update { it.copy(blockedIps = emptySet()) }
                toast("Unblocked all IPs")
            } else {
                toast("Failed to unblock all IPs")
            }
        }
    }

    private fun buildDefaultComment(ip: String): String {
        val item = _state.value.stats.items.firstOrNull { it.ip == ip }
            ?: return "Unauthorized SSH connection attempts detected by Dropbear honeypot."
        val parts = mutableListOf("SSH honeypot: ${item.conns} conn")
        if (item.fails > 0) parts.add("${item.fails} failed/probe")
        if (item.ok > 0) parts.add("${item.ok} login")
        var msg = parts.joinToString(", ")
        if (item.users.isNotEmpty()) msg += ". Users: ${item.users.take(6).joinToString(", ")}"
        return msg.take(220)
    }

    fun openAbuseCheck(rawIp: String) {
        val ip = canonIp(rawIp)
        val cached = _state.value.abuseMap[ip]
        val comment = buildDefaultComment(ip)
        if (cached != null) {
            _state.update {
                it.copy(
                    abuseModal = AbuseModalState(
                        ip = ip,
                        loading = false,
                        info = cached,
                        defaultComment = comment
                    )
                )
            }
            return
        }
        fetchAbuse(ip, comment)
    }

    fun recheckAbuseIp(ip: String) {
        fetchAbuse(canonIp(ip), buildDefaultComment(canonIp(ip)))
    }

    private fun fetchAbuse(ip: String, comment: String) {
        val reqId = ++abuseReqSeq
        _state.update {
            it.copy(
                abuseModal = AbuseModalState(
                    ip = ip,
                    loading = true,
                    info = it.abuseMap[ip],
                    defaultComment = comment
                )
            )
        }
        viewModelScope.launch {
            val res = repo.checkAbuseIp(ip)
            res.onSuccess { info ->
                if (info == null) {
                    if (reqId == abuseReqSeq && _state.value.abuseModal?.ip == ip) {
                        _state.update {
                            it.copy(abuseModal = it.abuseModal?.copy(loading = false, noKey = true))
                        }
                    }
                    return@onSuccess
                }
                _state.update { cur ->
                    val nextMap = cur.abuseMap.toMutableMap().apply { put(ip, info) }
                    val modal = if (reqId == abuseReqSeq && cur.abuseModal?.ip == ip) {
                        cur.abuseModal.copy(loading = false, info = info, error = null, noKey = false)
                    } else cur.abuseModal
                    cur.copy(abuseMap = nextMap, abuseModal = modal)
                }
            }.onFailure { err ->
                if (reqId == abuseReqSeq && _state.value.abuseModal?.ip == ip) {
                    _state.update {
                        it.copy(
                            abuseModal = it.abuseModal?.copy(
                                loading = false,
                                error = err.message ?: "AbuseIPDB check failed"
                            )
                        )
                    }
                }
            }
        }
    }

    fun reportAbuseIp(rawIp: String, categories: List<Int>, comment: String) {
        val ip = canonIp(rawIp)
        if (categories.isEmpty()) {
            toast("Select at least one category")
            return
        }
        val reqId = ++abuseReqSeq
        val prev = _state.value.abuseMap[ip]
        _state.update {
            it.copy(abuseModal = it.abuseModal?.copy(reporting = true, error = null, notice = null))
        }
        viewModelScope.launch {
            val res = repo.reportAbuseIp(
                ip = ip,
                categories = categories,
                comment = comment.trim().ifBlank { "SSH brute-force detected by Dropbear honeypot." },
                previous = prev
            )
            res.onSuccess { updated ->
                // Always persist & toast even if the user closed the modal while the POST was in flight
                _state.update { cur ->
                    val nextMap = cur.abuseMap.toMutableMap().apply { put(ip, updated) }
                    val modal = if (reqId == abuseReqSeq && cur.abuseModal?.ip == ip) {
                        cur.abuseModal.copy(
                            reporting = false,
                            info = updated,
                            notice = "Reported $ip to AbuseIPDB! New score: ${updated.score}%."
                        )
                    } else cur.abuseModal
                    cur.copy(abuseMap = nextMap, abuseModal = modal)
                }
                toast("Reported $ip (${updated.score}%)")
            }.onFailure { err ->
                val msg = err.message ?: "Report failed"
                if (reqId == abuseReqSeq && _state.value.abuseModal?.ip == ip) {
                    _state.update {
                        it.copy(
                            abuseModal = it.abuseModal?.copy(
                                reporting = false,
                                noKey = msg == "NO_KEY",
                                error = if (msg == "NO_KEY") null else msg
                            )
                        )
                    }
                } else {
                    toast("Report failed: $msg")
                }
            }
        }
    }

    fun closeAbuseModal() {
        _state.update { it.copy(abuseModal = null) }
    }

    fun onKillSwitchClick() {
        if (_state.value.ksArmed) {
            viewModelScope.launch {
                if (repo.disarmKillSwitch()) {
                    _state.update { it.copy(ksArmed = false, pendingShutdown = null) }
                    val cur = _state.value
                    DropbearStatsWidget.saveAndPush(
                        getApplication(), cur.dropbearRunning && cur.watcherRunning, false,
                        cur.stats.totalConns, cur.stats.uniqueIps, cur.stats.totalFails, cur.stats.totalLogins
                    )
                    toast("Kill-switch disarmed")
                } else {
                    toast("Failed to disarm kill-switch")
                }
            }
        } else {
            _state.update { it.copy(showArmConfirm = true) }
        }
    }

    fun dismissArmConfirm() {
        _state.update { it.copy(showArmConfirm = false) }
    }

    fun confirmArmKillSwitch() {
        _state.update { it.copy(showArmConfirm = false) }
        val delaySec = _state.value.ksDelay
        viewModelScope.launch {
            val base = repo.armKillSwitch(delaySec)
            if (base != null) {
                _state.update { it.copy(ksArmed = true, ksBaseline = base) }
                val cur = _state.value
                DropbearStatsWidget.saveAndPush(
                    getApplication(), cur.dropbearRunning && cur.watcherRunning, true,
                    cur.stats.totalConns, cur.stats.uniqueIps, cur.stats.totalFails, cur.stats.totalLogins
                )
                toast("Kill-switch armed (baseline: $base)")
            } else {
                toast("Failed to arm kill-switch")
            }
        }
    }

    fun setKillSwitchDelay(seconds: Int) {
        _state.update { it.copy(ksDelay = seconds) }
        viewModelScope.launch {
            repo.setKillSwitchDelay(seconds)
            toast("Shutdown delay set to ${seconds}s")
        }
    }

    fun cancelPendingShutdown() {
        viewModelScope.launch {
            if (repo.cancelPendingShutdown()) {
                _state.update { it.copy(pendingShutdown = null) }
                toast("Shutdown cancelled & Wi-Fi restored")
            }
        }
    }

    fun requestClearLogs() {
        _state.update { it.copy(showClearConfirm = true) }
    }

    fun dismissClearConfirm() {
        _state.update { it.copy(showClearConfirm = false) }
    }

    fun confirmClearLogs() {
        _state.update { it.copy(showClearConfirm = false) }
        viewModelScope.launch {
            repo.clearAllLogs()
            lastAuthMeta = "0|0"
            lastStatsMeta = "0|0"
            _state.update {
                it.copy(
                    stats = StatsSnapshot(),
                    filteredIps = emptyList(),
                    pagedIps = emptyList(),
                    currentPage = 1,
                    totalPages = 1,
                    feedLines = emptyList(),
                    offendingLines = emptyList(),
                    logBytes = 0L,
                    ksBaseline = 0L
                )
            }
            toast("Logs & caches cleared")
        }
    }

    fun rebuildCacheNow() {
        viewModelScope.launch {
            waitForBackgroundBuild(alreadyLocked = false)
            val snap = repo.loadStatsCache(freshNoCache = false)
            if (snap != null) {
                _state.update { it.copy(stats = snap) }
                recomputeFiltered()
            }
            val ss = repo.loadSettingsStatus()
            _state.update { it.copy(settingsStatus = ss) }
            toast("Cache rebuilt")
        }
    }

    fun purgeCaches() {
        viewModelScope.launch {
            repo.purgeCaches()
            lastStatsMeta = ""
            val ss = repo.loadSettingsStatus()
            _state.update { it.copy(settingsStatus = ss) }
            toast("Caches purged")
        }
    }
}
