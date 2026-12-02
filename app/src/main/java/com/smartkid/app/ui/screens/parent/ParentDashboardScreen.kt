package com.smartkid.app.ui.screens.parent

import android.content.Intent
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.smartkid.app.domain.logic.PeriodSummary
import com.smartkid.app.domain.logic.ReportFormatter
import com.smartkid.app.domain.logic.ScheduleRules
import com.smartkid.app.domain.logic.ScheduleTemplate
import com.smartkid.app.domain.logic.StatsCalculator
import com.smartkid.app.domain.model.DaysMask
import com.smartkid.app.domain.model.RepeatType
import com.smartkid.app.domain.model.ScheduleItem
import com.smartkid.app.security.PinHasher
import com.smartkid.app.ui.ParentSession
import com.smartkid.app.ui.ReportState
import com.smartkid.app.ui.ReportViewModel
import com.smartkid.app.ui.Routes
import com.smartkid.app.ui.appViewModel
import com.smartkid.app.ui.components.BarChart
import com.smartkid.app.ui.components.CategoryBadge
import com.smartkid.app.ui.components.ConsistencyGrid
import com.smartkid.app.ui.components.EmptyState
import com.smartkid.app.ui.components.LinearMeter
import com.smartkid.app.ui.components.PinPad
import com.smartkid.app.ui.components.SectionCard
import com.smartkid.app.ui.components.StatTile
import com.smartkid.app.ui.components.SuccessNote
import com.smartkid.app.ui.components.color
import com.smartkid.app.ui.screens.ID_LOCALE
import com.smartkid.app.ui.theme.Success
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ParentDashboardScreen(nav: NavHostController) {
    val report = appViewModel { ReportViewModel(it) }
    val vm = appViewModel { ParentViewModel(it) }
    val r by report.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf("Ringkasan", "Jadwal", "Laporan", "Lainnya")

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Parent Dashboard") },
                navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali") } },
                actions = {
                    IconButton(onClick = { ParentSession.lock(); nav.popBackStack() }) { Icon(Icons.Filled.Lock, "Kunci") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        floatingActionButton = {
            if (tab == 1) {
                ExtendedFloatingActionButton(
                    onClick = { nav.navigate(Routes.editor(0)) },
                    icon = { Icon(Icons.Filled.Add, null) },
                    text = { Text("Tambah jadwal") },
                )
            }
        },
    ) { pad ->
        Column(Modifier.padding(top = pad.calculateTopPadding()).fillMaxSize()) {
            ScrollableTabRow(selectedTabIndex = tab, containerColor = MaterialTheme.colorScheme.background, edgePadding = 12.dp) {
                tabs.forEachIndexed { i, t -> Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) }) }
            }
            when (tab) {
                0 -> OverviewTab(r)
                1 -> ScheduleManageTab(vm, onEdit = { nav.navigate(Routes.editor(it)) })
                2 -> ReportTab(r)
                else -> MoreTab(vm, r, onWiped = { ParentSession.lock(); nav.popBackStack(Routes.HOME, false) })
            }
        }
    }
}

// ------------------------------------------------------------------ Ringkasan

@Composable
private fun OverviewTab(r: ReportState) {
    val week = r.week
    val month = r.month
    val today = r.today
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (r.loading || week == null || month == null || today == null) {
            item { EmptyState("⏳", "Memuat data…", "") }
            return@LazyColumn
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("selesai hari ini", "${today.done}/${today.total}", "✅", Modifier.weight(1f))
                StatTile("belajar hari ini", StatsCalculator.formatMinutes(today.studyMinutes), "📚", Modifier.weight(1f))
                StatTile("streak", "${r.streak} hari", "🔥", Modifier.weight(1f))
            }
        }
        item {
            SectionCard(title = "Persentase tugas selesai (7 hari)") {
                Text(
                    "Rata-rata ${(week.completionRate * 100).toInt()}% · ${week.disciplinedDays} dari ${week.activeDays} hari disiplin",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                BarChart(
                    values = week.days.map { (it.completionRate ?: 0f) * 100f },
                    labels = week.days.map { DaysMask.shortName(it.date.dayOfWeek) },
                    maxValue = 100f,
                    valueLabel = { "${it.toInt()}%" },
                    targetLine = 70f,
                )
            }
        }
        item {
            val target = r.settings.dailyStudyTargetMinutes
            SectionCard(title = "Total waktu belajar (7 hari)") {
                Text(
                    "${StatsCalculator.formatMinutes(week.studyMinutes)} · target ${StatsCalculator.formatMinutes(target)}/hari (garis kuning)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                BarChart(
                    values = week.days.map { it.studyMinutes.toFloat() },
                    labels = week.days.map { DaysMask.shortName(it.date.dayOfWeek) },
                    maxValue = maxOf(target.toFloat(), week.days.maxOfOrNull { it.studyMinutes }?.toFloat() ?: 0f) * 1.1f,
                    barColor = MaterialTheme.colorScheme.secondary,
                    valueLabel = { if (it > 0) "${it.toInt()}" else "" },
                    targetLine = target.toFloat(),
                )
            }
        }
        item {
            SectionCard(title = "Konsistensi harian (30 hari)") {
                val first = month.days.first().date
                ConsistencyGrid(
                    cells = month.days.map { "${it.date.dayOfMonth}" to it.completionRate },
                    leadingEmpty = first.dayOfWeek.value - 1,
                    headers = java.time.DayOfWeek.entries.map { DaysMask.shortName(it) },
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Semakin hijau = semakin banyak jadwal selesai. Abu-abu = tidak ada jadwal.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item { SubjectCard(month) }
        item {
            SectionCard(title = "🌱 Kebiasaan (7 hari)") {
                Text("Rata-rata ${(r.habitWeekRate * 100).toInt()}% kebiasaan dilakukan per hari", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                val labels = (6 downTo 0).map { DaysMask.shortName(LocalDate.now().minusDays(it.toLong()).dayOfWeek) }
                BarChart(r.habitDaysThisWeek.map { it * 100f }, labels, maxValue = 100f, barColor = Success, valueLabel = { "${it.toInt()}%" })
            }
        }
        item {
            Text(
                "📊 Perkembangan nilai ujian akan tersedia bersama modul Academic Performance (tahap 2).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SubjectCard(p: PeriodSummary) {
    SectionCard(title = "Mata pelajaran & kegiatan belajar (30 hari)") {
        val study = p.perCategory.filter { it.key.isStudy && it.value.total > 0 }.entries.sortedByDescending { it.value.rate }
        if (study.isEmpty()) {
            Text("Belum ada data kegiatan belajar.", style = MaterialTheme.typography.bodySmall)
            return@SectionCard
        }
        study.forEach { (c, st) ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                CategoryBadge(c, 32.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Row {
                        Text(c.label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                        Text("${(st.rate * 100).toInt()}% · ${StatsCalculator.formatMinutes(st.minutes)}", style = MaterialTheme.typography.labelSmall)
                    }
                    LinearMeter(st.rate, color = c.color())
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        p.strongest.firstOrNull()?.let {
            Text("💪 Paling konsisten: ${it.first.label}", style = MaterialTheme.typography.bodyMedium)
        }
        if (p.needsWork.isNotEmpty()) {
            Text(
                "🎯 Perlu ditingkatkan: ${p.needsWork.joinToString { it.first.label }}. Pertimbangkan menambah waktu atau memindah jam belajarnya.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

// ------------------------------------------------------------------ Jadwal

@Composable
private fun ScheduleManageTab(vm: ParentViewModel, onEdit: (Long) -> Unit) {
    val list by vm.schedules.collectAsStateWithLifecycle()
    var templateDialog by remember { mutableStateOf(false) }
    var filter by remember { mutableIntStateOf(0) } // 0 semua, 1 Sen-Jum, 2 Sab-Min, 3 sekali
    val filtered = list.filter {
        when (filter) {
            1 -> it.repeatType == RepeatType.DAILY || (it.repeatType == RepeatType.WEEKLY && it.daysMask and DaysMask.WEEKDAYS != 0)
            2 -> it.repeatType == RepeatType.DAILY || (it.repeatType == RepeatType.WEEKLY && it.daysMask and DaysMask.WEEKEND != 0)
            3 -> it.repeatType == RepeatType.NONE
            else -> true
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { templateDialog = true }) { Text("📋 Template") }
                Text("${list.size} jadwal aktif", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val labels = listOf("Semua", "Hari sekolah", "Akhir pekan", "Sekali")
                items(labels.size) { i ->
                    FilterChip(selected = filter == i, onClick = { filter = i }, label = { Text(labels[i]) })
                }
            }
        }
        if (filtered.isEmpty()) {
            item { EmptyState("🗓️", "Belum ada jadwal", "Tambah jadwal baru atau gunakan template.") }
        }
        items(filtered, key = { it.id }) { item -> ScheduleManageRow(item) { onEdit(item.id) } }
    }

    if (templateDialog) {
        TemplateDialog(
            onDismiss = { templateDialog = false },
            onApply = { t, replace -> vm.applyTemplate(t, replace); templateDialog = false },
        )
    }
}

private val shortDate = DateTimeFormatter.ofPattern("d MMM yyyy", ID_LOCALE)

@Composable
private fun ScheduleManageRow(item: ScheduleItem, onClick: () -> Unit) {
    SectionCard(Modifier.clickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CategoryBadge(item.category)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.titleSmall)
                Text(
                    "${ScheduleRules.formatRange(item)} · " + when (item.repeatType) {
                        RepeatType.NONE -> item.dateEpochDay?.let { LocalDate.ofEpochDay(it).format(shortDate) } ?: "-"
                        RepeatType.DAILY -> "Setiap hari"
                        RepeatType.WEEKLY -> DaysMask.describe(item.daysMask)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "${item.category.label} · Prioritas ${item.priority.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = item.category.color(),
                )
            }
            if (item.notifyEnabled) Icon(Icons.Filled.Notifications, "Notifikasi aktif", tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun TemplateDialog(onDismiss: () -> Unit, onApply: (ScheduleTemplate, Boolean) -> Unit) {
    var chosen by remember { mutableStateOf(ScheduleTemplate.SCHOOL_DAY) }
    var replace by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Terapkan template") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ScheduleTemplate.entries.forEach { t ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { chosen = t }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        androidx.compose.material3.RadioButton(selected = chosen == t, onClick = { chosen = t })
                        Column {
                            Text(t.label, style = MaterialTheme.typography.titleSmall)
                            Text(t.description, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                HorizontalDivider()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Ganti semua jadwal aktif", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Jika aktif, jadwal lama dihapus (riwayat tetap tersimpan). Jika tidak, template ditambahkan.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Switch(checked = replace, onCheckedChange = { replace = it })
                }
            }
        },
        confirmButton = { TextButton(onClick = { onApply(chosen, replace) }) { Text("Terapkan") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}

// ------------------------------------------------------------------ Laporan

@Composable
private fun ReportTab(r: ReportState) {
    val context = LocalContext.current
    var period by remember { mutableIntStateOf(1) }
    val summary = when (period) {
        0 -> r.today
        1 -> r.week
        else -> r.month
    }
    val title = listOf("Harian", "Mingguan", "Bulanan")[period]
    val text = summary?.let {
        ReportFormatter.build(title, r.settings.childName, it, r.streak, r.settings.dailyStudyTargetMinutes)
    } ?: "Memuat…"

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Hari ini", "7 hari", "30 hari").forEachIndexed { i, l ->
                    FilterChip(selected = period == i, onClick = { period = i }, label = { Text(l) })
                }
            }
        }
        item {
            SectionCard {
                Text(text.replace("*", ""), style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Default)
            }
        }
        item {
            Button(
                onClick = {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Laporan $title SMARTKID")
                        putExtra(Intent.EXTRA_TEXT, text)
                    }
                    context.startActivity(Intent.createChooser(send, "Bagikan laporan"))
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.Share, null)
                Text("  Bagikan laporan (WhatsApp, dll.)")
            }
        }
        item {
            Text(
                "Laporan hanya dikirim bila Anda menekan tombol Bagikan. SMARTKID tidak mengirim data apa pun secara otomatis.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ------------------------------------------------------------------ Lainnya

@Composable
private fun MoreTab(vm: ParentViewModel, r: ReportState, onWiped: () -> Unit) {
    val habits by vm.habits.collectAsStateWithLifecycle()
    val appreciations by vm.appreciations.collectAsStateWithLifecycle()
    var target by remember(r.settings.dailyStudyTargetMinutes) { mutableFloatStateOf(r.settings.dailyStudyTargetMinutes.toFloat()) }
    var name by remember(r.settings.childName) { mutableStateOf(r.settings.childName) }
    var message by remember { mutableStateOf("") }
    var sentNote by remember { mutableStateOf(false) }
    var newHabit by remember { mutableStateOf("") }
    var newHabitEmoji by remember { mutableStateOf("⭐") }
    var pinDialog by remember { mutableStateOf(false) }
    var wipeDialog by remember { mutableStateOf(false) }
    var pinChanged by remember { mutableStateOf(false) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SectionCard(title = "🎯 Target belajar harian") {
                Text(StatsCalculator.formatMinutes(target.toInt()), style = MaterialTheme.typography.headlineSmall)
                Slider(
                    value = target,
                    onValueChange = { target = (it / 15f).toInt() * 15f },
                    valueRange = 30f..300f,
                    steps = 17,
                    onValueChangeFinished = { vm.setTarget(target.toInt()) },
                )
                Text(
                    "Disarankan 90–150 menit untuk hari sekolah. Target terlalu tinggi bisa membuat anak tertekan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            SectionCard(title = "💌 Kirim apresiasi") {
                Text("Pesan akan muncul di halaman Home anak.", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val quick = listOf(
                        "Bangga sama usahamu minggu ini! 🌟",
                        "Terima kasih sudah disiplin belajar 👍",
                        "Hebat, PR selesai tepat waktu! 📝",
                        "Istirahat yang cukup ya, kamu sudah berusaha keras ❤️",
                    )
                    items(quick) { q -> FilterChip(selected = false, onClick = { message = q }, label = { Text(q, maxLines = 1) }) }
                }
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it.take(300); sentNote = false },
                    label = { Text("Tulis pesan") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = { vm.sendAppreciation(message); message = ""; sentNote = true },
                    enabled = message.isNotBlank(),
                ) { Text("Kirim") }
                if (sentNote) SuccessNote("Apresiasi terkirim ke Home anak.")
                if (appreciations.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("Riwayat", style = MaterialTheme.typography.labelLarge)
                    appreciations.take(5).forEach { a ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                (if (a.seen) "👁️ " else "🕒 ") + a.message,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { vm.deleteAppreciation(a.id) }) { Icon(Icons.Filled.Delete, "Hapus") }
                        }
                    }
                }
            }
        }
        item {
            SectionCard(title = "🌱 Kebiasaan yang dilacak") {
                habits.forEach { h ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(h.emoji, fontSize = 20.sp)
                        Spacer(Modifier.width(8.dp))
                        Text(h.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = h.isActive, onCheckedChange = { vm.setHabitActive(h, it) })
                        IconButton(onClick = { vm.deleteHabit(h.id) }) { Icon(Icons.Filled.Delete, "Hapus") }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newHabitEmoji, onValueChange = { newHabitEmoji = it.take(4) },
                        modifier = Modifier.width(72.dp), singleLine = true, label = { Text("Ikon") },
                    )
                    Spacer(Modifier.width(8.dp))
                    OutlinedTextField(
                        value = newHabit, onValueChange = { newHabit = it.take(40) },
                        modifier = Modifier.weight(1f), singleLine = true, label = { Text("Kebiasaan baru") },
                    )
                    IconButton(onClick = { vm.addHabit(newHabit, newHabitEmoji); newHabit = "" }, enabled = newHabit.isNotBlank()) {
                        Icon(Icons.Filled.Add, "Tambah")
                    }
                }
            }
        }
        item {
            SectionCard(title = "👤 Profil anak") {
                OutlinedTextField(
                    value = name, onValueChange = { name = it.take(30) },
                    label = { Text("Nama panggilan") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                TextButton(onClick = { vm.setChildName(name) }, enabled = name.isNotBlank()) { Text("Simpan nama") }
            }
        }
        item {
            SectionCard(title = "🔐 Keamanan & privasi") {
                Text(
                    "Semua data hanya tersimpan di HP ini. Tidak ada fitur pengawasan tersembunyi, pembacaan pesan, atau pengiriman data otomatis.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { pinDialog = true }, modifier = Modifier.fillMaxWidth()) { Text("Ganti PIN orang tua") }
                if (pinChanged) SuccessNote("PIN berhasil diganti.")
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = { wipeDialog = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Hapus semua data", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    if (pinDialog) {
        ChangePinDialog(
            onDismiss = { pinDialog = false },
            onSave = { p -> vm.changePin(p) { pinChanged = true }; pinDialog = false },
        )
    }
    if (wipeDialog) {
        AlertDialog(
            onDismissRequest = { wipeDialog = false },
            title = { Text("Hapus semua data?") },
            text = {
                Text(
                    "Semua jadwal, riwayat tugas, kebiasaan, pesan apresiasi, nama, PIN, dan pengaturan akan dihapus permanen dari HP ini dan TIDAK dapat dikembalikan. Aplikasi akan kembali ke tampilan awal.",
                )
            },
            confirmButton = {
                TextButton(onClick = { wipeDialog = false; vm.wipeAll(onWiped) }) {
                    Text("Hapus permanen", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { wipeDialog = false }) { Text("Batal") } },
        )
    }
}

@Composable
private fun ChangePinDialog(onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var pin by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("PIN baru (4–6 angka)") },
        text = {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                PinPad(pin, onChange = { pin = it })
            }
        },
        confirmButton = { TextButton(onClick = { onSave(pin) }, enabled = PinHasher.isValidFormat(pin)) { Text("Simpan") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}
