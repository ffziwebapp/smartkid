package com.smartkid.app

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.service.notification.StatusBarNotification
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import com.smartkid.app.domain.model.Category
import com.smartkid.app.domain.model.Priority
import com.smartkid.app.domain.model.RepeatType
import com.smartkid.app.domain.model.ScheduleItem
import com.smartkid.app.domain.model.TaskStatus
import com.smartkid.app.notification.AlarmReceiver
import com.smartkid.app.notification.AlarmScheduler
import com.smartkid.app.notification.NotificationHelper
import com.smartkid.app.notification.SystemStatus
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime

/**
 * Uji notifikasi NYATA di perangkat/emulator: AlarmManager -> AlarmReceiver -> notifikasi,
 * lalu tombol Selesai / Tunda 10 Menit / Lewati.
 */
@RunWith(AndroidJUnit4::class)
class NotificationFlowTest {

    @get:Rule
    val permission: GrantPermissionRule =
        if (Build.VERSION.SDK_INT >= 33) GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)
        else GrantPermissionRule.grant()

    private val app = ApplicationProvider.getApplicationContext<SmartKidApp>()
    private val c = app.container
    private val nm = app.getSystemService(NotificationManager::class.java)

    private fun waitFor(timeoutMs: Long, what: String, cond: () -> Boolean) {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            if (cond()) return
            Thread.sleep(500)
        }
        throw AssertionError("Timeout menunggu: $what")
    }

    private fun notifFor(id: Long): StatusBarNotification? =
        nm.activeNotifications.firstOrNull { it.id == NotificationHelper.notificationId(id) }

    private fun pendingExists(type: String, id: Long, day: Long): Boolean {
        val intent = Intent(app, AlarmReceiver::class.java).apply {
            action = AlarmScheduler.ACTION_ALARM
            data = Uri.parse("smartkid://alarm/$type/$id/$day")
        }
        return PendingIntent.getBroadcast(
            app, id.toInt(), intent, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) != null
    }

    @Test
    fun permissionsAndExactAlarmAvailable() {
        val s = SystemStatus.read(app)
        assertTrue("Notifikasi harus diizinkan", s.notificationsAllowed)
        assertTrue("Alarm presisi harus tersedia (USE_EXACT_ALARM)", s.exactAlarmAllowed)
    }

    @Test
    fun testNotificationAppears() {
        nm.cancel(NotificationHelper.TEST_NOTIFICATION_ID)
        c.alarmScheduler.scheduleTest(delaySeconds = 3)
        waitFor(60_000, "notifikasi uji") {
            nm.activeNotifications.any { it.id == NotificationHelper.TEST_NOTIFICATION_ID }
        }
    }

    @Test
    fun scheduledNotificationWithDoneSnoozeSkipActions() = runBlocking {
        val start = LocalDateTime.now().plusMinutes(2).withSecond(0).withNano(0)
        val startMinute = start.hour * 60 + start.minute
        val day = start.toLocalDate().toEpochDay()
        val ids = (1..3).map { i ->
            c.scheduleRepository.save(
                ScheduleItem(
                    title = "UJI-AKSI-$i",
                    category = Category.MATEMATIKA,
                    priority = Priority.HIGH,
                    startMinute = startMinute,
                    endMinute = (startMinute + 30) % 1440,
                    repeatType = RepeatType.NONE,
                    dateEpochDay = day,
                    notifyEnabled = true,
                    createdEpochDay = day,
                ),
            )
        }

        try {
            // 1) Notifikasi muncul tepat waktu untuk ketiga jadwal.
            waitFor(200_000, "notifikasi jadwal") { ids.all { notifFor(it) != null } }
            val shownAt = LocalDateTime.now()
            assertTrue("Notifikasi tidak boleh muncul sebelum jam mulai", !shownAt.isBefore(start))
            assertTrue("Notifikasi terlambat lebih dari 90 detik", shownAt.isBefore(start.plusSeconds(90)))

            val n = notifFor(ids[0])!!.notification
            val titles = n.actions.map { it.title.toString() }
            assertEquals(3, titles.size)
            assertTrue(titles[0].contains("Selesai"))
            assertTrue(titles[1].contains("Tunda"))
            assertTrue(titles[2].contains("Lewati"))
            assertEquals(NotificationHelper.CHANNEL_HIGH, n.channelId)

            // Pengingat ulang terjadwal untuk prioritas tinggi.
            assertTrue("Pengingat ulang harus terjadwal", pendingExists(AlarmScheduler.TYPE_FOLLOWUP, ids[0], day))

            // 2) Tekan tombol pada notifikasi.
            fun press(id: Long, label: String) =
                notifFor(id)!!.notification.actions.first { it.title.toString().contains(label) }.actionIntent.send()
            press(ids[0], "Selesai")
            press(ids[1], "Tunda")
            press(ids[2], "Lewati")

            waitFor(20_000, "status tersimpan") {
                runBlocking {
                    c.scheduleRepository.getLog(ids[0], day)?.status == TaskStatus.DONE &&
                        c.scheduleRepository.getLog(ids[1], day)?.status == TaskStatus.SNOOZED &&
                        c.scheduleRepository.getLog(ids[2], day)?.status == TaskStatus.SKIPPED
                }
            }
            waitFor(10_000, "notifikasi hilang") { ids.none { notifFor(it) != null } }

            // 3) Tunda -> alarm tunda terpasang; Selesai/Lewati -> pengingat ulang dibatalkan.
            assertTrue("Alarm tunda 10 menit harus terpasang", pendingExists(AlarmScheduler.TYPE_SNOOZE, ids[1], day))
            assertTrue("Pengingat ulang harus dibatalkan setelah Selesai", !pendingExists(AlarmScheduler.TYPE_FOLLOWUP, ids[0], day))
            assertTrue("Pengingat ulang harus dibatalkan setelah Lewati", !pendingExists(AlarmScheduler.TYPE_FOLLOWUP, ids[2], day))
            assertNotNull(c.scheduleRepository.getLog(ids[1], day))
        } finally {
            ids.forEach { c.scheduleRepository.delete(it) }
        }
        assertNull(notifFor(ids[0]))
    }
}
