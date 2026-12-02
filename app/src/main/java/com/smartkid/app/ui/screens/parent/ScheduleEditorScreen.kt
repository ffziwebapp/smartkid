package com.smartkid.app.ui.screens.parent

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.smartkid.app.SmartKidApp
import com.smartkid.app.domain.logic.ScheduleRules
import com.smartkid.app.domain.logic.StatsCalculator
import com.smartkid.app.domain.model.Category
import com.smartkid.app.domain.model.DaysMask
import com.smartkid.app.domain.model.Priority
import com.smartkid.app.domain.model.RepeatType
import com.smartkid.app.domain.model.ScheduleItem
import com.smartkid.app.ui.components.SectionCard
import com.smartkid.app.ui.components.color
import com.smartkid.app.ui.screens.ID_LOCALE
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ScheduleEditorScreen(id: Long, onDone: () -> Unit) {
    val container = (LocalContext.current.applicationContext as SmartKidApp).container
    val scope = rememberCoroutineScope()
    val today = LocalDate.now()

    var loaded by remember { mutableStateOf(id == 0L) }
    var original by remember { mutableStateOf<ScheduleItem?>(null) }
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(Category.BELAJAR_MANDIRI) }
    var description by remember { mutableStateOf("") }
    var priority by remember { mutableStateOf(Priority.MEDIUM) }
    var start by remember { mutableStateOf(16 * 60) }
    var end by remember { mutableStateOf(17 * 60) }
    var repeat by remember { mutableStateOf(RepeatType.WEEKLY) }
    var days by remember { mutableStateOf(DaysMask.WEEKDAYS) }
    var date by remember { mutableStateOf(today) }
    var notify by remember { mutableStateOf(true) }
    var remindBefore by remember { mutableStateOf(0) }
    var pickTime by remember { mutableStateOf<Int?>(null) } // 0 = mulai, 1 = selesai
    var pickDate by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(id) {
        if (id != 0L) {
            container.scheduleRepository.getById(id)?.let {
                original = it
                title = it.title; category = it.category; description = it.description
                priority = it.priority; start = it.startMinute; end = it.endMinute
                repeat = it.repeatType; days = it.daysMask
                date = it.dateEpochDay?.let(LocalDate::ofEpochDay) ?: today
                notify = it.notifyEnabled; remindBefore = it.remindBeforeMinutes
            }
            loaded = true
        }
    }

    fun save() {
        error = when {
            title.isBlank() -> "Nama aktivitas wajib diisi."
            start == end -> "Jam selesai harus berbeda dengan jam mulai."
            repeat == RepeatType.WEEKLY && days == 0 -> "Pilih minimal satu hari."
            else -> null
        }
        if (error != null) return
        val base = original
        val item = ScheduleItem(
            id = base?.id ?: 0,
            title = title.trim(),
            category = category,
            description = description.trim(),
            priority = priority,
            startMinute = start,
            endMinute = end,
            repeatType = repeat,
            daysMask = if (repeat == RepeatType.WEEKLY) days else DaysMask.ALL,
            dateEpochDay = if (repeat == RepeatType.NONE) date.toEpochDay() else null,
            notifyEnabled = notify,
            remindBeforeMinutes = remindBefore,
            createdEpochDay = base?.createdEpochDay ?: today.toEpochDay(),
        )
        scope.launch {
            container.scheduleRepository.save(item)
            withContext(Dispatchers.Main.immediate) { onDone() }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(if (id == 0L) "Jadwal baru" else "Ubah jadwal") },
                navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali") } },
                actions = {
                    if (id != 0L) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, "Hapus") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { pad ->
        if (!loaded) return@Scaffold
        Column(
            Modifier
                .padding(pad)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SectionCard {
                OutlinedTextField(
                    value = title, onValueChange = { title = it.take(60) },
                    label = { Text("Nama aktivitas") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = description, onValueChange = { description = it.take(200) },
                    label = { Text("Deskripsi / instruksi (muncul di notifikasi)") },
                    placeholder = { Text(category.defaultInstruction) },
                    modifier = Modifier.fillMaxWidth(), minLines = 2,
                )
            }

            SectionCard(title = "Kategori") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Category.entries.forEach { c ->
                        val sel = c == category
                        Text(
                            "${c.emoji} ${c.label}",
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (sel) c.color().copy(alpha = 0.2f) else Color.Transparent)
                                .border(1.dp, if (sel) c.color() else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(50))
                                .clickable { category = c }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }

            SectionCard(title = "Waktu") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TimeBox("Mulai", ScheduleRules.formatMinute(start), Modifier.weight(1f)) { pickTime = 0 }
                    TimeBox("Selesai", ScheduleRules.formatMinute(end), Modifier.weight(1f)) { pickTime = 1 }
                }
                val dur = (end - start).let { if (it < 0) it + 1440 else it }
                Text(
                    "Durasi: ${StatsCalculator.formatMinutes(dur)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }

            SectionCard(title = "Pengulangan") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RepeatType.entries.forEach { r ->
                        FilterChip(selected = repeat == r, onClick = { repeat = r }, label = { Text(r.label) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                when (repeat) {
                    RepeatType.WEEKLY -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            DayOfWeek.entries.forEach { d ->
                                val on = DaysMask.contains(days, d)
                                Text(
                                    DaysMask.shortName(d),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                        .clickable { days = DaysMask.toggle(days, d) }
                                        .padding(vertical = 8.dp),
                                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.labelLarge,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(onClick = { days = DaysMask.WEEKDAYS }) { Text("Sen–Jum") }
                            TextButton(onClick = { days = DaysMask.WEEKEND }) { Text("Sab–Min") }
                            TextButton(onClick = { days = DaysMask.ALL }) { Text("Semua") }
                        }
                    }
                    RepeatType.NONE -> {
                        TimeBox("Tanggal", date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", ID_LOCALE)), Modifier.fillMaxWidth()) {
                            pickDate = true
                        }
                    }
                    RepeatType.DAILY -> Text("Berlaku setiap hari.", style = MaterialTheme.typography.bodySmall)
                }
            }

            SectionCard(title = "Prioritas & pengingat") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Priority.entries.forEach { p ->
                        FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p.label) })
                    }
                }
                Text(
                    when (priority) {
                        Priority.HIGH -> "Muncul di atas layar. Diingatkan ulang maks. 2× (tiap 10 menit) bila belum ditandai."
                        Priority.MEDIUM -> "Muncul di atas layar. Diingatkan ulang 1× setelah 15 menit bila belum ditandai."
                        Priority.LOW -> "Notifikasi biasa tanpa pengingat ulang."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Kirim notifikasi", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    Switch(checked = notify, onCheckedChange = { notify = it })
                }
                if (notify) {
                    Text("Waktu pengingat", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0, 5, 10, 15).forEach { m ->
                            FilterChip(
                                selected = remindBefore == m,
                                onClick = { remindBefore = m },
                                label = { Text(if (m == 0) "Tepat waktu" else "$m mnt sblm") },
                            )
                        }
                    }
                }
            }

            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(onClick = { save() }, modifier = Modifier.fillMaxWidth()) { Text("Simpan jadwal") }
            Spacer(Modifier.height(24.dp))
        }
    }

    pickTime?.let { which ->
        val initial = if (which == 0) start else end
        val state = rememberTimePickerState(initialHour = initial / 60, initialMinute = initial % 60, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickTime = null },
            title = { Text(if (which == 0) "Jam mulai" else "Jam selesai") },
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(onClick = {
                    val m = state.hour * 60 + state.minute
                    if (which == 0) {
                        val dur = (end - start).let { if (it <= 0) 30 else it }
                        start = m
                        end = (m + dur) % 1440
                    } else {
                        end = m
                    }
                    pickTime = null
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickTime = null }) { Text("Batal") } },
        )
    }

    if (pickDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    pickDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Batal") } },
        ) { DatePicker(state = state) }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Hapus jadwal?") },
            text = { Text("\"$title\" tidak akan muncul lagi mulai hari ini dan pengingatnya dimatikan. Riwayat penyelesaian sebelumnya tetap tersimpan untuk laporan.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        container.scheduleRepository.delete(id)
                        withContext(Dispatchers.Main.immediate) { onDone() }
                    }
                }) { Text("Hapus", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Batal") } },
        )
    }
}

@Composable
private fun TimeBox(label: String, value: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(12.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleLarge)
    }
}
