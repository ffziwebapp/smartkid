package com.smartkid.app.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.smartkid.app.SmartKidApp
import com.smartkid.app.notification.ReliabilityStatus
import com.smartkid.app.notification.SystemStatus
import com.smartkid.app.ui.components.SectionCard
import com.smartkid.app.ui.theme.Danger
import com.smartkid.app.ui.theme.Success

/** Status izin dibaca ulang setiap layar kembali tampil (mis. setelah dari Pengaturan HP). */
@Composable
fun rememberReliabilityStatus(): ReliabilityStatus {
    val context = LocalContext.current
    var status by remember { mutableStateOf(SystemStatus.read(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { status = SystemStatus.read(context) }
    return status
}

fun Context.safeStart(intent: Intent, fallback: Intent? = null) {
    try {
        startActivity(intent)
    } catch (_: Exception) {
        try {
            if (fallback != null) startActivity(fallback)
        } catch (_: Exception) {
            Toast.makeText(this, "Buka Pengaturan HP secara manual.", Toast.LENGTH_LONG).show()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReliabilityScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val status = rememberReliabilityStatus()
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) context.safeStart(SystemStatus.appNotificationSettings(context), SystemStatus.appDetails(context))
    }
    val (brand, steps) = remember { SystemStatus.brandGuide() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Pengaturan pengingat") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = pad.calculateTopPadding() + 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    "Agar pengingat jadwal muncul tepat waktu walaupun aplikasi ditutup, pastikan semua status di bawah berwarna hijau.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item {
                StatusRow(
                    ok = status.notificationsAllowed,
                    title = "Izin notifikasi",
                    desc = if (status.notificationsAllowed) "Notifikasi diizinkan." else "Notifikasi masih diblokir.",
                    actionLabel = "Izinkan",
                ) {
                    if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
                            context, Manifest.permission.POST_NOTIFICATIONS,
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        context.safeStart(SystemStatus.appNotificationSettings(context), SystemStatus.appDetails(context))
                    }
                }
            }
            item {
                StatusRow(
                    ok = status.exactAlarmAllowed,
                    title = "Alarm tepat waktu",
                    desc = if (status.exactAlarmAllowed) "Pengingat muncul tepat pada menitnya."
                    else "Belum diizinkan: pengingat tetap muncul, tetapi bisa terlambat beberapa menit.",
                    actionLabel = "Izinkan",
                ) { context.safeStart(SystemStatus.exactAlarmSettings(context), SystemStatus.appDetails(context)) }
            }
            item {
                StatusRow(
                    ok = status.batteryOptimizationIgnored,
                    title = "Optimasi baterai",
                    desc = if (status.batteryOptimizationIgnored) "SMARTKID tidak dibatasi oleh optimasi baterai."
                    else "HP bisa menunda pengingat untuk menghemat baterai.",
                    actionLabel = "Atur",
                ) {
                    context.safeStart(
                        SystemStatus.requestIgnoreBatteryOptimization(context),
                        SystemStatus.batteryOptimizationList(),
                    )
                }
            }
            if (status.powerSaveOn) {
                item {
                    SectionCard(containerColor = MaterialTheme.colorScheme.tertiaryContainer) {
                        Text("🔋 Mode hemat baterai sedang aktif", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Pada mode ini sebagian HP menunda notifikasi. Bila SMARTKID sudah \"tidak dibatasi\" di atas, pengingat biasanya tetap muncul. Silakan uji dengan tombol di bawah.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
            item {
                SectionCard(title = "🧪 Uji notifikasi") {
                    Text(
                        "Tekan tombol di bawah, lalu TUTUP aplikasi (geser dari daftar aplikasi terbaru). Notifikasi uji harus muncul sekitar 1 menit kemudian.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = {
                        (context.applicationContext as SmartKidApp).container.alarmScheduler.scheduleTest(60)
                        Toast.makeText(context, "Notifikasi uji dijadwalkan 1 menit lagi. Silakan tutup aplikasi.", Toast.LENGTH_LONG).show()
                    }) { Text("Kirim notifikasi uji (1 menit)") }
                }
            }
            item {
                SectionCard(title = "📱 Panduan HP $brand") {
                    steps.forEachIndexed { i, step ->
                        Row(Modifier.fillMaxWidth()) {
                            Text("${i + 1}.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(22.dp))
                            Text(step, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    OutlinedButton(onClick = { context.safeStart(SystemStatus.appDetails(context)) }) {
                        Text("Buka info aplikasi SMARTKID")
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusRow(ok: Boolean, title: String, desc: String, actionLabel: String, onAction: () -> Unit) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (ok) "✅" else "⚠️", fontSize = 22.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(desc, style = MaterialTheme.typography.bodySmall, color = if (ok) Success else Danger)
            }
            if (!ok) Button(onClick = onAction) { Text(actionLabel) }
        }
    }
}
