package com.smartkid.app

import android.Manifest
import android.os.Build
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Menjalankan seluruh alur UI utama di perangkat sungguhan untuk memastikan tidak ada layar yang crash:
 * onboarding -> Home -> Jadwal -> Belajar -> AI Coach -> Profil -> Pengaturan pengingat ->
 * Parent Mode (buat/masukkan PIN) -> Ringkasan/Jadwal/Laporan/Lainnya -> tambah jadwal.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class UiSmokeTest {

    @get:Rule(order = 0)
    val permission: GrantPermissionRule =
        if (Build.VERSION.SDK_INT >= 33) GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)
        else GrantPermissionRule.grant()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private fun waitText(text: String, timeout: Long = 15_000) =
        compose.waitUntilAtLeastOneExists(hasText(text, substring = true), timeout)

    private fun exists(text: String): Boolean =
        compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()

    private fun typePin(pin: String) = pin.forEach { compose.onNodeWithText(it.toString()).performClick() }

    @Test
    fun fullAppWalkthrough() {
        compose.waitUntil(20_000) { exists("Selamat datang di SMARTKID") || exists("Motivasi hari ini") }

        // --- Onboarding (jika belum pernah) ---
        if (exists("Selamat datang di SMARTKID")) {
            compose.onNodeWithText("Nama panggilanmu").performTextInput("Raka")
            compose.onNodeWithText("Lanjut").performClick()
            waitText("PIN Orang Tua")
            compose.onNodeWithText("Lewati, buat nanti").performScrollTo().performClick()
            waitText("Aktifkan pengingat")
            compose.onNodeWithText("Mulai pakai SMARTKID").performScrollTo().performClick()
        }

        // --- Home ---
        waitText("Motivasi hari ini", 20_000)
        waitText("Target belajar hari ini")

        // --- Tab Jadwal ---
        compose.onNodeWithContentDescription("Jadwal").performClick()
        waitText("Kelola")

        // --- Tab Belajar (Habit Tracker) ---
        compose.onNodeWithContentDescription("Belajar").performClick()
        waitText("Ceklis hari ini")
        compose.onNodeWithText("Modul Belajar").performClick()
        waitText("Tahap 2 sedang disiapkan")

        // --- Tab AI Coach ---
        compose.onNodeWithContentDescription("AI Coach").performClick()
        waitText("AI Learning Coach")

        // --- Tab Profil -> Pengaturan pengingat ---
        compose.onNodeWithContentDescription("Profil").performClick()
        waitText("Pengaturan pengingat")
        compose.onNodeWithText("Pengaturan pengingat").performClick()
        waitText("Uji notifikasi")
        compose.onNodeWithContentDescription("Kembali").performClick()

        // --- Parent Mode ---
        waitText("Parent Mode")
        compose.onNodeWithText("Parent Mode").performClick()
        waitText("PIN orang tua")
        if (exists("Buat PIN orang tua")) {
            typePin("1234")
            compose.onNodeWithText("Lanjut").performClick()
            waitText("Ketik ulang PIN")
            typePin("1234")
            compose.onNodeWithText("Simpan PIN").performClick()
        } else {
            typePin("1234")
            compose.onNodeWithText("Buka").performClick()
        }
        waitText("Parent Dashboard")
        waitText("Persentase tugas selesai")

        compose.onNodeWithText("Jadwal").performClick()
        waitText("jadwal aktif")
        compose.onNodeWithText("Tambah jadwal").performClick()
        waitText("Jadwal baru")
        compose.onNodeWithText("Nama aktivitas").performTextInput("Tes UI Otomatis")
        compose.onNodeWithText("Simpan jadwal").performScrollTo().performClick()
        waitText("jadwal aktif")

        val container = (compose.activity.application as SmartKidApp).container
        val saved = runBlocking { container.scheduleRepository.getActive().any { it.title == "Tes UI Otomatis" } }
        assertTrue("Jadwal baru harus tersimpan di database", saved)

        compose.onNodeWithText("Laporan").performClick()
        waitText("Bagikan laporan")
        compose.onNodeWithText("Lainnya").performClick()
        waitText("Target belajar harian")

        // Bersihkan jadwal uji
        runBlocking {
            container.scheduleRepository.getActive().filter { it.title == "Tes UI Otomatis" }
                .forEach { container.scheduleRepository.delete(it.id) }
        }
    }
}
