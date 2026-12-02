package com.smartkid.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.smartkid.app.domain.model.DaysMask
import com.smartkid.app.domain.model.Occurrence
import com.smartkid.app.domain.model.TaskStatus
import com.smartkid.app.ui.Routes
import com.smartkid.app.ui.ScheduleViewModel
import com.smartkid.app.ui.appViewModel
import com.smartkid.app.ui.components.EmptyState
import com.smartkid.app.ui.components.OccurrenceRow
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun ScheduleScreen(nav: NavHostController) {
    val vm = appViewModel { ScheduleViewModel(it) }
    val date by vm.selectedDate.collectAsStateWithLifecycle()
    val list by vm.occurrences.collectAsStateWithLifecycle()
    var detail by remember { mutableStateOf<Occurrence?>(null) }
    val today = LocalDate.now()
    val nowMin = LocalTime.now().let { it.hour * 60 + it.minute }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Jadwal", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = { nav.navigate(Routes.PARENT_GATE) }) {
                    Icon(Icons.Filled.Lock, null)
                    Text("  Kelola")
                }
            }
            Text(
                date.format(dateLongFormat),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            WeekStrip(date, today, onSelect = vm::select)
        }

        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (list.isEmpty()) {
                item { EmptyState("🗓️", "Tidak ada jadwal", "Belum ada kegiatan di tanggal ini.") }
            }
            items(list, key = { it.item.id }) { o ->
                val isToday = date == today
                OccurrenceRow(
                    occ = o,
                    isPast = date.isBefore(today) || (isToday && nowMin >= o.item.endMinute),
                    isNow = isToday && nowMin in o.item.startMinute until o.item.endMinute,
                    onToggleDone = {
                        if (!date.isAfter(today)) {
                            vm.setStatus(o, if (o.status == TaskStatus.DONE) TaskStatus.PENDING else TaskStatus.DONE)
                        }
                    },
                    onClick = { detail = o },
                )
            }
            item {
                Text(
                    "Jadwal disusun oleh orang tua. Ketuk \"Kelola\" (perlu PIN) untuk menambah atau mengubah jadwal.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
        }
    }

    detail?.let { o ->
        OccurrenceDialog(o, onDismiss = { detail = null }) { st ->
            if (!date.isAfter(today)) vm.setStatus(o, st)
            detail = null
        }
    }
}

@Composable
fun WeekStrip(selected: LocalDate, today: LocalDate, onSelect: (LocalDate) -> Unit) {
    val monday = selected.with(DayOfWeek.MONDAY)
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onSelect(selected.minusWeeks(1)) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Minggu sebelumnya") }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (i in 0..6) {
                val d = monday.plusDays(i.toLong())
                val isSel = d == selected
                val isToday = d == today
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            when {
                                isSel -> MaterialTheme.colorScheme.primary
                                isToday -> MaterialTheme.colorScheme.primaryContainer
                                else -> Color.Transparent
                            },
                        )
                        .clickable { onSelect(d) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val c = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    Text(DaysMask.shortName(d.dayOfWeek), style = MaterialTheme.typography.labelSmall, color = c)
                    Text(d.format(DateTimeFormatter.ofPattern("d")), style = MaterialTheme.typography.titleMedium, color = c)
                }
            }
        }
        IconButton(onClick = { onSelect(selected.plusWeeks(1)) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Minggu berikutnya") }
    }
}
