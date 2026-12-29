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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
    val maxScore = remember(state.filteredIps, state.stats.items) {
        maxOf(1L, state.stats.items.maxOfOrNull { it.score } ?: 1L)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        TopHeaderBar(state = state, vm = vm)

        if (state.isBuildingCache) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.card)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = state.buildProgressText.ifBlank { "Indexing log..." },
                        color = c.accent,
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
                        .height(5.dp)
                        .clip(RoundedCornerShape(99.dp)),
                    color = c.accent,
                    trackColor = c.chipBg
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
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = c.accent)
                        Spacer(Modifier.height(14.dp))
                        Text("Loading Dropbear telemetry...", color = c.textDim, fontSize = 13.sp)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "stats_grid") {
                        StatsGrid(state = state)
                    }

                    item(key = "killswitch_card") {
                        KillSwitchCard(state = state, vm = vm)
                    }

                    item(key = "tabs_bar") {
                        TabsRow(
                            active = state.tab,
                            ipCount = state.stats.uniqueIps,
                            feedCount = state.feedLines.size,
                            loginCount = state.offendingLines.size,
                            onSelect = { vm.setTab(it) }
                        )
                    }

                    when (state.tab) {
                        MainTab.IPS -> {
                            item(key = "controls") {
                                IpControls(state = state, vm = vm)
                            }
                            if (state.errorMessage != null) {
                                item(key = "err") {
                                    EmptyCard(state.errorMessage, isError = true)
                                }
                            } else if (state.filteredIps.isEmpty()) {
                                item(key = "empty_ips") {
                                    EmptyCard(
                                        if (state.stats.items.isEmpty()) "No SSH connection events logged yet."
                                        else "No IPs match the current search/filter."
                                    )
                                }
                            } else {
                                items(
                                    items = state.filteredIps,
                                    key = { it.ip },
                                    contentType = { "ip_card" }
                                ) { entry ->
                                    IpCard(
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

                        MainTab.FEED -> {
                            if (state.feedLines.isEmpty()) {
                                item(key = "empty_feed") { EmptyCard("Live auth feed is empty.") }
                            } else {
                                items(
                                    items = state.feedLines.mapIndexed { idx, line -> idx to line },
                                    key = { "f_${it.first}" }
                                ) { (_, line) ->
                                    RawLogCard(line = line, isLogin = line.contains("succeeded for"))
                                }
                            }
                        }

                        MainTab.LOGINS -> {
                            if (state.offendingLines.isEmpty()) {
                                item(key = "empty_logins") {
                                    EmptyCard("No login events recorded yet (/sdcard/vddropbear-offending-ips.log).")
                                }
                            } else {
                                items(
                                    items = state.offendingLines.mapIndexed { idx, line -> idx to line },
                                    key = { "l_${it.first}" }
                                ) { (_, line) ->
                                    val alert = line.contains("UNAUTHORIZED")
                                    RawLogCard(line = line, isLogin = !alert, isAlert = alert)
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
private fun TopHeaderBar(state: MainUiState, vm: MainViewModel) {
    val c = LocalVdColors.current
    val healthy = state.dropbearRunning && state.watcherRunning

    Surface(
        color = c.card,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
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
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = c.accent,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Spacer(Modifier.width(9.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (healthy) c.green else c.red)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Dropbear",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            maxLines = 1
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = formatBytes(state.logBytes),
                            color = c.accent,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = state.lastSyncTime,
                            color = c.textDim,
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                // Live toggle pill
                val liveColor = if (state.autoRefresh) c.green else c.textDim
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(liveColor.copy(alpha = 0.12f))
                        .border(1.dp, liveColor.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .clickable { vm.toggleAutoRefresh() }
                        .padding(horizontal = 9.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (state.autoRefresh) "Live 4s" else "Paused",
                        color = liveColor,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.width(4.dp))

                IconButton(onClick = { vm.manualRefresh() }, modifier = Modifier.size(34.dp)) {
                    if (state.isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = c.accent
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh",
                            tint = c.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                IconButton(onClick = { vm.setShowingSettings(true) }, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(c.red.copy(alpha = 0.10f))
                        .border(1.dp, c.red.copy(alpha = 0.40f), RoundedCornerShape(9.dp))
                        .clickable { vm.requestClearLogs() }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Clear",
                        color = c.red,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(c.border)
            )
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
            Text(
                text = "WI-FI CUT — SHUTDOWN IN ${left}s",
                color = c.red,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 12.5.sp
            )
            Text(
                text = "IP: ${pending.ip} (${pending.user})",
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )
        }
        Button(
            onClick = onCancel,
            colors = ButtonDefaults.buttonColors(containerColor = c.green, contentColor = Color(0xFF052016)),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text("Cancel", fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun StatsGrid(state: MainUiState) {
    val c = LocalVdColors.current
    val s = state.stats
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StatTile("CONNECTIONS", formatCompact(s.totalConns), c.accent, Modifier.weight(1f))
        StatTile("UNIQUE IPs", formatCompact(s.uniqueIps), c.purple, Modifier.weight(1f))
        StatTile("PROBES", formatCompact(s.totalFails), c.red, Modifier.weight(1f))
        StatTile("LOGINS", formatCompact(s.totalLogins), c.green, Modifier.weight(1f))
    }
}

@Composable
private fun StatTile(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    val c = LocalVdColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(c.card)
            .border(1.dp, c.border, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 11.dp)
    ) {
        Text(
            text = value,
            color = color,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            color = c.textDim,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun KillSwitchCard(state: MainUiState, vm: MainViewModel) {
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
                Text(
                    text = "Kill-Switch",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(statusColor.copy(alpha = 0.14f))
                        .border(1.dp, statusColor.copy(alpha = 0.45f), RoundedCornerShape(99.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (armed) "ARMED" else "DISARMED",
                        color = statusColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (armed) "Baseline: ${state.ksBaseline} • Cuts Wi-Fi & powers off in ${state.ksDelay}s"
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
            ) {
                Text("${state.ksDelay}s", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
            }
            DropdownMenu(expanded = delayMenuOpen, onDismissRequest = { delayMenuOpen = false }) {
                listOf(3, 5, 10, 15, 30).forEach { sec ->
                    DropdownMenuItem(
                        text = { Text("${sec}s delay") },
                        onClick = {
                            delayMenuOpen = false
                            vm.setKillSwitchDelay(sec)
                        }
                    )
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
        ) {
            Text(if (armed) "Disarm" else "Arm", fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun TabsRow(
    active: MainTab,
    ipCount: Long,
    feedCount: Int,
    loginCount: Int,
    onSelect: (MainTab) -> Unit
) {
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
        TabItem(MainTab.IPS, formatCompact(ipCount), active == MainTab.IPS, Modifier.weight(1f)) { onSelect(MainTab.IPS) }
        TabItem(MainTab.FEED, "$feedCount", active == MainTab.FEED, Modifier.weight(1f)) { onSelect(MainTab.FEED) }
        TabItem(MainTab.LOGINS, "$loginCount", active == MainTab.LOGINS, Modifier.weight(1f)) { onSelect(MainTab.LOGINS) }
    }
}

@Composable
private fun TabItem(tab: MainTab, count: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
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
        Text(
            text = tab.label,
            color = if (selected) c.accent else c.textDim,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = count,
            color = if (selected) c.accent else c.textDim,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
private fun IpControls(state: MainUiState, vm: MainViewModel) {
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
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
                    ) {
                        Text(
                            text = flt.label,
                            color = if (sel) c.accent else c.textDim,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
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
                ) {
                    Text(
                        text = state.sort.label,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                    IpSort.entries.forEach { s ->
                        DropdownMenuItem(
                            text = { Text(s.label) },
                            onClick = {
                                sortMenu = false
                                vm.setSort(s)
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IpCard(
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

    val badgeText: String
    val badgeColor: Color
    when {
        priv -> {
            badgeText = if (entry.ok > 0) "LAN • ${entry.ok} login" else "LAN"
            badgeColor = c.purple
        }
        entry.ok > 0 -> {
            badgeText = "${entry.ok} login / ${entry.conns} conn"
            badgeColor = c.green
        }
        entry.fails > 0 -> {
            badgeText = "${entry.fails} probe / ${entry.conns} conn"
            badgeColor = c.red
        }
        else -> {
            badgeText = "${entry.conns} conn"
            badgeColor = c.accent
        }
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onCopy)
            ) {
                Text(
                    text = entry.ip,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = "Copy IP",
                    tint = c.textDim,
                    modifier = Modifier.size(13.dp)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                if (isBlocked) {
                    TinyBadge("BLOCKED", c.red)
                } else if (isWhitelisted) {
                    TinyBadge("WL", c.green)
                }
                TinyBadge(badgeText, badgeColor)
            }
        }

        // Activity meter
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(c.chipBg)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(barPct)
                    .fillMaxHeight()
                    .background(
                        Brush.horizontalGradient(
                            if (entry.ok > 0) listOf(c.green, c.accent)
                            else listOf(c.amber, c.red)
                        )
                    )
            )
        }

        // Geo row
        if (priv) {
            Text("Local / Private Network", color = c.textDim, fontSize = 11.5.sp)
        } else if (geo != null) {
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Public, contentDescription = null, tint = c.accent, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = geo.locationLine().ifBlank { "Unknown location" },
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val detail = geo.detailLine()
                if (detail.isNotBlank()) {
                    Text(
                        text = detail,
                        color = c.textDim,
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else {
            Text("Resolving location...", color = c.textDim, fontSize = 11.sp)
        }

        // Users + timestamp
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (entry.users.isEmpty()) {
                    Text(
                        text = "no username (banner scan)",
                        color = c.textDim,
                        fontSize = 11.sp,
                        fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                    )
                } else {
                    entry.users.take(6).forEach { u ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(c.amber.copy(alpha = 0.12f))
                                .border(1.dp, c.amber.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = u,
                                color = c.amber,
                                fontSize = 10.5.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1
                            )
                        }
                    }
                    val extra = entry.userCount - entry.users.take(6).size
                    if (extra > 0) {
                        Text("+$extra", color = c.textDim, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = entry.lastSeen,
                color = c.textDim,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace
            )
        }

        // Actions
        if (!priv) {
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                val (aLabel, aColor) = if (abuse != null) {
                    val col = when {
                        abuse.score >= 50 -> c.red
                        abuse.score >= 15 -> c.amber
                        else -> c.green
                    }
                    "Abuse ${abuse.score}%" to col
                } else {
                    "AbuseDB" to c.textDim
                }
                ActionChip(aLabel, aColor, tinted = abuse != null, onClick = onAbuseClick)
                ActionChip(
                    label = if (isBlocked) "Unblock" else "Block",
                    color = if (isBlocked) c.red else MaterialTheme.colorScheme.onSurface,
                    tinted = isBlocked,
                    onClick = onBlockClick
                )
                ActionChip(
                    label = if (isWhitelisted) "Whitelisted" else "Whitelist",
                    color = if (isWhitelisted) c.green else MaterialTheme.colorScheme.onSurface,
                    tinted = isWhitelisted,
                    onClick = onWhitelistClick
                )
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
    ) {
        Text(text = text, color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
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
    ) {
        Text(text = label, color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun RawLogCard(line: String, isLogin: Boolean = false, isAlert: Boolean = false) {
    val c = LocalVdColors.current
    val col = when {
        isAlert -> c.red
        isLogin -> c.green
        else -> MaterialTheme.colorScheme.onSurface
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(c.card)
            .border(1.dp, if (isAlert) c.red.copy(alpha = 0.45f) else c.border, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            text = line,
            color = col,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            lineHeight = 15.sp
        )
    }
}

@Composable
private fun EmptyCard(text: String, isError: Boolean = false) {
    val c = LocalVdColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(c.card)
            .border(1.dp, if (isError) c.red.copy(alpha = 0.5f) else c.border, RoundedCornerShape(14.dp))
            .padding(22.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (isError) c.red else c.textDim,
            fontSize = 12.5.sp
        )
    }
}

@Composable
fun RootDeniedScreen(onRetry: () -> Unit) {
    val c = LocalVdColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
            .padding(28.dp),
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
