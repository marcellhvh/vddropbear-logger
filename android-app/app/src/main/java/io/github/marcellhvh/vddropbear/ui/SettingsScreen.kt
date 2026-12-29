package io.github.marcellhvh.vddropbear.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.marcellhvh.vddropbear.data.MainUiState
import io.github.marcellhvh.vddropbear.data.RootRepository
import io.github.marcellhvh.vddropbear.data.ThemeMode
import io.github.marcellhvh.vddropbear.data.formatBytes
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: MainUiState,
    vm: MainViewModel
) {
    val c = LocalVdColors.current
    val isM3 = state.themeMode == ThemeMode.MATERIAL_YOU
    val s = state.settings
    val ss = state.settingsStatus

    var apiKeyInput by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var wlIpInput by remember { mutableStateOf("") }
    var wlIspInput by remember { mutableStateOf("") }
    var intervalMenu by remember { mutableStateOf(false) }
    var unblockArmed by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isM3) MaterialTheme.colorScheme.surface else c.bg)
            .navigationBarsPadding()
    ) {
        if (isM3) {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .statusBarsPadding(),
                navigationIcon = {
                    IconButton(onClick = { vm.setShowingSettings(false) }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("Settings", fontWeight = FontWeight.SemiBold) }
            )
        } else {
            Surface(color = c.card, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { vm.setShowingSettings(false) }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Settings",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Appearance
            SectionCard(if (isM3) "Appearance" else "APPEARANCE", isM3 = isM3) {
                Text(
                    "Switch between the bordered Cyber Dark console look and native Material 3 tonal UI.",
                    color = c.textDim,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(10.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    ThemeMode.entries.forEachIndexed { idx, mode ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = ThemeMode.entries.size),
                            selected = state.themeMode == mode,
                            onClick = { vm.setThemeMode(mode) }
                        ) {
                            Text(mode.label, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Caching & Sync
            SectionCard(if (isM3) "Log Caching & Background Sync" else "LOG CACHING & BACKGROUND SYNC", isM3 = isM3) {
                ToggleRow(
                    title = "Stats & Summary Caching",
                    desc = "Store aggregated stats for instant app loads.",
                    checked = s.cacheEnabled,
                    onChecked = { v -> vm.updateSettings { it.copy(cacheEnabled = v) } }
                )
                ToggleRow(
                    title = "Persistent Fast-Format Log",
                    desc = "Compact pre-parsed cache (vddropbear-fast.log) with line cursor.",
                    checked = s.persistFastLog,
                    onChecked = { v -> vm.updateSettings { it.copy(persistFastLog = v, bgSyncEnabled = if (!v) false else it.bgSyncEnabled) } }
                )
                ToggleRow(
                    title = "Background Auto-Sync",
                    desc = "Periodically sync new log entries in the background.",
                    checked = s.bgSyncEnabled,
                    enabled = s.persistFastLog,
                    onChecked = { v -> vm.updateSettings { it.copy(bgSyncEnabled = v) } }
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Check interval", color = c.textDim, fontSize = 12.5.sp)
                    Box {
                        OutlinedButton(
                            onClick = { intervalMenu = true },
                            enabled = s.persistFastLog && s.bgSyncEnabled,
                            shape = RoundedCornerShape(9.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text("Every ${s.bgSyncInterval}s", fontSize = 12.sp)
                        }
                        DropdownMenu(expanded = intervalMenu, onDismissRequest = { intervalMenu = false }) {
                            listOf(30 to "30 sec", 60 to "1 min", 120 to "2 min", 300 to "5 min").forEach { (sec, lbl) ->
                                DropdownMenuItem(
                                    text = { Text(lbl) },
                                    onClick = {
                                        intervalMenu = false
                                        vm.updateSettings { it.copy(bgSyncInterval = sec) }
                                    }
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                ToggleRow(
                    title = "Limit to Top 150 IPs",
                    desc = "Off browses every cached IP in pages of 20.",
                    checked = s.top150Only,
                    onChecked = { v -> vm.updateSettings { it.copy(top150Only = v) } }
                )
            }

            // AbuseIPDB
            SectionCard(
                title = if (isM3) "AbuseIPDB API" else "ABUSEIPDB API",
                badge = if (ss.abuseConfigured) "Configured (••••${ss.abuseKeyLast4})" else "Not set",
                badgeOk = ss.abuseConfigured,
                isM3 = isM3
            ) {
                Text(
                    "Free v2 API key (1,000 checks & reports/day), stored locally with chmod 600.",
                    color = c.textDim,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        placeholder = {
                            Text(
                                if (ss.abuseConfigured) "Paste new key to replace" else "Paste AbuseIPDB key",
                                fontSize = 12.sp
                            )
                        },
                        singleLine = true,
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { showKey = !showKey },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Text(if (showKey) "Hide" else "Show", fontSize = 11.5.sp)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            vm.saveAbuseKey(apiKeyInput)
                            apiKeyInput = ""
                            showKey = false
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Save Key", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { vm.removeAbuseKey() },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, c.red.copy(alpha = 0.5f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = c.red)
                    ) {
                        Text("Remove Key", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(8.dp))
                ToggleRow(
                    title = "Auto-scan new IPs",
                    desc = "Cached: ${ss.abuseCachedCount} IPs • Today: ${ss.abuseQuotaToday}/${RootRepository.ABUSE_DAILY_CAP}",
                    checked = s.abuseAutoScan,
                    onChecked = { v -> vm.updateSettings { it.copy(abuseAutoScan = v) } }
                )
            }

            // Kill-Switch Whitelist
            SectionCard(if (isM3) "Kill-Switch Whitelist" else "KILL-SWITCH WHITELIST", isM3 = isM3) {
                Text(
                    "Exact IPs are checked first and always active. ISP / ASN matching is opt-in.",
                    color = c.textDim,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(8.dp))
                Text("Exact IP Whitelist", fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = wlIpInput,
                        onValueChange = { wlIpInput = it },
                        placeholder = { Text("203.0.113.10 or 2001:db8::1", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            vm.addIpWhitelist(wlIpInput)
                            wlIpInput = ""
                        },
                        shape = RoundedCornerShape(10.dp)
                    ) { Text("Add IP", fontSize = 12.sp) }
                }
                Spacer(Modifier.height(6.dp))
                if (state.ipWhitelist.isEmpty()) {
                    Text("No exact IPs whitelisted.", color = c.textDim, fontSize = 11.5.sp)
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.ipWhitelist.sorted().forEach { ip ->
                            RemovableChip(ip, isM3 = isM3) { vm.removeIpWhitelist(ip) }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                ToggleRow(
                    title = "Enable ISP / ASN Whitelist (Opt-in)",
                    desc = "Match full ISP names or exact ASN IDs (e.g. AS64496).",
                    checked = s.ispWhitelistEnabled,
                    onChecked = { v -> vm.updateSettings { it.copy(ispWhitelistEnabled = v) } }
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = wlIspInput,
                        onValueChange = { wlIspInput = it },
                        placeholder = { Text("e.g. AS64496 or Example Telecom", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            vm.addIspWhitelist(wlIspInput)
                            wlIspInput = ""
                        },
                        shape = RoundedCornerShape(10.dp)
                    ) { Text("Add", fontSize = 12.sp) }
                }
                Spacer(Modifier.height(6.dp))
                if (state.ispWhitelist.isEmpty()) {
                    Text("No ISP patterns configured.", color = c.textDim, fontSize = 11.5.sp)
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.ispWhitelist.forEachIndexed { idx, pat ->
                            RemovableChip(pat, isM3 = isM3) { vm.removeIspWhitelist(idx) }
                        }
                    }
                }
            }

            // Blocked IPs
            SectionCard(
                title = if (isM3) "Blocked IPs (Firewall)" else "BLOCKED IPS (FIREWALL)",
                badge = "${state.blockedIps.size}",
                badgeOk = state.blockedIps.isNotEmpty(),
                isM3 = isM3
            ) {
                Text(
                    "Persistent iptables/ip6tables DROP rules restored automatically on reboot.",
                    color = c.textDim,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(6.dp))
                if (state.blockedIps.isEmpty()) {
                    Text("No IPs manually blocked.", color = c.textDim, fontSize = 11.5.sp)
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.blockedIps.sorted().forEach { ip ->
                            RemovableChip(ip, isM3 = isM3) { vm.toggleBlockIp(ip) }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        if (!unblockArmed) {
                            unblockArmed = true
                        } else {
                            unblockArmed = false
                            vm.unblockAllIps()
                        }
                    },
                    enabled = state.blockedIps.isNotEmpty(),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, c.red.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = c.red),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (unblockArmed) "Tap again to confirm Unblock All" else "Unblock All", fontWeight = FontWeight.Bold)
                }
            }

            // Cache status
            SectionCard(if (isM3) "Cache Status" else "CACHE STATUS", isM3 = isM3) {
                val curStr = if (ss.fastLogBytes > 0) {
                    "${formatBytes(ss.fastLogBytes)} • Line %,d".format(ss.fastCursorLine)
                } else "Not built"
                val timeStr = if (ss.fastCursorEpoch > 0) {
                    val fmt = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault())
                    " • ${fmt.format(Instant.ofEpochSecond(ss.fastCursorEpoch))}"
                } else ""
                val syncStr = if (ss.syncPid.isNotBlank()) "Running (PID ${ss.syncPid})$timeStr" else "Stopped$timeStr"

                InfoRow("Stats / Summary Cache", "${formatBytes(ss.statsCacheBytes)} • ${formatBytes(ss.summaryCacheBytes)}")
                InfoRow("Fast Log Cache", curStr)
                InfoRow("Background Sync", syncStr)

                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { vm.rebuildCacheNow() },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) { Text("Rebuild Now", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    OutlinedButton(
                        onClick = { vm.purgeCaches() },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, c.red.copy(alpha = 0.5f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = c.red)
                    ) { Text("Purge Caches", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    badge: String? = null,
    badgeOk: Boolean = false,
    isM3: Boolean = false,
    content: @Composable () -> Unit
) {
    val c = LocalVdColors.current
    val inner: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                color = if (isM3) MaterialTheme.colorScheme.primary else c.textDim,
                fontSize = if (isM3) 12.sp else 10.5.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = if (isM3) 0.2.sp else 0.8.sp
            )
            if (badge != null) {
                val col = if (badgeOk) c.green else c.textDim
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(col.copy(alpha = 0.14f))
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                ) {
                    Text(badge, color = col, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        content()
    }

    if (isM3) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
        ) {
            Column(modifier = Modifier.padding(16.dp)) { inner() }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(c.card)
                .border(1.dp, c.border, RoundedCornerShape(16.dp))
                .padding(14.dp)
        ) { inner() }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    desc: String,
    checked: Boolean,
    enabled: Boolean = true,
    onChecked: (Boolean) -> Unit
) {
    val c = LocalVdColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else c.textDim,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(text = desc, color = c.textDim, fontSize = 11.5.sp)
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onChecked,
            enabled = enabled,
            thumbContent = if (checked) {
                {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                }
            } else null
        )
    }
}

@Composable
private fun RemovableChip(text: String, isM3: Boolean = false, onRemove: () -> Unit) {
    val c = LocalVdColors.current
    if (isM3) {
        InputChip(
            selected = false,
            onClick = onRemove,
            label = { Text(text, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace) },
            trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(14.dp)) },
            shape = RoundedCornerShape(50)
        )
    } else {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(99.dp))
                .background(c.chipBg)
                .border(1.dp, c.chipBorder, RoundedCornerShape(99.dp))
                .padding(start = 10.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = text,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 11.5.sp,
                fontFamily = FontFamily.Monospace
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Remove",
                tint = c.textDim,
                modifier = Modifier
                    .size(14.dp)
                    .clickable(onClick = onRemove)
            )
        }
    }
}

@Composable
private fun InfoRow(k: String, v: String) {
    val c = LocalVdColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(k, color = c.textDim, fontSize = 12.sp)
        Text(v, color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
    }
}
