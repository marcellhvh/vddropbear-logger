package io.github.marcellhvh.vddropbear.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
    val maxScore = remember(state.filteredIps, state.stats.items) {
        maxOf(1L, state.stats.items.maxOfOrNull { it.score } ?: 1L)
    }

    if (isM3) {
        val scheme = MaterialTheme.colorScheme
        Scaffold(
            containerColor = scheme.surface,
            topBar = {
                M3TopBar(state = state, vm = vm)
            },
            bottomBar = {
                NavigationBar(containerColor = scheme.surfaceContainer) {
                    MainTab.entries.forEach { tab ->
                        val icon = when (tab) {
                            MainTab.IPS -> Icons.Rounded.Public
                            MainTab.FEED -> Icons.Rounded.Terminal
                            MainTab.LOGINS -> Icons.Rounded.Security
                        }
                        val badgeTxt = when (tab) {
                            MainTab.IPS -> formatCompact(state.stats.uniqueIps)
                            MainTab.FEED -> "${state.feedLines.size}"
                            MainTab.LOGINS -> "${state.offendingLines.size}"
                        }
                        NavigationBarItem(
                            selected = state.tab == tab,
                            onClick = { vm.setTab(tab) },
                            icon = {
                                BadgedBox(
                                    badge = {
                                        if (badgeTxt != "0") {
                                            Badge { Text(badgeTxt, fontSize = 9.sp) }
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(c.bg)
                .statusBarsPadding()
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun M3TopBar(state: MainUiState, vm: MainViewModel) {
    val scheme = MaterialTheme.colorScheme
    val c = LocalVdColors.current
    val healthy = state.dropbearRunning && state.watcherRunning

    TopAppBar(
        windowInsets = WindowInsets(0, 0, 0, 0),
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = scheme.surfaceContainer
        ),
        modifier = Modifier
            .background(scheme.surfaceContainer)
            .statusBarsPadding(),
        title = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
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
    Column(modifier = modifier) {
        if (state.isBuildingCache) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (isM3) MaterialTheme.colorScheme.surfaceContainerHigh else c.card)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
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
            PendingShutdownBanner(
                pending = pend,
                onCancel = { vm.cancelPendingShutdown() }
            )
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
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 24.dp),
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
                            } else if (state.filteredIps.isEmpty()) {
                                item(key = "empty_ips") {
                                    EmptyCard(
                                        if (state.stats.items.isEmpty()) "No SSH connection events logged yet."
                                        else "No IPs match the current search/filter.",
                                        isM3 = isM3
                                    )
                                }
                            } else {
                                items(
                                    items = state.filteredIps,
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
                            }
                        }

                        MainTab.FEED -> {
                            if (state.feedLines.isEmpty()) {
                                item(key = "empty_feed") { EmptyCard("Live auth feed is empty.", isM3 = isM3) }
                            } else {
                                items(
                                    items = state.feedLines.mapIndexed { idx, line -> idx to line },
                                    key = { "f_${it.first}" }
                                ) { (_, line) ->
                                    RawLogCard(line = line, isM3 = isM3, isLogin = line.contains("succeeded for"))
                                }
                            }
                        }

                        MainTab.LOGINS -> {
                            if (state.offendingLines.isEmpty()) {
                                item(key = "empty_logins") {
                                    EmptyCard("No login events recorded yet (/sdcard/vddropbear-offending-ips.log).", isM3 = isM3)
                                }
                            } else {
                                items(
                                    items = state.offendingLines.mapIndexed { idx, line -> idx to line },
                                    key = { "l_${it.first}" }
                                ) { (_, line) ->
                                    val alert = line.contains("UNAUTHORIZED")
                                    RawLogCard(line = line, isM3 = isM3, isLogin = !alert, isAlert = alert)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/* =========================== MATERIAL 3 COMPONENTS =========================== */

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
            shape = RoundedCornerShape(50),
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
                text = "${state.filteredIps.size} shown",
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp)
            )
            Box {
                AssistChip(
                    onClick = { sortMenu = true },
                    label = { Text("Sort: ${state.sort.label}", maxLines = 1, fontSize = 12.sp) },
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

/* =========================== CYBER DARK COMPONENTS =========================== */

@Composable
private fun CyberTopHeaderBar(state: MainUiState, vm: MainViewModel) {
    val c = LocalVdColors.current
    val healthy = state.dropbearRunning && state.watcherRunning

    Surface(color = c.card, tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.accent.copy(alpha = 0.14f))
                        .border(1.dp, c.accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = c.accent, modifier = Modifier.size(19.dp))
                }
                Spacer(Modifier.width(9.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(if (healthy) c.green else c.red))
                        Spacer(Modifier.width(6.dp))
                        Text("Dropbear", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(formatBytes(state.logBytes), color = c.accent, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace)
                        Text(state.lastSyncTime, color = c.textDim, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
                    }
                }
                val liveColor = if (state.autoRefresh) c.green else c.textDim
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(liveColor.copy(alpha = 0.12f))
                        .border(1.dp, liveColor.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .clickable { vm.toggleAutoRefresh() }
                        .padding(horizontal = 9.dp, vertical = 6.dp)
                ) {
                    Text(if (state.autoRefresh) "Live 4s" else "Paused", color = liveColor, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(4.dp))
                IconButton(onClick = { vm.manualRefresh() }, modifier = Modifier.size(34.dp)) {
                    if (state.isRefreshing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = c.accent)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = c.accent, modifier = Modifier.size(20.dp))
                    }
                }
                IconButton(onClick = { vm.setShowingSettings(true) }, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(19.dp))
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(c.red.copy(alpha = 0.10f))
                        .border(1.dp, c.red.copy(alpha = 0.40f), RoundedCornerShape(9.dp))
                        .clickable { vm.requestClearLogs() }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Text("Clear", color = c.red, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.border))
        }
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
            .background(c.red.copy(alpha = 0.2f))
            .border(1.dp, c.red.copy(alpha = 0.6f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Warning, contentDescription = null, tint = c.red, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("WI-FI CUT — SHUTDOWN IN ${left}s", color = c.red, fontWeight = FontWeight.ExtraBold, fontSize = 12.5.sp)
            Text("IP: ${pending.ip} (${pending.user})", color = MaterialTheme.colorScheme.onSurface, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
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
        CyberStatTile("PROBES", formatCompact(s.totalFails), c.red, Modifier.weight(1f))
        CyberStatTile("LOGINS", formatCompact(s.totalLogins), c.green, Modifier.weight(1f))
    }
}

@Composable
private fun CyberStatTile(label: String, value: String, color: Color, modifier: Modifier) {
    val c = LocalVdColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(c.card)
            .border(1.dp, c.border, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 11.dp)
    ) {
        Text(value, color = color, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text(label, color = c.textDim, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun CyberKillSwitchCard(state: MainUiState, vm: MainViewModel) {
    val c = LocalVdColors.current
    val armed = state.ksArmed
    val statusColor = if (armed) c.red else c.green
    var delayMenuOpen by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(c.card)
            .border(1.dp, if (armed) c.red.copy(alpha = 0.45f) else c.border, RoundedCornerShape(16.dp))
            .padding(horizontal = 13.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Kill-Switch", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(statusColor.copy(alpha = 0.14f))
                        .border(1.dp, statusColor.copy(alpha = 0.45f), RoundedCornerShape(99.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(if (armed) "ARMED" else "DISARMED", color = statusColor, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                if (armed) "Baseline: ${state.ksBaseline} • Cuts Wi-Fi & powers off in ${state.ksDelay}s"
                else "Off • Logs unauthorized logins without shutdown",
                color = c.textDim,
                fontSize = 11.5.sp
            )
        }
        Spacer(Modifier.width(8.dp))
        Box {
            OutlinedButton(
                onClick = { delayMenuOpen = true },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, c.border),
                modifier = Modifier.height(36.dp)
            ) { Text("${state.ksDelay}s", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface) }
            DropdownMenu(expanded = delayMenuOpen, onDismissRequest = { delayMenuOpen = false }) {
                listOf(3, 5, 10, 15, 30).forEach { sec ->
                    DropdownMenuItem(text = { Text("${sec}s delay") }, onClick = { delayMenuOpen = false; vm.setKillSwitchDelay(sec) })
                }
            }
        }
        Spacer(Modifier.width(6.dp))
        Button(
            onClick = { vm.onKillSwitchClick() },
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (armed) c.green.copy(alpha = 0.16f) else c.red.copy(alpha = 0.16f),
                contentColor = if (armed) c.green else c.red
            ),
            border = BorderStroke(1.dp, (if (armed) c.green else c.red).copy(alpha = 0.45f)),
            modifier = Modifier.height(36.dp)
        ) { Text(if (armed) "Disarm" else "Arm", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun CyberTabsRow(active: MainTab, ipCount: Long, feedCount: Int, loginCount: Int, onSelect: (MainTab) -> Unit) {
    val c = LocalVdColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(c.card)
            .border(1.dp, c.border, RoundedCornerShape(13.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        CyberTabItem(MainTab.IPS, formatCompact(ipCount), active == MainTab.IPS, Modifier.weight(1f)) { onSelect(MainTab.IPS) }
        CyberTabItem(MainTab.FEED, "$feedCount", active == MainTab.FEED, Modifier.weight(1f)) { onSelect(MainTab.FEED) }
        CyberTabItem(MainTab.LOGINS, "$loginCount", active == MainTab.LOGINS, Modifier.weight(1f)) { onSelect(MainTab.LOGINS) }
    }
}

@Composable
private fun CyberTabItem(tab: MainTab, count: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalVdColors.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) c.accent.copy(alpha = 0.14f) else Color.Transparent)
            .border(1.dp, if (selected) c.accent.copy(alpha = 0.45f) else Color.Transparent, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(tab.label, color = if (selected) c.accent else c.textDim, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Spacer(Modifier.width(5.dp))
        Text(count, color = if (selected) c.accent else c.textDim, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun CyberIpControls(state: MainUiState, vm: MainViewModel) {
    val c = LocalVdColors.current
    var sortMenu by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = { vm.setSearchQuery(it) },
            placeholder = { Text("Search IP, username, country or ISP...", fontSize = 13.sp, color = c.textDim) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = c.textDim, modifier = Modifier.size(18.dp)) },
            trailingIcon = {
                if (state.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { vm.setSearchQuery("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = c.textDim, modifier = Modifier.size(17.dp))
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(13.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = c.card,
                unfocusedContainerColor = c.card,
                focusedBorderColor = c.accent.copy(alpha = 0.65f),
                unfocusedBorderColor = c.border
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IpFilter.entries.forEach { flt ->
                    val sel = state.filter == flt
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(if (sel) c.accent.copy(alpha = 0.16f) else c.card)
                            .border(1.dp, if (sel) c.accent.copy(alpha = 0.55f) else c.border, RoundedCornerShape(99.dp))
                            .clickable { vm.setFilter(flt) }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) { Text(flt.label, color = if (sel) c.accent else c.textDim, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold) }
                }
            }
            Spacer(Modifier.width(6.dp))
            Box {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.card)
                        .border(1.dp, c.border, RoundedCornerShape(10.dp))
                        .clickable { sortMenu = true }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) { Text(state.sort.label, color = MaterialTheme.colorScheme.onSurface, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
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
        else -> "${entry.conns} conn" to c.accent
    }
    val borderColor = when {
        isBlocked -> c.red.copy(alpha = 0.55f)
        entry.ok > 0 -> c.green.copy(alpha = 0.40f)
        else -> c.border
    }
    val barPct = (entry.score.toFloat() / maxScore.toFloat()).coerceIn(0.05f, 1f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .background(c.card)
            .border(1.dp, borderColor, RoundedCornerShape(15.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f).clickable(onClick = onCopy)) {
                Text(entry.ip, color = MaterialTheme.colorScheme.onSurface, fontSize = 15.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy IP", tint = c.textDim, modifier = Modifier.size(13.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                if (isBlocked) TinyBadge("BLOCKED", c.red) else if (isWhitelisted) TinyBadge("WL", c.green)
                TinyBadge(badgeText, badgeColor)
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(99.dp)).background(c.chipBg)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(barPct)
                    .fillMaxHeight()
                    .background(Brush.horizontalGradient(if (entry.ok > 0) listOf(c.green, c.accent) else listOf(c.amber, c.red)))
            )
        }
        if (priv) {
            Text("Local / Private Network", color = c.textDim, fontSize = 11.5.sp)
        } else if (geo != null) {
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Public, contentDescription = null, tint = c.accent, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(geo.locationLine().ifBlank { "Unknown location" }, color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                val detail = geo.detailLine()
                if (detail.isNotBlank()) {
                    Text(detail, color = c.textDim, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        } else {
            Text("Resolving location...", color = c.textDim, fontSize = 11.sp)
        }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            FlowRow(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                if (entry.users.isEmpty()) {
                    Text("no username (banner scan)", color = c.textDim, fontSize = 11.sp, fontStyle = FontStyle.Italic)
                } else {
                    entry.users.take(6).forEach { u ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(c.amber.copy(alpha = 0.12f))
                                .border(1.dp, c.amber.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) { Text(u, color = c.amber, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace, maxLines = 1) }
                    }
                    val extra = entry.userCount - entry.users.take(6).size
                    if (extra > 0) Text("+$extra", color = c.textDim, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(entry.lastSeen, color = c.textDim, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
        }
        if (!priv) {
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                val (aLabel, aColor) = if (abuse != null) {
                    val col = when {
                        abuse.score >= 50 -> c.red
                        abuse.score >= 15 -> c.amber
                        else -> c.green
                    }
                    "Abuse ${abuse.score}%" to col
                } else "AbuseDB" to c.textDim
                ActionChip(aLabel, aColor, tinted = abuse != null, onClick = onAbuseClick)
                ActionChip(if (isBlocked) "Unblock" else "Block", if (isBlocked) c.red else MaterialTheme.colorScheme.onSurface, tinted = isBlocked, onClick = onBlockClick)
                ActionChip(if (isWhitelisted) "Whitelisted" else "Whitelist", if (isWhitelisted) c.green else MaterialTheme.colorScheme.onSurface, tinted = isWhitelisted, onClick = onWhitelistClick)
            }
        }
    }
}

@Composable
private fun TinyBadge(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(99.dp))
            .background(color.copy(alpha = 0.13f))
            .border(1.dp, color.copy(alpha = 0.40f), RoundedCornerShape(99.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) { Text(text, color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
}

@Composable
private fun ActionChip(label: String, color: Color, tinted: Boolean, onClick: () -> Unit) {
    val c = LocalVdColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (tinted) color.copy(alpha = 0.14f) else c.chipBg)
            .border(1.dp, if (tinted) color.copy(alpha = 0.45f) else c.chipBorder, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) { Text(label, color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun RawLogCard(line: String, isM3: Boolean, isLogin: Boolean = false, isAlert: Boolean = false) {
    val c = LocalVdColors.current
    val scheme = MaterialTheme.colorScheme
    val col = when {
        isAlert -> c.red
        isLogin -> c.green
        else -> scheme.onSurface
    }
    if (isM3) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = if (isAlert) scheme.errorContainer else scheme.surfaceContainerLow)
        ) {
            Text(line, color = if (isAlert) scheme.onErrorContainer else col, fontSize = 11.sp, fontFamily = FontFamily.Monospace, lineHeight = 15.sp, modifier = Modifier.padding(12.dp))
        }
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(c.card)
                .border(1.dp, if (isAlert) c.red.copy(alpha = 0.45f) else c.border, RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Text(line, color = col, fontSize = 11.sp, fontFamily = FontFamily.Monospace, lineHeight = 15.sp)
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
            Text("Root Access Required", color = MaterialTheme.colorScheme.onSurface, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(
                "Grant superuser permission to VD Dropbear in APatch, KernelSU, or Magisk to read /data/adb logs and manage firewall rules.",
                color = c.textDim,
                fontSize = 13.sp
            )
            Button(onClick = onRetry) { Text("Retry Root Check") }
        }
    }
}
