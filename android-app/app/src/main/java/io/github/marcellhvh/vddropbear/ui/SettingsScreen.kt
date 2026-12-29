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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: MainUiState,
    vm: MainViewModel
) {
    val c = LocalVdColors.current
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
            .background(c.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Surface(color = c.card, modifier = Modifier.fillMaxWidth()) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { vm.setShowingSettings(false) }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "Settings",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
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
            SectionCard("APPEARANCE") {
                Text(
                    "Choose between the classic Cyber Dark layout or Material You dynamic colors.",
                    color = c.textDim,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        val sel = state.themeMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (sel) c.accent.copy(alpha = 0.16f) else c.chipBg)
                                .border(1.dp, if (sel) c.accent.copy(alpha = 0.55f) else c.border, RoundedCornerShape(10.dp))
                                .clickable { vm.setThemeMode(mode) }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode.label,
                                color = if (sel) c.accent else MaterialTheme.colorScheme.onSurface,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Caching & Sync
            SectionCard("LOG CACHING & BACKGROUND SYNC") {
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
                    desc = "Off shows every cached IP smoothly in native LazyColumn.",
                    checked = s.top150Only,
                    onChecked = { v -> vm.updateSettings { it.copy(top150Only = v) } }
                )
            }

            // AbuseIPDB
            SectionCard(
                title = "ABUSEIPDB API",
                badge = if (ss.abuseConfigured) "Configured (••••${ss.abuseKeyLast4})" else "Not set",
                badgeOk = ss.abuseConfigured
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
            SectionCard("KILL-SWITCH WHITELIST") {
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
                            RemovableChip(ip) { vm.removeIpWhitelist(ip) }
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
                            RemovableChip(pat) { vm.removeIspWhitelist(idx) }
                        }
                    }
                }
            }

            // Blocked IPs
            SectionCard(
                title = "BLOCKED IPS (FIREWALL)",
                badge = "${state.blockedIps.size}",
                badgeOk = state.blockedIps.isNotEmpty()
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
                            RemovableChip(ip) { vm.toggleBlockIp(ip) }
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
            SectionCard("CACHE STATUS") {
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
    content: @Composable () -> Unit
) {
    val c = LocalVdColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(c.card)
            .border(1.dp, c.border, RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                color = c.textDim,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp
            )
            if (badge != null) {
                val col = if (badgeOk) c.green else c.textDim
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(col.copy(alpha = 0.14f))
                        .border(1.dp, col.copy(alpha = 0.45f), RoundedCornerShape(99.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(badge, color = col, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        content()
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
        Switch(checked = checked, onCheckedChange = onChecked, enabled = enabled)
    }
}

@Composable
private fun RemovableChip(text: String, onRemove: () -> Unit) {
    val c = LocalVdColors.current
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
