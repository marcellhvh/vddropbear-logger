package io.github.marcellhvh.vddropbear.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.marcellhvh.vddropbear.data.AbuseInfo
import io.github.marcellhvh.vddropbear.data.GeoInfo
import io.github.marcellhvh.vddropbear.data.IpEntry
import io.github.marcellhvh.vddropbear.data.IpFilter
import io.github.marcellhvh.vddropbear.data.IpSort
import io.github.marcellhvh.vddropbear.data.MainTab
import io.github.marcellhvh.vddropbear.data.MainUiState
import io.github.marcellhvh.vddropbear.data.PendingShutdown
import io.github.marcellhvh.vddropbear.data.ThemeMode
import io.github.marcellhvh.vddropbear.data.formatBadgeCount
import io.github.marcellhvh.vddropbear.data.formatBytes
import io.github.marcellhvh.vddropbear.data.formatCompact
import io.github.marcellhvh.vddropbear.data.isPrivateIp
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    state: MainUiState,
    vm: MainViewModel
) {
    val c = LocalVdColors.current
    val isM3 = state.themeMode == ThemeMode.MATERIAL_YOU
    val maxScore = remember(state.stats.items) {
        maxOf(1L, state.stats.items.maxOfOrNull { it.score } ?: 1L)
    }

    if (isM3) {
        val scheme = MaterialTheme.colorScheme
        Scaffold(
            containerColor = scheme.surface,
            topBar = { M3TopBar(state = state, vm = vm) },
            bottomBar = {
                NavigationBar(containerColor = scheme.surfaceContainer) {
                    MainTab.entries.forEach { tab ->
                        val icon = when (tab) {
                            MainTab.IPS -> Icons.Rounded.Public
                            MainTab.FEED -> Icons.Rounded.Terminal
                            MainTab.LOGINS -> Icons.Rounded.Security
                        }
                        val badgeTxt = when (tab) {
                            MainTab.IPS -> formatBadgeCount(state.stats.uniqueIps)
                            MainTab.FEED -> state.feedLines.size.toString()
                            MainTab.LOGINS -> state.offendingLines.size.toString()
                        }
                        NavigationBarItem(
                            selected = state.tab == tab,
                            onClick = { vm.setTab(tab) },
                            icon = {
                                BadgedBox(
                                    badge = {
                                        if (badgeTxt != "0") {
                                            Badge { Text(badgeTxt, fontSize = 9.sp, maxLines = 1) }
                                        }
                                    }
                                ) {
                                    Icon(icon, contentDescription = tab.label)
                                }
                            },
                            label = { Text(tab.label, maxLines = 1) }
                        )
                    }
                }
            }
        ) { innerPad ->
            DashboardBody(
                state = state,
                vm = vm,
                maxScore = maxScore,
                isM3 = true,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPad)
            )
        }
    } else {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(c.bg)
        ) {
            // Exact WebUI top radial glows (cyan top-center + violet top-right)
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x1C38BDF8), Color.Transparent),
                        center = Offset(size.width * 0.5f, 0f),
                        radius = size.width * 0.95f
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x14A78BFA), Color.Transparent),
                        center = Offset(size.width * 0.95f, size.height * 0.05f),
                        radius = size.width * 0.65f
                    )
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
            ) {
                CyberTopHeaderBar(state = state, vm = vm)
                DashboardBody(
                    state = state,
                    vm = vm,
                    maxScore = maxScore,
                    isM3 = false,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun M3TopBar(state: MainUiState, vm: MainViewModel) {
    val scheme = MaterialTheme.colorScheme
    val c = LocalVdColors.current
    val healthy = state.dropbearRunning && state.watcherRunning

    TopAppBar(
        windowInsets = WindowInsets(0, 0, 0, 0),
        colors = TopAppBarDefaults.topAppBarColors(containerColor = scheme.surfaceContainer),
        modifier = Modifier
            .background(scheme.surfaceContainer)
            .statusBarsPadding(),
        title = {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (healthy) c.green else scheme.error)
                    )
                    Text(
                        text = "Dropbear",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
                Text(
                    text = "${formatBytes(state.logBytes)} • ${state.lastSyncTime}",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant
                )
            }
        },
        actions = {
            SuggestionChip(
                onClick = { vm.toggleAutoRefresh() },
                label = {
                    Text(
                        if (state.autoRefresh) "Live" else "Paused",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                },
                shape = RoundedCornerShape(50),
                modifier = Modifier.height(32.dp)
            )
            Spacer(Modifier.width(4.dp))
            FilledTonalIconButton(
                onClick = { vm.manualRefresh() },
                modifier = Modifier.size(36.dp)
            ) {
                if (state.isRefreshing) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", modifier = Modifier.size(19.dp))
                }
            }
            IconButton(onClick = { vm.setShowingSettings(true) }) {
                Icon(Icons.Rounded.Settings, contentDescription = "Settings")
            }
            IconButton(onClick = { vm.requestClearLogs() }) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Clear logs", tint = scheme.error)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DashboardBody(
    state: MainUiState,
    vm: MainViewModel,
    maxScore: Long,
    isM3: Boolean,
    modifier: Modifier
) {
    val c = LocalVdColors.current
    val listState = rememberLazyListState()

    // Scroll cleanly to top of list when flipping pages
    LaunchedEffect(state.currentPage) {
        if (listState.firstVisibleItemIndex > 2) {
            listState.animateScrollToItem(2)
        }
    }

    Column(modifier = modifier) {
        if (state.isBuildingCache) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (isM3) MaterialTheme.colorScheme.surfaceContainerHigh else c.card)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = state.buildProgressText.ifBlank { "Indexing log..." },
                        color = if (isM3) MaterialTheme.colorScheme.primary else c.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${state.buildProgressPct}%",
                        color = c.textDim,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { (state.buildProgressPct / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(99.dp))
                )
            }
        }

        state.pendingShutdown?.let { pend ->
            PendingShutdownBanner(pending = pend, onCancel = { vm.cancelPendingShutdown() })
        }

        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { vm.manualRefresh() },
            modifier = Modifier.weight(1f)
        ) {
            if (state.initialLoading && state.stats.items.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = c.accent)
                        Spacer(Modifier.height(14.dp))
                        Text("Loading Dropbear telemetry...", color = c.textDim, fontSize = 13.sp)
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(if (isM3) 12.dp else 10.dp)
                ) {
                    item(key = "stats_grid") {
                        if (isM3) M3StatsGrid(state) else CyberStatsGrid(state)
                    }

                    item(key = "killswitch_card") {
                        if (isM3) M3KillSwitchCard(state, vm) else CyberKillSwitchCard(state, vm)
                    }

                    if (!isM3) {
                        item(key = "tabs_bar") {
                            CyberTabsRow(
                                active = state.tab,
                                ipCount = state.stats.uniqueIps,
                                feedCount = state.feedLines.size,
                                loginCount = state.offendingLines.size,
                                onSelect = { vm.setTab(it) }
                            )
                        }
                    }

                    when (state.tab) {
                        MainTab.IPS -> {
                            item(key = "controls") {
                                if (isM3) M3IpControls(state, vm) else CyberIpControls(state, vm)
                            }
                            if (state.errorMessage != null) {
                                item(key = "err") { EmptyCard(state.errorMessage, isM3 = isM3, isError = true) }
                            } else if (state.pagedIps.isEmpty()) {
                                item(key = "empty_ips") {
                                    EmptyCard(
                                        if (state.stats.items.isEmpty()) "No SSH connection events logged yet."
                                        else "No IPs match the current search/filter.",
                                        isM3 = isM3
                                    )
                                }
                            } else {
                                if (state.totalPages > 1) {
                                    item(key = "pager_top") {
                                        PagerBar(
                                            currentPage = state.currentPage,
                                            totalPages = state.totalPages,
                                            totalMatched = state.filteredIps.size,
                                            isM3 = isM3,
                                            onPrev = { vm.goToPage(state.currentPage - 1) },
                                            onNext = { vm.goToPage(state.currentPage + 1) }
                                        )
                                    }
                                }
                                items(
                                    items = state.pagedIps,
                                    key = { it.ip },
                                    contentType = { "ip_card" }
                                ) { entry ->
                                    if (isM3) {
                                        M3IpCard(
                                            entry = entry,
                                            maxScore = maxScore,
                                            geo = state.geoMap[entry.ip],
                                            abuse = state.abuseMap[entry.ip],
                                            isBlocked = state.blockedIps.contains(entry.ip),
                                            isWhitelisted = state.ipWhitelist.contains(entry.ip),
                                            onRequestGeo = { vm.requestGeoLookup(entry.ip) },
                                            onCopy = { vm.copyIp(entry.ip) },
                                            onAbuseClick = { vm.openAbuseCheck(entry.ip) },
                                            onBlockClick = { vm.toggleBlockIp(entry.ip) },
                                            onWhitelistClick = { vm.toggleWhitelistIp(entry.ip) }
                                        )
                                    } else {
                                        CyberIpCard(
                                            entry = entry,
                                            maxScore = maxScore,
                                            geo = state.geoMap[entry.ip],
                                            abuse = state.abuseMap[entry.ip],
                                            isBlocked = state.blockedIps.contains(entry.ip),
                                            isWhitelisted = state.ipWhitelist.contains(entry.ip),
                                            onRequestGeo = { vm.requestGeoLookup(entry.ip) },
                                            onCopy = { vm.copyIp(entry.ip) },
                                            onAbuseClick = { vm.openAbuseCheck(entry.ip) },
                                            onBlockClick = { vm.toggleBlockIp(entry.ip) },
                                            onWhitelistClick = { vm.toggleWhitelistIp(entry.ip) }
                                        )
                                    }
                                }
                                if (state.totalPages > 1) {
                                    item(key = "pager_bottom") {
                                        PagerBar(
                                            currentPage = state.currentPage,
                                            totalPages = state.totalPages,
                                            totalMatched = state.filteredIps.size,
                                            isM3 = isM3,
                                            onPrev = { vm.goToPage(state.currentPage - 1) },
                                            onNext = { vm.goToPage(state.currentPage + 1) }
                                        )
                                    }
                                }
                            }
                        }

                        MainTab.FEED -> {
                            if (state.feedLines.isEmpty()) {
                                item(key = "empty_feed") { EmptyCard("Live auth feed is empty.", isM3 = isM3) }
                            } else if (isM3) {
                                items(
                                    items = state.feedLines.mapIndexed { idx, line -> idx to line },
                                    key = { "f_${it.first}" }
                                ) { (_, line) ->
                                    M3RawLogCard(line = line, isLogin = line.contains("succeeded for"))
                                }
                            } else {
                                item(key = "feed_container") {
                                    CyberLogContainer(lines = state.feedLines, isOffending = false)
                                }
                            }
                        }

                        MainTab.LOGINS -> {
                            if (state.offendingLines.isEmpty()) {
                                item(key = "empty_logins") {
                                    EmptyCard("No login events recorded yet (/sdcard/vddropbear-offending-ips.log).", isM3 = isM3)
                                }
                            } else if (isM3) {
                                items(
                                    items = state.offendingLines.mapIndexed { idx, line -> idx to line },
                                    key = { "l_${it.first}" }
                                ) { (_, line) ->
                                    val alert = line.contains("UNAUTHORIZED")
                                    M3RawLogCard(line = line, isLogin = !alert, isAlert = alert)
                                }
                            } else {
                                item(key = "logins_container") {
                                    CyberLogContainer(lines = state.offendingLines, isOffending = true)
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
private fun PagerBar(
    currentPage: Int,
    totalPages: Int,
    totalMatched: Int,
    isM3: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit
) {
    val c = LocalVdColors.current
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isM3) {
            FilledTonalButton(
                onClick = onPrev,
                enabled = currentPage > 1,
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = Modifier.height(38.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Prev", fontSize = 12.sp)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Page $currentPage of $totalPages",
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSurface
                )
                Text(
                    text = "%,d IPs".format(totalMatched),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant
                )
            }
            FilledTonalButton(
                onClick = onNext,
                enabled = currentPage < totalPages,
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = Modifier.height(38.dp)
            ) {
                Text("Next", fontSize = 12.sp)
                Spacer(Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
            }
        } else {
            CyberPagerButton(text = "← Prev", enabled = currentPage > 1, onClick = onPrev)
            Text(
                text = "Page $currentPage / $totalPages • %,d IPs".format(totalMatched),
                color = c.textDim,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )
            CyberPagerButton(text = "Next →", enabled = currentPage < totalPages, onClick = onNext)
        }
    }
}

@Composable
private fun CyberPagerButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    val c = LocalVdColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(c.card)
            .border(1.dp, if (enabled) c.borderStrong else c.border, RoundedCornerShape(10.dp))
            .alpha(if (enabled) 1f else 0.4f)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = c.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

/* =========================== MATERIAL 3 (GOOGLE SPEC) =========================== */

@Composable
private fun M3StatsGrid(state: MainUiState) {
    val scheme = MaterialTheme.colorScheme
    val s = state.stats
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            M3StatCard("Connections", formatCompact(s.totalConns), scheme.primaryContainer, scheme.onPrimaryContainer, Modifier.weight(1f))
            M3StatCard("Unique IPs", formatCompact(s.uniqueIps), scheme.tertiaryContainer, scheme.onTertiaryContainer, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            M3StatCard("Probes / Fails", formatCompact(s.totalFails), scheme.errorContainer, scheme.onErrorContainer, Modifier.weight(1f))
            M3StatCard("Successful Logins", formatCompact(s.totalLogins), scheme.secondaryContainer, scheme.onSecondaryContainer, Modifier.weight(1f))
        }
    }
}

@Composable
private fun M3StatCard(label: String, value: String, bg: Color, fg: Color, modifier: Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = bg)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(text = value, color = fg, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 1)
            Spacer(Modifier.height(2.dp))
            Text(text = label, color = fg.copy(alpha = 0.8f), style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun M3KillSwitchCard(state: MainUiState, vm: MainViewModel) {
    val scheme = MaterialTheme.colorScheme
    val armed = state.ksArmed
    val bg = if (armed) scheme.errorContainer else scheme.surfaceContainerHigh
    val fg = if (armed) scheme.onErrorContainer else scheme.onSurface
    var delayMenuOpen by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = bg)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = if (armed) scheme.error else scheme.primary,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (armed) Icons.Rounded.Warning else Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = if (armed) scheme.onError else scheme.onPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (armed) "Kill-Switch Armed" else "Kill-Switch Disarmed",
                        color = fg,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (armed) "Baseline ${state.ksBaseline} • Cuts Wi-Fi & shuts down in ${state.ksDelay}s"
                        else "Logs unauthorized logins without powering off",
                        color = fg.copy(alpha = 0.78f),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(modifier = Modifier.weight(1f)) {
                    FilledTonalButton(
                        onClick = { delayMenuOpen = true },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Delay: ${state.ksDelay}s")
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    DropdownMenu(expanded = delayMenuOpen, onDismissRequest = { delayMenuOpen = false }) {
                        listOf(3, 5, 10, 15, 30).forEach { sec ->
                            DropdownMenuItem(
                                text = { Text("${sec}s delay") },
                                onClick = { delayMenuOpen = false; vm.setKillSwitchDelay(sec) }
                            )
                        }
                    }
                }
                Button(
                    onClick = { vm.onKillSwitchClick() },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (armed) scheme.surface else scheme.error,
                        contentColor = if (armed) scheme.onSurface else scheme.onError
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (armed) "Disarm" else "Arm", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun M3IpControls(state: MainUiState, vm: MainViewModel) {
    val scheme = MaterialTheme.colorScheme
    var sortMenu by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TextField(
            value = state.searchQuery,
            onValueChange = { vm.setSearchQuery(it) },
            placeholder = { Text("Search IP, username, country or ISP…") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (state.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { vm.setSearchQuery("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = scheme.surfaceContainerHigh,
                unfocusedContainerColor = scheme.surfaceContainerHigh,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IpFilter.entries.forEach { flt ->
                val sel = state.filter == flt
                FilterChip(
                    selected = sel,
                    onClick = { vm.setFilter(flt) },
                    label = { Text(flt.label, maxLines = 1) },
                    leadingIcon = if (sel) {
                        { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    } else null,
                    shape = RoundedCornerShape(50)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "%,d IPs matched".format(state.filteredIps.size),
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp)
            )
            Box {
                AssistChip(
                    onClick = { sortMenu = true },
                    label = { Text(state.sort.label, maxLines = 1, fontSize = 12.sp) },
                    trailingIcon = { Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    shape = RoundedCornerShape(50)
                )
                DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                    IpSort.entries.forEach { s ->
                        DropdownMenuItem(
                            text = { Text(s.label) },
                            onClick = { sortMenu = false; vm.setSort(s) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun M3IpCard(
    entry: IpEntry,
    maxScore: Long,
    geo: GeoInfo?,
    abuse: AbuseInfo?,
    isBlocked: Boolean,
    isWhitelisted: Boolean,
    onRequestGeo: () -> Unit,
    onCopy: () -> Unit,
    onAbuseClick: () -> Unit,
    onBlockClick: () -> Unit,
    onWhitelistClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val c = LocalVdColors.current
    val priv = isPrivateIp(entry.ip)

    LaunchedEffect(entry.ip) {
        if (!priv && geo == null) onRequestGeo()
    }

    val containerBg = when {
        isBlocked -> scheme.errorContainer.copy(alpha = 0.55f)
        entry.ok > 0 -> scheme.secondaryContainer.copy(alpha = 0.55f)
        else -> scheme.surfaceContainerLow
    }

    val badgeText = when {
        priv -> if (entry.ok > 0) "LAN • ${entry.ok}" else "LAN"
        entry.ok > 0 -> "${entry.ok} login • ${entry.conns} conn"
        entry.fails > 0 -> "${entry.fails} probe • ${entry.conns} conn"
        else -> "${entry.conns} conn"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = containerBg)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f).clickable(onClick = onCopy)
                ) {
                    Text(
                        text = entry.ip,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(14.dp), tint = scheme.onSurfaceVariant)
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = when {
                        isBlocked -> scheme.error
                        entry.ok > 0 -> scheme.secondary
                        entry.fails > 0 -> scheme.errorContainer
                        else -> scheme.primaryContainer
                    }
                ) {
                    Text(
                        text = if (isBlocked) "BLOCKED" else badgeText,
                        color = when {
                            isBlocked -> scheme.onError
                            entry.ok > 0 -> scheme.onSecondary
                            entry.fails > 0 -> scheme.onErrorContainer
                            else -> scheme.onPrimaryContainer
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            LinearProgressIndicator(
                progress = { (entry.score.toFloat() / maxScore.toFloat()).coerceIn(0.04f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(50)),
                color = if (entry.ok > 0) c.green else scheme.primary,
                trackColor = scheme.surfaceContainerHighest
            )

            if (priv) {
                Text("Local / Private Network", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            } else if (geo != null) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = geo.locationLine().ifBlank { "Unknown location" },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val detail = geo.detailLine()
                    if (detail.isNotBlank()) {
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                Text("Resolving location…", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (entry.users.isEmpty()) {
                    Text(
                        "no username (banner scan)",
                        style = MaterialTheme.typography.bodySmall,
                        fontStyle = FontStyle.Italic,
                        color = scheme.onSurfaceVariant
                    )
                } else {
                    entry.users.take(6).forEach { u ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = scheme.surfaceContainerHighest
                        ) {
                            Text(
                                text = u,
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    val extra = entry.userCount - entry.users.take(6).size
                    if (extra > 0) {
                        Text("+$extra", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                    }
                }
            }

            Text(
                text = entry.lastSeen,
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                fontFamily = FontFamily.Monospace
            )

            if (!priv) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val abuseLabel = if (abuse != null) "Abuse ${abuse.score}%" else "AbuseDB"
                    AssistChip(
                        onClick = onAbuseClick,
                        label = { Text(abuseLabel, fontSize = 11.5.sp) },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.height(34.dp),
                        colors = if (abuse != null && abuse.score >= 50) {
                            AssistChipDefaults.assistChipColors(
                                containerColor = scheme.errorContainer,
                                labelColor = scheme.onErrorContainer
                            )
                        } else AssistChipDefaults.assistChipColors()
                    )
                    FilledTonalButton(
                        onClick = onBlockClick,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier.height(34.dp),
                        colors = if (isBlocked) ButtonDefaults.filledTonalButtonColors(
                            containerColor = scheme.error,
                            contentColor = scheme.onError
                        ) else ButtonDefaults.filledTonalButtonColors()
                    ) {
                        Text(if (isBlocked) "Unblock" else "Block", fontSize = 11.5.sp)
                    }
                    OutlinedButton(
                        onClick = onWhitelistClick,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text(if (isWhitelisted) "Whitelisted" else "Whitelist", fontSize = 11.5.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun M3RawLogCard(line: String, isLogin: Boolean = false, isAlert: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    val c = LocalVdColors.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = if (isAlert) scheme.errorContainer else scheme.surfaceContainerLow)
    ) {
        Text(
            text = line,
            color = when {
                isAlert -> scheme.onErrorContainer
                isLogin -> c.green
                else -> scheme.onSurface
            },
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            lineHeight = 15.sp,
            modifier = Modifier.padding(12.dp)
        )
    }
}

/* =========================== CYBER DARK (1:1 WEBUI PORT) =========================== */

@Composable
private fun CyberTopHeaderBar(state: MainUiState, vm: MainViewModel) {
    val c = LocalVdColors.current
    val healthy = state.dropbearRunning && state.watcherRunning

    val pulseTransition = rememberInfiniteTransition(label = "dotPulse")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (healthy) 0.45f else 1f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "alpha"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(c.bg)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Exact WebUI brand-icon: 30dp, 9dp radius, cyan->violet gradient
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(c.accent.copy(alpha = 0.22f), c.purple.copy(alpha = 0.16f))
                        )
                    )
                    .border(1.dp, c.accent.copy(alpha = 0.35f), RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = c.accent, modifier = Modifier.size(16.dp))
            }

            Spacer(Modifier.width(9.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .alpha(dotAlpha)
                            .clip(CircleShape)
                            .background(if (healthy) c.green else c.red)
                    )
                    Text("Dropbear", color = c.text, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
                }
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Exact WebUI size-pill
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(c.accent.copy(alpha = 0.14f))
                            .border(1.dp, c.accent.copy(alpha = 0.25f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    ) {
                        Text(formatBytes(state.logBytes), color = c.accent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace)
                    }
                    Text(state.lastSyncTime, color = c.muted, fontSize = 10.sp)
                }
            }

            // Live 4s pill
            val liveColor = if (state.autoRefresh) c.green else c.textDim
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (state.autoRefresh) c.green.copy(alpha = 0.14f) else c.card)
                    .border(1.dp, if (state.autoRefresh) c.green.copy(alpha = 0.45f) else c.border, RoundedCornerShape(10.dp))
                    .clickable { vm.toggleAutoRefresh() }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(if (state.autoRefresh) "Live 4s" else "Paused", color = liveColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }

            Spacer(Modifier.width(6.dp))

            // Exact WebUI primary blue gradient refresh button
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF0EA5E9), Color(0xFF0284C7))))
                    .border(1.dp, c.accent.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                    .clickable { vm.manualRefresh() },
                contentAlignment = Alignment.Center
            ) {
                if (state.isRefreshing) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = Color.White)
                } else {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }

            Spacer(Modifier.width(6.dp))

            // Exact WebUI bordered dark settings icon button
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.card)
                    .border(1.dp, c.border, RoundedCornerShape(10.dp))
                    .clickable { vm.setShowingSettings(true) },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = c.text, modifier = Modifier.size(16.dp))
            }

            Spacer(Modifier.width(6.dp))

            // Exact WebUI danger clear button
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.card)
                    .border(1.dp, c.red.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                    .clickable { vm.requestClearLogs() }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text("Clear", color = c.red, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.border))
    }
}

@Composable
private fun PendingShutdownBanner(pending: PendingShutdown, onCancel: () -> Unit) {
    val c = LocalVdColors.current
    var nowEpoch by remember { mutableLongStateOf(System.currentTimeMillis() / 1000L) }
    LaunchedEffect(pending.targetEpoch) {
        while (true) {
            nowEpoch = System.currentTimeMillis() / 1000L
            delay(1000)
        }
    }
    val left = (pending.targetEpoch - nowEpoch).coerceAtLeast(0L)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.horizontalGradient(listOf(c.red.copy(alpha = 0.24f), c.red.copy(alpha = 0.12f))))
            .border(1.dp, c.red.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("WI-FI CUT — SHUTDOWN IN ${left}s", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
            Text("IP: ${pending.ip} (${pending.user})", color = Color(0xFFFECDD3), fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        }
        Button(
            onClick = onCancel,
            colors = ButtonDefaults.buttonColors(containerColor = c.green, contentColor = Color(0xFF052016)),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
        ) { Text("Cancel", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun CyberStatsGrid(state: MainUiState) {
    val c = LocalVdColors.current
    val s = state.stats
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CyberStatTile("CONNECTIONS", formatCompact(s.totalConns), c.accent, Modifier.weight(1f))
        CyberStatTile("UNIQUE IPs", formatCompact(s.uniqueIps), c.purple, Modifier.weight(1f))
        CyberStatTile("PROBES / FAIL", formatCompact(s.totalFails), c.red, Modifier.weight(1f))
        CyberStatTile("LOGINS", formatCompact(s.totalLogins), c.green, Modifier.weight(1f))
    }
}

@Composable
private fun CyberStatTile(label: String, value: String, color: Color, modifier: Modifier) {
    val c = LocalVdColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(c.card)
            .border(1.dp, c.border, RoundedCornerShape(14.dp))
    ) {
        // Exact WebUI .stat::before 2dp colored top accent stripe
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(color.copy(alpha = 0.75f))
                .align(Alignment.TopCenter)
        )
        Column(modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 11.dp, bottom = 10.dp)) {
            Text(value, color = color, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
            Spacer(Modifier.height(4.dp))
            Text(label, color = c.muted, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.45.sp, maxLines = 2, lineHeight = 11.5.sp, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun CyberKillSwitchCard(state: MainUiState, vm: MainViewModel) {
    val c = LocalVdColors.current
    val armed = state.ksArmed
    val statusColor = if (armed) c.red else c.green
    var delayMenuOpen by remember { mutableStateOf(false) }

    val cardBrush = if (armed) {
        Brush.linearGradient(listOf(c.red.copy(alpha = 0.12f), c.card.copy(alpha = 0.95f)))
    } else {
        SolidColor(c.card)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardBrush)
            .border(1.dp, if (armed) c.red.copy(alpha = 0.55f) else c.border, RoundedCornerShape(14.dp))
            .padding(horizontal = 13.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("Kill-Switch", color = c.text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(statusColor.copy(alpha = 0.14f))
                        .border(1.dp, statusColor.copy(alpha = if (armed) 0.45f else 0.35f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(if (armed) "ARMED" else "DISARMED", color = statusColor, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.5.sp)
                }
            }
            Spacer(Modifier.height(3.dp))
            Text(
                if (armed) "Baseline: ${state.ksBaseline} • Cuts Wi-Fi & shuts down in ${state.ksDelay}s on non-whitelisted login"
                else "Off • Logs unauthorized logins without shutdown",
                color = c.textDim,
                fontSize = 11.sp,
                lineHeight = 14.5.sp
            )
        }
        Spacer(Modifier.width(8.dp))
        Box {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.card)
                    .border(1.dp, c.border, RoundedCornerShape(10.dp))
                    .clickable { delayMenuOpen = true }
                    .padding(horizontal = 9.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${state.ksDelay}s", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.text)
                Spacer(Modifier.width(3.dp))
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = c.textDim, modifier = Modifier.size(14.dp))
            }
            DropdownMenu(expanded = delayMenuOpen, onDismissRequest = { delayMenuOpen = false }) {
                listOf(3, 5, 10, 15, 30).forEach { sec ->
                    DropdownMenuItem(text = { Text("${sec}s delay") }, onClick = { delayMenuOpen = false; vm.setKillSwitchDelay(sec) })
                }
            }
        }
        Spacer(Modifier.width(6.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background((if (armed) c.green else c.red).copy(alpha = 0.14f))
                .border(1.dp, (if (armed) c.green else c.red).copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                .clickable { vm.onKillSwitchClick() }
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Text(if (armed) "Disarm" else "Arm", color = if (armed) c.green else c.red, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun CyberTabsRow(active: MainTab, ipCount: Long, feedCount: Int, loginCount: Int, onSelect: (MainTab) -> Unit) {
    val c = LocalVdColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(c.card)
            .border(1.dp, c.border, RoundedCornerShape(14.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        CyberTabItem("Source IPs", formatCompact(ipCount), active == MainTab.IPS, Modifier.weight(1f)) { onSelect(MainTab.IPS) }
        CyberTabItem("Live Feed", "$feedCount", active == MainTab.FEED, Modifier.weight(1f)) { onSelect(MainTab.FEED) }
        CyberTabItem("Logins", "$loginCount", active == MainTab.LOGINS, Modifier.weight(1f)) { onSelect(MainTab.LOGINS) }
    }
}

@Composable
private fun CyberTabItem(label: String, count: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalVdColors.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) c.cardAlt else Color.Transparent)
            .border(1.dp, if (selected) c.accent.copy(alpha = 0.30f) else Color.Transparent, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = if (selected) c.accent else c.muted, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Spacer(Modifier.width(5.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(if (selected) c.accent.copy(alpha = 0.14f) else Color(0x2494A3B8))
                .padding(horizontal = 5.dp, vertical = 1.dp)
        ) {
            Text(count, color = if (selected) c.accent else c.textDim, fontSize = 9.5.sp, fontFamily = FontFamily.Monospace)
        }
    }
}

@Composable
private fun CyberIpControls(state: MainUiState, vm: MainViewModel) {
    val c = LocalVdColors.current
    var sortMenu by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Exact WebUI dark #0c121c search bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(c.inputBg)
                .border(1.dp, c.border, RoundedCornerShape(10.dp))
                .padding(horizontal = 11.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = c.muted, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (state.searchQuery.isEmpty()) {
                    Text("Search IP, username, country or ISP...", color = c.muted, fontSize = 12.5.sp)
                }
                BasicTextField(
                    value = state.searchQuery,
                    onValueChange = { vm.setSearchQuery(it) },
                    singleLine = true,
                    textStyle = TextStyle(color = c.text, fontSize = 12.5.sp),
                    cursorBrush = SolidColor(c.accent),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (state.searchQuery.isNotEmpty()) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Clear",
                    tint = c.muted,
                    modifier = Modifier.size(16.dp).clickable { vm.setSearchQuery("") }
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IpFilter.entries.forEach { flt ->
                val sel = state.filter == flt
                val pColor = when (flt) {
                    IpFilter.LOGINS -> c.green
                    IpFilter.PROBES -> c.red
                    else -> c.accent
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (sel) pColor.copy(alpha = 0.14f) else c.card)
                        .border(1.dp, if (sel) pColor.copy(alpha = 0.45f) else c.border, RoundedCornerShape(999.dp))
                        .clickable { vm.setFilter(flt) }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(flt.label, color = if (sel) pColor else c.textDim, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "%,d IPs • Page %d/%d".format(state.filteredIps.size, state.currentPage, state.totalPages),
                color = c.muted,
                fontSize = 10.5.sp,
                fontFamily = FontFamily.Monospace
            )
            Box {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.card)
                        .border(1.dp, c.border, RoundedCornerShape(10.dp))
                        .clickable { sortMenu = true }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(state.sort.label, color = c.text, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = c.textDim, modifier = Modifier.size(14.dp))
                }
                DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                    IpSort.entries.forEach { s ->
                        DropdownMenuItem(text = { Text(s.label) }, onClick = { sortMenu = false; vm.setSort(s) })
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CyberIpCard(
    entry: IpEntry,
    maxScore: Long,
    geo: GeoInfo?,
    abuse: AbuseInfo?,
    isBlocked: Boolean,
    isWhitelisted: Boolean,
    onRequestGeo: () -> Unit,
    onCopy: () -> Unit,
    onAbuseClick: () -> Unit,
    onBlockClick: () -> Unit,
    onWhitelistClick: () -> Unit
) {
    val c = LocalVdColors.current
    val priv = isPrivateIp(entry.ip)

    LaunchedEffect(entry.ip) {
        if (!priv && geo == null) onRequestGeo()
    }

    val (badgeText, badgeColor) = when {
        priv -> (if (entry.ok > 0) "LAN • ${entry.ok} login" else "LAN") to c.purple
        entry.ok > 0 -> "${entry.ok} login / ${entry.conns} conn" to c.green
        entry.fails > 0 -> "${entry.fails} probe / ${entry.conns} conn" to c.red
        else -> "${entry.conns} conn" to c.textDim
    }
    val borderColor = when {
        isBlocked -> Color(0x73F43F5E)
        entry.ok > 0 -> c.green.copy(alpha = 0.35f)
        else -> c.border
    }
    val bgBrush = when {
        isBlocked -> Brush.linearGradient(listOf(Color(0x14F43F5E), c.card))
        entry.ok > 0 -> Brush.linearGradient(listOf(c.green.copy(alpha = 0.06f), c.card))
        else -> SolidColor(c.card)
    }
    val barPct = (entry.score.toFloat() / maxScore.toFloat()).coerceIn(0.05f, 1f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bgBrush)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .padding(horizontal = 13.dp, vertical = 12.dp)
    ) {
        // Header row
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f).clickable(onClick = onCopy)) {
                Text(entry.ip, color = c.text, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy IP", tint = c.muted, modifier = Modifier.size(12.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                if (isBlocked) CyberBadge("BLOCKED", Color(0xFFFDA4AF), Color(0x33F43F5E), Color(0x80F43F5E))
                else if (isWhitelisted) CyberBadge("WL", c.green, c.green.copy(alpha = 0.14f), c.green.copy(alpha = 0.38f))
                CyberBadge(badgeText, badgeColor, badgeColor.copy(alpha = 0.14f), badgeColor.copy(alpha = 0.28f))
            }
        }

        // Activity bar
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color(0x1A94A3B8))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(barPct)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        Brush.horizontalGradient(
                            when {
                                entry.ok > 0 -> listOf(c.green, c.accent)
                                entry.fails > 0 -> listOf(c.amber, c.red)
                                else -> listOf(c.accent, c.purple)
                            }
                        )
                    )
            )
        }
        Spacer(Modifier.height(7.dp))

        // Geo row
        if (priv) {
            Text("Local / Private Network", color = c.textDim, fontSize = 11.5.sp)
        } else if (geo != null) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Public, contentDescription = null, tint = c.accent, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(geo.locationLine().ifBlank { "Unknown location" }, color = c.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                val detail = geo.detailLine()
                if (detail.isNotBlank()) {
                    Text("• $detail", color = c.muted, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        } else {
            Text("Resolving location...", color = c.muted, fontSize = 11.sp)
        }

        // Exact WebUI meta-row top divider
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
        Spacer(Modifier.height(8.dp))

        // Users + timestamp
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.SpaceBetween) {
            FlowRow(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (entry.users.isEmpty()) {
                    Text("no username (banner scan)", color = c.muted, fontSize = 10.5.sp, fontStyle = FontStyle.Italic)
                } else {
                    entry.users.take(6).forEach { u ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(c.amber.copy(alpha = 0.14f))
                                .border(1.dp, c.amber.copy(alpha = 0.22f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        ) { Text(u, color = c.amber, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace, maxLines = 1) }
                    }
                    val extra = entry.userCount - entry.users.take(6).size
                    if (extra > 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0x1F94A3B8))
                                .border(1.dp, c.border, RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        ) { Text("+$extra more", color = c.textDim, fontSize = 10.sp, fontFamily = FontFamily.Monospace) }
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(entry.lastSeen, color = c.muted, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
        }

        // Exact WebUI ip-actions top divider + compact 7dp buttons
        if (!priv) {
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0x1F94A3B8)))
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                val (aLabel, aColor, aBg, aBrd) = if (abuse != null) {
                    val col = when {
                        abuse.score >= 50 -> c.red
                        abuse.score >= 15 -> c.amber
                        else -> c.green
                    }
                    Quad("Abuse ${abuse.score}%", col, col.copy(alpha = 0.14f), col.copy(alpha = 0.35f))
                } else {
                    Quad("AbuseDB", c.textDim, c.cardAlt, c.border)
                }
                CyberActionBtn(aLabel, aColor, aBg, aBrd, onAbuseClick)
                CyberActionBtn(
                    if (isBlocked) "Unblock" else "Block",
                    if (isBlocked) Color(0xFFFDA4AF) else c.textDim,
                    if (isBlocked) Color(0x29F43F5E) else c.cardAlt,
                    if (isBlocked) Color(0x80F43F5E) else c.border,
                    onBlockClick
                )
                CyberActionBtn(
                    if (isWhitelisted) "Whitelisted" else "Whitelist",
                    if (isWhitelisted) c.green else c.textDim,
                    if (isWhitelisted) c.green.copy(alpha = 0.14f) else c.cardAlt,
                    if (isWhitelisted) c.green.copy(alpha = 0.42f) else c.border,
                    onWhitelistClick
                )
            }
        }
    }
}

private data class Quad(val label: String, val fg: Color, val bg: Color, val brd: Color)

@Composable
private fun CyberBadge(text: String, fg: Color, bg: Color, brd: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(1.dp, brd, RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) { Text(text, color = fg, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
}

@Composable
private fun CyberActionBtn(label: String, fg: Color, bg: Color, brd: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(bg)
            .border(1.dp, brd, RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) { Text(label, color = fg, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun CyberLogContainer(lines: List<String>, isOffending: Boolean) {
    val c = LocalVdColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(c.card)
            .border(1.dp, c.border, RoundedCornerShape(14.dp))
    ) {
        lines.forEachIndexed { idx, line ->
            val isOk = line.contains("succeeded for") || line.contains("WHITELISTED_OK")
            val isFail = line.contains("UNAUTHORIZED") || line.contains("Bad password") || line.contains("Exit before auth") || line.contains("nonexistent user")
            val barColor = when {
                isFail -> c.red
                isOk -> c.green
                isOffending -> c.accent
                else -> c.accent
            }
            val rowBg = when {
                isFail -> c.red.copy(alpha = 0.05f)
                isOk -> c.green.copy(alpha = 0.06f)
                else -> Color.Transparent
            }
            val txtColor = when {
                isFail -> Color(0xFFFFE4E6)
                isOk -> Color(0xFFD1FAE5)
                else -> Color(0xFFE0F2FE)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .background(rowBg)
            ) {
                Box(modifier = Modifier.width(3.dp).fillMaxHeight().background(barColor))
                Text(
                    text = line,
                    color = txtColor,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    lineHeight = 15.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
            if (idx < lines.lastIndex) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
            }
        }
    }
}

@Composable
private fun EmptyCard(text: String, isM3: Boolean, isError: Boolean = false) {
    val c = LocalVdColors.current
    val scheme = MaterialTheme.colorScheme
    if (isM3) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = if (isError) scheme.errorContainer else scheme.surfaceContainerLow)
        ) {
            Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(text, color = if (isError) scheme.onErrorContainer else scheme.onSurfaceVariant, fontSize = 13.sp)
            }
        }
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(c.card)
                .border(1.dp, if (isError) c.red.copy(alpha = 0.5f) else c.border, RoundedCornerShape(14.dp))
                .padding(22.dp),
            contentAlignment = Alignment.Center
        ) { Text(text, color = if (isError) c.red else c.textDim, fontSize = 12.5.sp) }
    }
}

@Composable
fun RootDeniedScreen(onRetry: () -> Unit) {
    val c = LocalVdColors.current
    Box(
        modifier = Modifier.fillMaxSize().background(c.bg).padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Rounded.Warning, contentDescription = null, tint = c.red, modifier = Modifier.size(48.dp))
            Text("Root Access Required", color = c.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(
                "Grant superuser permission to VD Dropbear in APatch, KernelSU, or Magisk to read /data/adb logs and manage firewall rules.",
                color = c.textDim,
                fontSize = 13.sp
            )
            Button(onClick = onRetry) { Text("Retry Root Check") }
        }
    }
}
