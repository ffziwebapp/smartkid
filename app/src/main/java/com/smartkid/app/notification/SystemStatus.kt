package com.smartkid.app.notification

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings

/** Status izin & pengaturan HP yang memengaruhi keandalan notifikasi. */
data class ReliabilityStatus(
    val notificationsAllowed: Boolean,
    val exactAlarmAllowed: Boolean,
    val batteryOptimizationIgnored: Boolean,
    val powerSaveOn: Boolean,
) {
    val allGood: Boolean get() = notificationsAllowed && exactAlarmAllowed && batteryOptimizationIgnored
}

object SystemStatus {

    fun read(context: Context): ReliabilityStatus {
        val pm = context.getSystemService(PowerManager::class.java)
        val am = context.getSystemService(AlarmManager::class.java)
        return ReliabilityStatus(
            notificationsAllowed = NotificationHelper.canPost(context),
            exactAlarmAllowed = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms(),
            batteryOptimizationIgnored = pm.isIgnoringBatteryOptimizations(context.packageName),
            powerSaveOn = pm.isPowerSaveMode,
        )
    }

    fun appNotificationSettings(context: Context): Intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun exactAlarmSettings(context: Context): Intent =
        if (Build.VERSION.SDK_INT >= 31) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else appDetails(context)

    @SuppressLint("BatteryLife")
    fun requestIgnoreBatteryOptimization(context: Context): Intent =
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun batteryOptimizationList(): Intent =
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun appDetails(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Panduan khusus merek HP yang dikenal agresif membatasi aplikasi di latar belakang. */
    fun brandGuide(): Pair<String, List<String>> {
        val brand = Build.MANUFACTURER.lowercase()
        val general = listOf(
            "Buka Pengaturan → Aplikasi → SMARTKID → Baterai → pilih \"Tidak dibatasi\" / \"Unrestricted\".",
            "Pastikan notifikasi SMARTKID diizinkan dan kategori \"Pengingat jadwal penting\" aktif.",
            "Jangan menutup paksa (force stop) SMARTKID dari daftar aplikasi terbaru.",
        )
        val specific = when {
            brand.contains("xiaomi") || brand.contains("redmi") || brand.contains("poco") -> "Xiaomi / Redmi / POCO" to listOf(
                "Pengaturan → Aplikasi → Kelola aplikasi → SMARTKID → Mulai otomatis (Autostart): AKTIFKAN.",
                "Di menu yang sama → Penghemat baterai → pilih \"Tidak ada batasan\".",
                "Buka daftar aplikasi terbaru, tahan kartu SMARTKID, lalu ketuk ikon gembok agar tidak ditutup otomatis.",
            )
            brand.contains("oppo") || brand.contains("realme") || brand.contains("oneplus") -> "OPPO / realme / OnePlus" to listOf(
                "Pengaturan → Baterai → Pengaturan lainnya / Optimalkan penggunaan baterai → SMARTKID → Jangan optimalkan.",
                "Pengaturan → Aplikasi → SMARTKID → Penggunaan baterai → izinkan Aktivitas latar belakang dan Mulai otomatis.",
                "Kunci SMARTKID di daftar aplikasi terbaru (tarik kartu ke bawah / ikon gembok).",
            )
            brand.contains("vivo") || brand.contains("iqoo") -> "vivo / iQOO" to listOf(
                "Pengaturan → Baterai → Konsumsi daya latar belakang tinggi → aktifkan untuk SMARTKID.",
                "i Manager / Pengaturan → Aplikasi → Mulai otomatis → aktifkan SMARTKID.",
                "Kunci SMARTKID di daftar aplikasi terbaru.",
            )
            brand.contains("samsung") -> "Samsung" to listOf(
                "Pengaturan → Aplikasi → SMARTKID → Baterai → pilih \"Tidak dibatasi\".",
                "Pengaturan → Perawatan baterai → Batas penggunaan latar belakang → pastikan SMARTKID TIDAK ada di \"Aplikasi tidur\" atau \"Aplikasi tidur nyenyak\".",
            )
            brand.contains("huawei") || brand.contains("honor") -> "Huawei / Honor" to listOf(
                "Pengaturan → Baterai → Peluncuran aplikasi → SMARTKID → kelola manual, aktifkan semua (mulai otomatis, mulai sekunder, berjalan di latar).",
            )
            brand.contains("infinix") || brand.contains("tecno") || brand.contains("itel") -> "Infinix / Tecno / itel" to listOf(
                "Phone Master / Pengaturan → Manajemen daya → Mulai otomatis → aktifkan SMARTKID.",
                "Pengaturan → Baterai → Penghemat daya aplikasi → SMARTKID → Tidak dibatasi.",
            )
            else -> "Android" to emptyList()
        }
        return specific.first to (specific.second + general)
    }
}
