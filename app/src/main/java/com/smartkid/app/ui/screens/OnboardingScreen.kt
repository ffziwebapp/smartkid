package com.smartkid.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartkid.app.SmartKidApp
import com.smartkid.app.notification.SystemStatus
import com.smartkid.app.security.PinHasher
import com.smartkid.app.ui.components.LinearMeter
import com.smartkid.app.ui.components.PinPad
import com.smartkid.app.ui.components.SectionCard
import kotlinx.coroutines.launch

@Composable
fun OnboardingScreen() {
    val context = LocalContext.current
    val container = (context.applicationContext as SmartKidApp).container
    val scope = rememberCoroutineScope()
    var step by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var pinConfirm by remember { mutableStateOf("") }
    var pinStage by remember { mutableIntStateOf(0) } // 0 = buat, 1 = konfirmasi
    var pinError by remember { mutableStateOf<String?>(null) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LinearMeter((step + 1) / 3f)
        Spacer(Modifier.height(24.dp))
        when (step) {
            0 -> {
                Text("🚀", fontSize = 64.sp)
                Text("Selamat datang di SMARTKID", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Teman belajar yang membantumu disiplin, mengatur waktu, dan membangun kebiasaan baik tanpa tekanan.",
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(24.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(30) },
                    label = { Text("Nama panggilanmu") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { scope.launch { container.settingsRepository.setChildName(name) }; step = 1 },
                    enabled = name.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Lanjut") }
            }

            1 -> {
                Text("🔐", fontSize = 56.sp)
                Text("PIN Orang Tua", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(6.dp))
                Text(
                    if (pinStage == 0) "Ayah/Bunda, buat PIN 4–6 angka untuk Parent Mode (mengatur jadwal & melihat laporan)."
                    else "Ketik ulang PIN untuk konfirmasi.",
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                pinError?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, color = MaterialTheme.colorScheme.error)
                }
                Spacer(Modifier.height(20.dp))
                if (pinStage == 0) {
                    PinPad(pin, onChange = { pin = it; pinError = null })
                    Button(
                        onClick = { pinStage = 1 },
                        enabled = PinHasher.isValidFormat(pin),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Lanjut") }
                } else {
                    PinPad(pinConfirm, onChange = { pinConfirm = it; pinError = null })
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(onClick = { pinStage = 0; pinConfirm = "" }) { Text("Ubah") }
                        Button(
                            onClick = {
                                if (pinConfirm == pin) {
                                    scope.launch { container.settingsRepository.setPin(pin) }
                                    step = 2
                                } else {
                                    pinError = "PIN tidak sama, coba lagi."
                                    pinConfirm = ""
                                }
                            },
                            enabled = pinConfirm.length >= 4,
                        ) { Text("Simpan PIN") }
                    }
                }
                TextButton(onClick = { step = 2 }) { Text("Lewati, buat nanti") }
            }

            else -> {
                Text("🔔", fontSize = 56.sp)
                Text("Aktifkan pengingat", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(6.dp))
                Text(
                    "SMARTKID akan mengirim pengingat sesuai jadwal, lengkap dengan tombol Selesai, Tunda 10 Menit, dan Lewati.",
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(20.dp))
                SectionCard {
                    Text("1. Izinkan notifikasi", style = MaterialTheme.typography.titleSmall)
                    Button(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= 33) permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            else context.safeStart(SystemStatus.appNotificationSettings(context))
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Izinkan notifikasi") }
                    Spacer(Modifier.height(12.dp))
                    Text("2. Jangan batasi baterai SMARTKID", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Supaya pengingat tetap muncul walaupun aplikasi ditutup.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = {
                            context.safeStart(
                                SystemStatus.requestIgnoreBatteryOptimization(context),
                                SystemStatus.batteryOptimizationList(),
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Atur optimasi baterai") }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Panduan lengkap per merek HP ada di Profil → Pengaturan pengingat.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = {
                        scope.launch {
                            container.seedIfNeeded()
                            container.alarmScheduler.rescheduleAll()
                            container.settingsRepository.setOnboardingDone()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Mulai pakai SMARTKID") }
            }
        }
    }
}
