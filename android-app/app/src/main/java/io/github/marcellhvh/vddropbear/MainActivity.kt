package io.github.marcellhvh.vddropbear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import io.github.marcellhvh.vddropbear.ui.AbuseModalDialog
import io.github.marcellhvh.vddropbear.ui.ArmConfirmDialog
import io.github.marcellhvh.vddropbear.ui.ClearLogsDialog
import io.github.marcellhvh.vddropbear.ui.DashboardScreen
import io.github.marcellhvh.vddropbear.ui.LocalVdColors
import io.github.marcellhvh.vddropbear.ui.MainViewModel
import io.github.marcellhvh.vddropbear.ui.RootDeniedScreen
import io.github.marcellhvh.vddropbear.ui.SafetyWarningDialog
import io.github.marcellhvh.vddropbear.ui.SettingsScreen
import io.github.marcellhvh.vddropbear.ui.VdDropbearTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                vm.onForegroundStart()
                while (isActive) {
                    delay(4000)
                    vm.pollTick()
                }
            }
        }

        setContent {
            val state by vm.state.collectAsStateWithLifecycle()
            val snackbarHostState = remember { SnackbarHostState() }

            LaunchedEffect(Unit) {
                vm.toasts.collect { msg ->
                    snackbarHostState.showSnackbar(msg)
                }
            }

            VdDropbearTheme(mode = state.themeMode) {
                BackHandler(enabled = state.showingSettings) {
                    vm.setShowingSettings(false)
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    when {
                        state.rootAvailable == false -> RootDeniedScreen(
                            onRetry = { vm.onForegroundStart() }
                        )

                        else -> Crossfade(
                            targetState = state.showingSettings,
                            label = "screenSwitch"
                        ) { inSettings ->
                            if (inSettings) {
                                SettingsScreen(state = state, vm = vm)
                            } else {
                                DashboardScreen(state = state, vm = vm)
                            }
                        }
                    }

                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 24.dp, start = 14.dp, end = 14.dp)
                    ) { data ->
                        val vc = LocalVdColors.current
                        Snackbar(
                            snackbarData = data,
                            containerColor = vc.cardAlt,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            actionColor = vc.accent,
                            shape = RoundedCornerShape(14.dp)
                        )
                    }
                }

                if (state.showSafetyWarning) {
                    SafetyWarningDialog(
                        secondsLeft = state.safetySecondsLeft,
                        onDismiss = { vm.dismissSafetyWarning() }
                    )
                }

                if (state.showArmConfirm) {
                    ArmConfirmDialog(
                        delaySeconds = state.ksDelay,
                        exactIpCount = state.ipWhitelist.size,
                        ispEnabled = state.settings.ispWhitelistEnabled,
                        ispCount = state.ispWhitelist.size,
                        onConfirm = { vm.confirmArmKillSwitch() },
                        onDismiss = { vm.dismissArmConfirm() }
                    )
                }

                if (state.showClearConfirm) {
                    ClearLogsDialog(
                        onConfirm = { vm.confirmClearLogs() },
                        onDismiss = { vm.dismissClearConfirm() }
                    )
                }

                state.abuseModal?.let { modal ->
                    AbuseModalDialog(
                        modal = modal,
                        onDismiss = { vm.closeAbuseModal() },
                        onRecheck = { vm.recheckAbuseIp(modal.ip) },
                        onReport = { cats, comment -> vm.reportAbuseIp(modal.ip, cats, comment) },
                        onOpenSettings = {
                            vm.closeAbuseModal()
                            vm.setShowingSettings(true)
                        }
                    )
                }
            }
        }
    }
}
