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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.marcellhvh.vddropbear.data.AbuseModalState

@Composable
fun SafetyWarningDialog(secondsLeft: Int, onDismiss: () -> Unit) {
    val c = LocalVdColors.current
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = c.card,
            border = BorderStroke(1.dp, c.red.copy(alpha = 0.6f))
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = c.red, modifier = Modifier.size(24.dp))
                    Text("CRITICAL KILL-SWITCH WARNING", color = c.red, fontWeight = FontWeight.ExtraBold, fontSize = 14.5.sp)
                }
                Text("• When the Kill-Switch is armed, any non-whitelisted SSH login immediately kills Wi-Fi/data, drops port 22, and powers off your device.", color = MaterialTheme.colorScheme.onSurface, fontSize = 12.5.sp)
                Text("• Because the armed state persists across reboots, repeated unauthorized logins can cause a shutdown/bootloop until cleared.", color = MaterialTheme.colorScheme.onSurface, fontSize = 12.5.sp)
                Text("• Always whitelist your exact IP first (Settings → Kill-Switch Whitelist) before arming.", color = MaterialTheme.colorScheme.onSurface, fontSize = 12.5.sp)
                Text("• Recovery: know your root manager's Safe Mode key combo or keep your stock init_boot/boot image ready for fastboot.", color = c.textDim, fontSize = 12.sp)
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onDismiss,
                    enabled = secondsLeft <= 0,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = c.red)
                ) {
                    Text(
                        text = if (secondsLeft > 0) "Please wait (${secondsLeft}s)…" else "I Understand — Continue",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun ArmConfirmDialog(
    delaySeconds: Int,
    exactIpCount: Int,
    ispEnabled: Boolean,
    ispCount: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalVdColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Arm Kill-Switch?", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Any non-whitelisted successful SSH login will cut Wi-Fi/data and power off your device after ${delaySeconds}s.")
                Text("Exact IPs whitelisted: $exactIpCount", fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = c.accent)
                if (ispEnabled) {
                    Text("ISP/ASN whitelist: ON ($ispCount entries)", fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = c.amber)
                } else {
                    Text("ISP/ASN whitelist: OFF (exact IP/LAN only)", fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = c.textDim)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = c.red)
            ) { Text("Arm Now", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ClearLogsDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val c = LocalVdColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Clear All Logs & Caches?", fontWeight = FontWeight.Bold) },
        text = {
            Text("This truncates vddropbear-auth.log, offending login logs, and resets all cached stats and baselines.")
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = c.red)
            ) { Text("Clear Everything", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AbuseModalDialog(
    modal: AbuseModalState,
    onDismiss: () -> Unit,
    onRecheck: () -> Unit,
    onReport: (List<Int>, String) -> Unit,
    onOpenSettings: () -> Unit
) {
    val c = LocalVdColors.current
    var cat18 by remember(modal.ip) { mutableStateOf(true) }
    var cat22 by remember(modal.ip) { mutableStateOf(true) }
    var cat14 by remember(modal.ip) { mutableStateOf(false) }
    var comment by remember(modal.ip, modal.defaultComment) { mutableStateOf(modal.defaultComment) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = c.card,
            border = BorderStroke(1.dp, c.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = modal.ip,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = c.textDim)
                    }
                }

                when {
                    modal.noKey -> {
                        Text("No AbuseIPDB API key is configured yet. Add your free v2 key in Settings.", color = c.textDim, fontSize = 13.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Close") }
                            Button(onClick = onOpenSettings, modifier = Modifier.weight(1f)) { Text("Settings") }
                        }
                    }

                    modal.loading -> {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = c.accent)
                                Spacer(Modifier.height(10.dp))
                                Text("Checking AbuseIPDB...", color = c.textDim, fontSize = 12.5.sp)
                            }
                        }
                    }

                    modal.info != null -> {
                        val d = modal.info
                        val scoreColor = when {
                            d.score >= 50 -> c.red
                            d.score >= 15 -> c.amber
                            else -> c.green
                        }

                        modal.notice?.let { msg ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(c.green.copy(alpha = 0.14f))
                                    .border(1.dp, c.green.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                    .padding(10.dp)
                            ) { Text(msg, color = c.green, fontSize = 12.sp) }
                        }

                        modal.error?.let { msg ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(c.red.copy(alpha = 0.14f))
                                    .border(1.dp, c.red.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                    .padding(10.dp)
                            ) { Text(msg, color = c.red, fontSize = 12.sp) }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(c.cardAlt)
                                .border(1.dp, c.border, RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Abuse Confidence Score", color = c.textDim, fontSize = 12.sp)
                                Text("${d.score}%", color = scoreColor, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
                            }
                            Spacer(Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(c.chipBg)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth((d.score / 100f).coerceIn(0.02f, 1f))
                                        .fillMaxHeight()
                                        .background(scoreColor)
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AbuseCell("REPORTS (90D)", "%,d (%d users)".format(d.totalReports, d.distinctUsers), Modifier.weight(1f))
                            AbuseCell("LAST REPORTED", d.lastReportedAt?.take(10) ?: "Never", Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AbuseCell("USAGE TYPE", d.usageType.ifBlank { "Unknown" }, Modifier.weight(1f))
                            AbuseCell("WHITELISTED", if (d.isWhitelisted) "Yes" else "No", Modifier.weight(1f))
                        }
                        AbuseCell(
                            "ISP / DOMAIN",
                            listOfNotNull(
                                d.isp.takeIf { it.isNotBlank() && it != "null" },
                                d.domain.takeIf { it.isNotBlank() && it != "null" }?.let { "($it)" }
                            ).joinToString(" ").ifBlank { "Unknown" },
                            Modifier.fillMaxWidth()
                        )

                        Text("REPORT THIS IP", color = c.textDim, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            CatCheck("18 Brute-Force", cat18) { cat18 = it }
                            CatCheck("22 SSH", cat22) { cat22 = it }
                            CatCheck("14 Port Scan", cat14) { cat14 = it }
                        }
                        OutlinedTextField(
                            value = comment,
                            onValueChange = { if (it.length <= 250) comment = it },
                            singleLine = true,
                            placeholder = { Text("Report comment...", fontSize = 12.sp) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onRecheck,
                                enabled = !modal.reporting,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            ) { Text("Re-check") }
                            Button(
                                onClick = {
                                    val cats = buildList {
                                        if (cat18) add(18)
                                        if (cat22) add(22)
                                        if (cat14) add(14)
                                    }
                                    onReport(cats, comment)
                                },
                                enabled = !modal.reporting,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = c.red.copy(alpha = 0.25f), contentColor = c.red),
                                border = BorderStroke(1.dp, c.red.copy(alpha = 0.5f))
                            ) { Text(if (modal.reporting) "Reporting…" else "Report IP", fontWeight = FontWeight.Bold) }
                        }
                    }

                    else -> {
                        Text(modal.error ?: "Unable to fetch AbuseIPDB info.", color = c.red, fontSize = 12.5.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Close") }
                            Button(onClick = onRecheck, modifier = Modifier.weight(1f)) { Text("Retry") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AbuseCell(k: String, v: String, modifier: Modifier) {
    val c = LocalVdColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(c.cardAlt)
            .border(1.dp, c.border, RoundedCornerShape(10.dp))
            .padding(9.dp)
    ) {
        Text(k, color = c.textDim, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(2.dp))
        Text(v, color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun CatCheck(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = LocalVdColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(c.chipBg)
            .clickable { onChange(!checked) }
            .padding(end = 8.dp)
    ) {
        Checkbox(checked = checked, onCheckedChange = onChange, modifier = Modifier.size(30.dp))
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface)
    }
}
