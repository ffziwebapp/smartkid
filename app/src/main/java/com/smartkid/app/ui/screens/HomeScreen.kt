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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.smartkid.app.domain.logic.ScheduleRules
import com.smartkid.app.domain.logic.StatsCalculator
import com.smartkid.app.domain.model.Occurrence
import com.smartkid.app.domain.model.TaskStatus
import com.smartkid.app.ui.HomeViewModel
import com.smartkid.app.ui.Routes
import com.smartkid.app.ui.appViewModel
import com.smartkid.app.ui.components.EmptyState
import com.smartkid.app.ui.components.LinearMeter
import com.smartkid.app.ui.components.OccurrenceRow
import com.smartkid.app.ui.components.ProgressRing
import com.smartkid.app.ui.components.SectionCard
import com.smartkid.app.ui.components.StatTile
import com.smartkid.app.ui.components.WarningBanner
import com.smartkid.app.ui.theme.Indigo
import com.smartkid.app.ui.theme.Success
import java.time.format.DateTimeFormatter
import java.util.Locale

val ID_LOCALE: Locale = Locale.forLanguageTag("id-ID")
val dateLongFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", ID_LOCALE)

fun greetingFor(hour: Int): String = when (hour) {
    in 4..10 -> "Selamat pagi"
    in 11..14 -> "Selamat siang"
    in 15..17 -> "Selamat sore"
    else -> "Selamat malam"
}

@Composable
fun HomeScreen(nav: NavHostController) {
    val vm = appViewModel { HomeViewModel(it) }
    val s by vm.state.collectAsStateWithLifecycle()
    val reliability = rememberReliabilityStatus()
    var detail by remember { mutableStateOf<Occurrence?>(null) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { HeaderCard(s.settings.childName, s.now.hour, s.now.format(dateLongFormat), ScheduleRules.formatMinute(s.nowMinute)) }

        if (!reliability.allGood) {
            item {
                WarningBanner(
                    text = if (!reliability.notificationsAllowed) "Notifikasi belum diizinkan. Pengingat jadwal tidak akan muncul."
                    else "Pengaturan HP bisa membuat pengingat terlambat atau tidak muncul.",
                    actionLabel = "Perbaiki",
                    onAction = { nav.navigate(Routes.RELIABILITY) },
                )
            }
        }

        if (s.unseenAppreciations.isNotEmpty()) {
            item {
                SectionCard(containerColor = MaterialTheme.colorScheme.tertiaryContainer) {
                    Text("💌 Pesan dari Ayah/Bunda", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    s.unseenAppreciations.take(3).forEach {
                        Text("“${it.message}”", style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(4.dp))
                    }
                    TextButton(onClick = { vm.markAppreciationsSeen() }) { Text("Terima kasih! ❤️") }
                }
            }
        }

        item { ProgressSummary(s.today?.done ?: 0, s.today?.total ?: 0, s.streak) }

        item {
            val target = s.settings.dailyStudyTargetMinutes
            val studied = s.today?.studyMinutes ?: 0
            SectionCard(title = "🎯 Target belajar hari ini") {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(StatsCalculator.formatMinutes(studied), style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "  dari ${StatsCalculator.formatMinutes(target)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(8.dp))
                LinearMeter(studied.toFloat() / target, color = if (studied >= target) Success else Indigo)
                Spacer(Modifier.height(6.dp))
                Text(
                    if (studied >= target) "Target tercapai! Hebat 🎉" else "Waktu belajar dihitung dari kegiatan belajar yang ditandai selesai.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            SectionCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                Text("💡 Motivasi hari ini", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(6.dp))
                Text(s.motivation, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }

        item {
            SectionCard(title = "📋 Yang harus dilakukan (${s.todo.size})") {
                if (s.todo.isEmpty()) {
                    EmptyState(
                        "🌟",
                        if (s.occurrences.isEmpty()) "Belum ada jadwal hari ini" else "Semua tugas hari ini beres!",
                        if (s.occurrences.isEmpty()) "Minta Ayah/Bunda menyusun jadwal di Parent Mode." else "Terima kasih sudah disiplin hari ini.",
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        s.todo.forEach { o ->
                            OccurrenceRow(
                                occ = o, isPast = s.isPast(o), isNow = s.isNow(o),
                                onToggleDone = { vm.toggleDone(o) }, onClick = { detail = o },
                            )
                        }
                    }
                }
            }
        }

        if (s.done.isNotEmpty()) {
            item {
                SectionCard(title = "✅ Sudah selesai (${s.done.size})") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        s.done.forEach { o ->
                            OccurrenceRow(
                                occ = o, isPast = true, isNow = false,
                                onToggleDone = { vm.toggleDone(o) }, onClick = { detail = o },
                            )
                        }
                    }
                }
            }
        }

        if (s.habits.isNotEmpty()) {
            item {
                SectionCard(
                    title = "🌱 Kebiasaan hari ini",
                    action = { TextButton(onClick = { nav.navigate(Routes.LEARN) }) { Text("Lihat") } },
                ) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(s.habits, key = { it.habit.id }) { h ->
                            HabitChip(h.habit.emoji, h.habit.name, h.doneToday, h.streak) { vm.toggleHabit(h.habit.id) }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }

    detail?.let { o ->
        OccurrenceDialog(
            occ = o,
            onDismiss = { detail = null },
            onStatus = { st -> vm.setStatus(o, st); detail = null },
        )
    }
}

@Composable
private fun HeaderCard(name: String, hour: Int, dateText: String, timeText: String) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF4F46E5), Color(0xFF0EA5E9))))
            .padding(20.dp),
    ) {
        Column {
            Text(
                "${greetingFor(hour)}, ${name.ifBlank { "Juara" }}! 👋",
                color = Color.White, style = MaterialTheme.typography.headlineSmall,
            )
            Spacer(Modifier.height(4.dp))
            Text(dateText, color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.bodyMedium)
            Text(timeText, color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ProgressSummary(done: Int, total: Int, streak: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionCard(Modifier.weight(1.3f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProgressRing(progress = if (total == 0) 0f else done.toFloat() / total, size = 72.dp, stroke = 8.dp) {
                    Text(
                        if (total == 0) "–" else "${done * 100 / total}%",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Progress", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("$done / $total", style = MaterialTheme.typography.titleLarge)
                    Text("tugas selesai", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        StatTile(
            label = "hari disiplin berturut-turut",
            value = "$streak",
            emoji = "🔥",
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
fun HabitChip(emoji: String, name: String, done: Boolean, streak: Int, onClick: () -> Unit) {
    Column(
        Modifier
            .width(96.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (done) Success.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(if (done) "✅" else emoji, fontSize = 24.sp)
        Text(name, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, maxLines = 2, minLines = 2)
        if (streak > 0) Text("🔥 $streak", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
    }
}

@Composable
fun OccurrenceDialog(occ: Occurrence, onDismiss: () -> Unit, onStatus: (TaskStatus) -> Unit) {
    val item = occ.item
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${item.category.emoji} ${item.title}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("🕒 ${ScheduleRules.formatRange(item)} (${StatsCalculator.formatMinutes(item.durationMinutes)})")
                Text("🏷️ ${item.category.label} · Prioritas ${item.priority.label}")
                Text(item.description.ifBlank { item.category.defaultInstruction })
                Text("Status: ${occ.status.label}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.size(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (occ.status != TaskStatus.SKIPPED) TextButton(onClick = { onStatus(TaskStatus.SKIPPED) }) { Text("Lewati") }
                    if (occ.status != TaskStatus.PENDING) TextButton(onClick = { onStatus(TaskStatus.PENDING) }) { Text("Batalkan status") }
                }
            }
        },
        confirmButton = {
            if (occ.status != TaskStatus.DONE) TextButton(onClick = { onStatus(TaskStatus.DONE) }) { Text("✅ Tandai selesai") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Tutup") } },
    )
}
