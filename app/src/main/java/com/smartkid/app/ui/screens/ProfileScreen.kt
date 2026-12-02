package com.smartkid.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.smartkid.app.BuildConfig
import com.smartkid.app.domain.logic.StatsCalculator
import com.smartkid.app.ui.ReportViewModel
import com.smartkid.app.ui.Routes
import com.smartkid.app.ui.appViewModel
import com.smartkid.app.ui.components.SectionCard
import com.smartkid.app.ui.components.StatTile

@Composable
fun ProfileScreen(nav: NavHostController) {
    val vm = appViewModel { ReportViewModel(it) }
    val s by vm.state.collectAsStateWithLifecycle()
    var showAbout by remember { mutableStateOf(false) }
    val reliability = rememberReliabilityStatus()

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(s.settings.childName.take(1).uppercase().ifBlank { "🙂" }, fontSize = 28.sp, color = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(s.settings.childName.ifBlank { "Juara" }, style = MaterialTheme.typography.headlineSmall)
                    Text("Siswa SMP · SMARTKID", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("streak saat ini", "${s.streak} hari", "🔥", Modifier.weight(1f))
                StatTile("streak terbaik", "${s.bestStreak} hari", "🏆", Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("tugas selesai (total)", "${s.totalDone}", "✅", Modifier.weight(1f))
                StatTile(
                    "belajar 7 hari", StatsCalculator.formatMinutes(s.week?.studyMinutes ?: 0), "📚", Modifier.weight(1f),
                )
            }
        }
        item {
            val rate = ((s.week?.completionRate ?: 0f) * 100).toInt()
            SectionCard {
                Text("Minggu ini", style = MaterialTheme.typography.titleMedium)
                Text(
                    when {
                        (s.week?.total ?: 0) == 0 -> "Belum ada data minggu ini."
                        rate >= 85 -> "Luar biasa! $rate% jadwal selesai. Pertahankan ya! 🌟"
                        rate >= 70 -> "Bagus! $rate% jadwal selesai. Sedikit lagi menuju sempurna. 💪"
                        rate >= 50 -> "$rate% jadwal selesai. Coba fokus pada 1–2 kegiatan yang paling sering terlewat. 🙂"
                        else -> "$rate% jadwal selesai. Tidak apa-apa, mulai lagi dari satu kebiasaan kecil besok. 🌱"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        item {
            SectionCard {
                MenuRow("🔔", "Pengaturan pengingat", if (reliability.allGood) "Semua siap" else "Perlu diperiksa") {
                    nav.navigate(Routes.RELIABILITY)
                }
                MenuRow("👨‍👩‍👧", "Parent Mode", "Dilindungi PIN") { nav.navigate(Routes.PARENT_GATE) }
                MenuRow("🛡️", "Tentang & privasi", "Versi ${BuildConfig.VERSION_NAME}") { showAbout = true }
            }
        }
    }

    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            title = { Text("SMARTKID – AI Personal Learning Manager & Coach") },
            text = {
                Text(
                    "Versi ${BuildConfig.VERSION_NAME}\n\n" +
                        "Privasi:\n" +
                        "• Semua data (jadwal, kebiasaan, laporan) hanya disimpan di HP ini.\n" +
                        "• Tidak ada akun, iklan, pelacakan, atau pengiriman data ke internet.\n" +
                        "• Data tidak ikut dicadangkan ke cloud.\n" +
                        "• PIN orang tua disimpan dalam bentuk hash, bukan teks asli.\n" +
                        "• Orang tua dapat menghapus semua data di Parent Mode → Lainnya.",
                )
            },
            confirmButton = { TextButton(onClick = { showAbout = false }) { Text("Tutup") } },
        )
    }
}

@Composable
private fun MenuRow(emoji: String, title: String, sub: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(emoji, fontSize = 22.sp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Color.Gray)
    }
}
