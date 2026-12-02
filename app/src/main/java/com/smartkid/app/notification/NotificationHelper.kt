package com.smartkid.app.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.smartkid.app.MainActivity
import com.smartkid.app.R
import com.smartkid.app.domain.logic.ScheduleRules
import com.smartkid.app.domain.model.Priority
import com.smartkid.app.domain.model.ScheduleItem

object NotificationHelper {
    const val CHANNEL_HIGH = "schedule_high"
    const val CHANNEL_NORMAL = "schedule_normal"
    const val TEST_NOTIFICATION_ID = 1
    const val MAX_SNOOZES = 3

    fun notificationId(scheduleId: Long): Int = 1000 + scheduleId.toInt()

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val high = NotificationChannel(
            CHANNEL_HIGH, "Pengingat jadwal penting", NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Pengingat jadwal prioritas tinggi dan sedang (muncul di bagian atas layar)."
            enableVibration(true)
            setShowBadge(true)
        }
        val normal = NotificationChannel(
            CHANNEL_NORMAL, "Pengingat jadwal ringan", NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Pengingat jadwal prioritas rendah."
            setShowBadge(true)
        }
        nm.createNotificationChannels(listOf(high, normal))
    }

    fun canPost(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return false
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun openAppIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun actionIntent(context: Context, action: String, scheduleId: Long, epochDay: Long): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java).apply {
            this.action = action
            data = Uri.parse("smartkid://action/$action/$scheduleId/$epochDay")
            putExtra(AlarmScheduler.EXTRA_SCHEDULE_ID, scheduleId)
            putExtra(AlarmScheduler.EXTRA_EPOCH_DAY, epochDay)
        }
        return PendingIntent.getBroadcast(
            context, scheduleId.toInt(), intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    /**
     * @param reminderIndex 0 = notifikasi utama, 1.. = pengingat ulang.
     */
    fun showSchedule(
        context: Context,
        item: ScheduleItem,
        epochDay: Long,
        reminderIndex: Int,
        snoozeCount: Int,
        fromSnooze: Boolean,
    ) {
        if (!canPost(context)) return
        val channel = if (item.priority == Priority.LOW) CHANNEL_NORMAL else CHANNEL_HIGH
        val instruction = item.description.ifBlank { item.category.defaultInstruction }
        val prefix = when {
            fromSnooze -> "⏰ Waktunya lanjut! "
            reminderIndex > 0 -> "🔔 Pengingat ke-${reminderIndex + 1}: "
            else -> ""
        }
        val title = "${item.category.emoji} ${item.title}"
        val text = "$prefix${ScheduleRules.formatRange(item)} · $instruction"

        val builder = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_smartkid)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(
                if (item.priority == Priority.LOW) NotificationCompat.PRIORITY_DEFAULT
                else NotificationCompat.PRIORITY_HIGH,
            )
            .setColor(item.category.colorHex.toInt())
            .setContentIntent(openAppIntent(context))
            .setAutoCancel(true)
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)
            .addAction(0, "✅ Selesai", actionIntent(context, NotificationActionReceiver.ACTION_DONE, item.id, epochDay))

        if (snoozeCount < MAX_SNOOZES) {
            builder.addAction(0, "⏸ Tunda 10 Menit", actionIntent(context, NotificationActionReceiver.ACTION_SNOOZE, item.id, epochDay))
        }
        builder.addAction(0, "⏭ Lewati", actionIntent(context, NotificationActionReceiver.ACTION_SKIP, item.id, epochDay))

        try {
            NotificationManagerCompat.from(context).notify(notificationId(item.id), builder.build())
        } catch (_: SecurityException) {
            // Izin notifikasi dicabut pengguna.
        }
    }

    fun showTest(context: Context) {
        if (!canPost(context)) return
        val text = "Notifikasi SMARTKID berfungsi walaupun aplikasi ditutup. 👍"
        val n = NotificationCompat.Builder(context, CHANNEL_HIGH)
            .setSmallIcon(R.drawable.ic_stat_smartkid)
            .setContentTitle("🔔 Tes notifikasi berhasil")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(openAppIntent(context))
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(TEST_NOTIFICATION_ID, n)
        } catch (_: SecurityException) {
        }
    }

    fun cancel(context: Context, scheduleId: Long) {
        NotificationManagerCompat.from(context).cancel(notificationId(scheduleId))
    }
}
