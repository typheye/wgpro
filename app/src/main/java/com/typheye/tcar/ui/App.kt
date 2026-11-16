package com.typheye.tcar.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.typheye.tcar.ConnectionState
import com.typheye.tcar.ConnectionViewModel
import com.typheye.tcar.SettingsStore

val TCarDark = darkColorScheme(
    background = Color(0xFF0B0D10),
    surface = Color(0xFF15181D),
    surfaceVariant = Color(0xFF20242B),
    primary = Color(0xFFFF6A00),
    secondary = Color(0xFFF0B429),
)

@Composable
fun TCarKitApp(connection: ConnectionViewModel) {
    var showSplash by rememberSaveable { mutableStateOf(true) }
    var confirmExit by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val settings = remember(context) { SettingsStore(context) }
    val activity = context as? Activity
    val lowBatteryLocked = connection.state is ConnectionState.Connected &&
        connection.telemetry.available && connection.telemetry.batteryPercent < 10f

    BackHandler {
        if (!lowBatteryLocked && !showSplash) confirmExit = true
    }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (showSplash) {
            BrandSplashScreen { showSplash = false }
        } else {
            when (val state = connection.state) {
                is ConnectionState.Connected -> MainShell(
                    state.coreHost,
                    connection.telemetry,
                    connection.performance,
                    settings.showDebugConsole,
                    settings::updateShowDebugConsole,
                    connection::disconnect,
                    connection.activeNetwork,
                )
                else -> ConnectionUnavailableScreen(state) { activity?.finish() }
            }
        }
        if (confirmExit) {
            AlertDialog(
                onDismissRequest = { confirmExit = false },
                icon = {
                    Icon(Icons.Default.WarningAmber, null, tint = MaterialTheme.colorScheme.primary)
                },
                title = { Text("Exit Typheye Car?") },
                text = { Text("Vehicle monitoring will stop and the car WiFi will be disconnected.") },
                confirmButton = {
                    TextButton(onClick = {
                        confirmExit = false
                        activity?.finish()
                    }) {
                        Text("Exit", color = MaterialTheme.colorScheme.primary)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { confirmExit = false }) { Text("Cancel") }
                },
                containerColor = Color(0xFF171A1F),
                tonalElevation = 8.dp,
            )
        }
    }
}

@Composable
private fun ConnectionUnavailableScreen(state: ConnectionState, onClose: () -> Unit) {
    val message = when (state) {
        is ConnectionState.Failed -> state.message
        is ConnectionState.Discovering -> "正在连接车机…"
        else -> "连接会话未准备好，请返回设备列表重新进入"
    }
    Column(
        modifier = Modifier.fillMaxSize().padding(48.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Typheye Car", color = Color.White, fontSize = 32.sp)
        Text(message, color = Color(0xFFCED1D6), fontSize = 18.sp)
        TextButton(onClick = onClose) {
            Text("返回设备列表", color = MaterialTheme.colorScheme.primary)
        }
    }
}
