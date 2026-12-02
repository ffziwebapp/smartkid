package com.smartkid.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.smartkid.app.domain.model.Category
import com.smartkid.app.domain.model.Priority
import com.smartkid.app.domain.model.RepeatType
import com.smartkid.app.domain.model.ScheduleItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDateTime

/**
 * Pengait uji (khusus build debug): membuat jadwal sekali-jalan X menit dari sekarang,
 * dipakai skrip uji emulator untuk menguji notifikasi saat aplikasi ditutup, mode hemat baterai, dan restart.
 * adb shell am broadcast -n com.smartkid.app.debug/com.smartkid.app.DebugHookReceiver \
 *   -a com.smartkid.app.debug.SEED --ei minutes 3 --es title UJI
 */
class DebugHookReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == "com.smartkid.app.debug.CHECK") {
            // Diagnosis: daftar judul notifikasi SMARTKID yang sedang tampil.
            val nm = context.getSystemService(android.app.NotificationManager::class.java)
            val titles = nm.activeNotifications.joinToString("|") {
                it.notification.extras.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString() ?: "?"
            }
            setResultData("ACTIVE[$titles]")
            return
        }
        val minutes = intent.getIntExtra("minutes", 2)
        val title = intent.getStringExtra("title") ?: "UJI_OTOMATIS"
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val c = (context.applicationContext as SmartKidApp).container
                val start = LocalDateTime.now().plusMinutes(minutes.toLong()).withSecond(0).withNano(0)
                val startMinute = start.hour * 60 + start.minute
                val id = c.scheduleRepository.save(
                    ScheduleItem(
                        title = title,
                        category = Category.MATEMATIKA,
                        description = "Jadwal uji otomatis",
                        priority = Priority.HIGH,
                        startMinute = startMinute,
                        endMinute = (startMinute + 30) % 1440,
                        repeatType = RepeatType.NONE,
                        dateEpochDay = start.toLocalDate().toEpochDay(),
                        notifyEnabled = true,
                        createdEpochDay = start.toLocalDate().toEpochDay(),
                    ),
                )
                Log.i("SMARTKID_TEST", "SEED id=$id title=$title start=$start")
            } finally {
                pending.finish()
            }
        }
    }
}
