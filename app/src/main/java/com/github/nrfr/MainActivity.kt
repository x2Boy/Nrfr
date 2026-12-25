package com.github.nrfr

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.github.nrfr.manager.ShizukuHelper
import com.github.nrfr.manager.SmsThreshold
import kotlin.concurrent.thread

class MainActivity : ComponentActivity() {
    private var state by mutableStateOf<SmsThreshold.State?>(null)
    private var message by mutableStateOf("Tap Read")
    private var busy by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var input by remember { mutableStateOf("100") }
            val number = input.toIntOrNull()?.takeIf { it in 2..255 }
            MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.systemBarsPadding().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("SIM: ${state?.sim ?: "-"}")
                        Text("smsToMmsTextThreshold: ${state?.value ?: "-"}")
                        OutlinedTextField(input, { input = it }, label = { Text("New value (2-255)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                        Button(onClick = { act { SmsThreshold.read(this@MainActivity) } }, enabled = !busy) { Text("Read") }
                        Button(onClick = { act { SmsThreshold.apply(this@MainActivity, number!!) } },
                            enabled = !busy && state != null && number != null) { Text("Apply temporary override") }
                        OutlinedButton(onClick = { act { SmsThreshold.clear(this@MainActivity, state?.value) } },
                            enabled = !busy && state != null) { Text("Clear override") }
                        OutlinedButton(onClick = { fixBattery() }) { Text("Fix battery settings so this keeps working") }
                        Text(message)
                    }
                }
            }
        }
    }

    private fun fixBattery() {
        val pm = getSystemService(PowerManager::class.java)
        val intent = if (pm.isIgnoringBatteryOptimizations(packageName)) {
            // Standard switch is already off. This opens our own App info page;
            // look there for Samsung's separate "Battery" > "Put app to sleep" toggle and turn it off too.
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
        } else {
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))
        }
        startActivity(intent)
    }

    private fun act(action: () -> SmsThreshold.State) {
        if (!ShizukuHelper.hasPermission()) {
            val running = ShizukuHelper.requestPermissionIfNeeded()
            message = if (running) "Allow in Shizuku, then tap again" else "Start Shizuku first"
            return
        }
        busy = true
        message = "Working..."
        thread {
            val result = runCatching(action)
            runOnUiThread {
                busy = false
                result.onSuccess { state = it; message = "Done" }
                    .onFailure { message = "Failed: ${it.cause?.message ?: it.message}" }
            }
        }
    }
}
