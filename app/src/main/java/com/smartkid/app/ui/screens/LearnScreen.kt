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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartkid.app.domain.logic.StatsCalculator
import com.smartkid.app.domain.model.DaysMask
import com.smartkid.app.ui.HabitViewModel
import com.smartkid.app.ui.appViewModel
import com.smartkid.app.ui.components.BarChart
import com.smartkid.app.ui.components.ConsistencyGrid
import com.smartkid.app.ui.components.EmptyState
import com.smartkid.app.ui.components.SectionCard
import com.smartkid.app.ui.theme.Success
import java.time.DayOfWeek
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@Composable
fun LearnScreen() {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        Text(
            "Belajar & Kebiasaan",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 8.dp),
        )
        TabRow(selectedTabIndex = tab, containerColor = MaterialTheme.colorScheme.background) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Kebiasaan") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Modul Belajar") })
        }
        when (tab) {
            0 -> HabitTracker()
            else -> LearningModulesPreview()
        }
    }
}

@Composable
private fun HabitTracker() {
    val vm = appViewModel { HabitViewModel(it) }
    val s by vm.state.collectAsStateWithLifecycle()
    val today = s.today
    var selectedHabitId by remember { mutableLongStateOf(-1L) }
    var month by remember { mutableStateOf(YearMonth.from(today)) }
    val selected = s.habits.firstOrNull { it.id == selectedHabitId } ?: s.habits.firstOrNull()

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (s.habits.isEmpty()) {
            item { EmptyState("🌱", "Belum ada kebiasaan", "Orang tua dapat menambah kebiasaan di Parent Mode.") }
            return@LazyColumn
        }

        item {
            SectionCard(title = "Ceklis hari ini") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    s.habits.forEach { h ->
                        val days = s.logs[h.id] ?: emptySet()
                        val done = today.toEpochDay() in days
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (done) Success.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { vm.toggle(h.id, today.toEpochDay()) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(h.emoji, fontSize = 22.sp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(h.name, style = MaterialTheme.typography.titleSmall)
                                val streak = StatsCalculator.habitStreak(days, today)
                                Text(
                                    if (streak > 0) "🔥 $streak hari berturut-turut" else "Mulai hari ini!",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(if (done) "✅" else "⬜", fontSize = 22.sp)
                        }
                    }
                }
            }
        }

        item {
            // Grafik 7 hari: persentase kebiasaan yang dilakukan per hari.
            val values = (6 downTo 0).map { back ->
                val e = today.minusDays(back.toLong()).toEpochDay()
                s.habits.count { e in (s.logs[it.id] ?: emptySet()) }.toFloat() / s.habits.size * 100f
            }
            val labels = (6 downTo 0).map { DaysMask.shortName(today.minusDays(it.toLong()).dayOfWeek) }
            SectionCard(title = "📈 Perkembangan 7 hari") {
                BarChart(values, labels, maxValue = 100f, barColor = Success, valueLabel = { "${it.toInt()}%" })
            }
        }

        item {
            SectionCard(title = "🗓️ Kalender konsistensi") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    s.habits.take(7).forEach { h ->
                        val sel = h.id == selected?.id
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { selectedHabitId = h.id },
                            contentAlignment = Alignment.Center,
                        ) { Text(h.emoji, fontSize = 18.sp) }
                    }
                }
                if (selected != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(selected.name, style = MaterialTheme.typography.titleSmall)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { month = month.minusMonths(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Bulan sebelumnya") }
                        Text(
                            month.format(DateTimeFormatter.ofPattern("MMMM yyyy", ID_LOCALE)),
                            modifier = Modifier.weight(1f), textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.titleSmall,
                        )
                        IconButton(
                            onClick = { if (month.isBefore(YearMonth.from(today))) month = month.plusMonths(1) },
                        ) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Bulan berikutnya") }
                    }
                    val days = s.logs[selected.id] ?: emptySet()
                    val cells = (1..month.lengthOfMonth()).map { d ->
                        val date = month.atDay(d)
                        val value: Float? = when {
                            date.isAfter(today) -> null
                            date.toEpochDay() in days -> 1f
                            else -> 0f
                        }
                        "$d" to value
                    }
                    val lead = month.atDay(1).dayOfWeek.value - DayOfWeek.MONDAY.value
                    ConsistencyGrid(
                        cells, leadingEmpty = lead,
                        headers = DayOfWeek.entries.map { DaysMask.shortName(it) },
                    )
                    val count = cells.count { it.second == 1f }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "$count hari tercapai bulan ini. Ketuk kebiasaan di ceklis untuk menandai.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun LearningModulesPreview() {
    val modules = listOf(
        Triple("⏱️", "Focus Learning Timer", "Pomodoro 25/5 yang bisa diatur, catatan materi, dan jumlah soal."),
        Triple("➗", "Academic Performance", "Target nilai, catatan ujian, bank soal, evaluasi mingguan, dan analisis kelemahan."),
        Triple("🎯", "Persiapan TKA", "Latihan soal per kompetensi dengan tingkat kesulitan adaptif."),
        Triple("🇬🇧", "English Daily Coach", "Vocabulary, grammar, reading, dan percakapan harian 15–30 menit."),
        Triple("🏅", "XP & Badge", "Early Bird, Math Master, English Explorer, Reading Champion, dan lainnya."),
        Triple("🌙", "Refleksi Harian", "Evaluasi singkat setiap malam dengan feedback positif."),
    )
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            SectionCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                Text("🚧 Tahap 2 sedang disiapkan", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Modul belajar di bawah ini akan hadir pada pembaruan berikutnya. Data jadwal dan kebiasaanmu tetap aman saat aplikasi diperbarui.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        modules.forEach { (emoji, title, desc) ->
            item {
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(emoji, fontSize = 28.sp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(title, style = MaterialTheme.typography.titleSmall)
                            Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CoachScreen() {
    Column(
        Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("🤖", fontSize = 64.sp)
        Spacer(Modifier.height(12.dp))
        Text("AI Learning Coach", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text(
            "Coach belajarmu sedang disiapkan untuk tahap berikutnya. Nanti coach bisa membantu menyusun strategi belajar, " +
                "membuat latihan soal yang menyesuaikan kemampuanmu, memberi petunjuk langkah demi langkah, dan mengoreksi jawaban, " +
                "semuanya bisa dipakai tanpa internet.",
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
