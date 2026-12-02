package com.smartkid.app

import android.Manifest
import android.os.Build
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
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

    /** Klik lewat aksi aksesibilitas (tidak bergantung injeksi sentuhan yang sering ditolak di emulator CI). */
    private fun SemanticsNodeInteraction.tap() {
        val action = fetchSemanticsNode().config[SemanticsActions.OnClick].action
        compose.runOnUiThread { action?.invoke() }
        compose.waitForIdle()
    }

    /** Elemen yang bisa diklik dan berisi teks [text] (dicari di pohon tak-tergabung agar FAB/Tab ikut). */
    private fun click(text: String) =
        compose.onNode(
            hasClickAction() and (hasText(text) or hasAnyDescendant(hasText(text))),
            useUnmergedTree = true,
        ).tap()

    /** Tab navigasi bawah: dicari dari teks label yang bisa diklik. */
    private fun navTab(label: String) = click(label)

    private fun typePin(pin: String) = pin.forEach { click(it.toString()) }

    @Test
    fun fullAppWalkthrough() {
        compose.waitUntil(20_000) { exists("Selamat datang di SMARTKID") || exists("Motivasi hari ini") }

        // --- Onboarding (jika belum pernah) ---
        if (exists("Selamat datang di SMARTKID")) {
            compose.onNodeWithText("Nama panggilanmu").performTextInput("Raka")
            click("Lanjut")
            waitText("PIN Orang Tua")
            compose.onNodeWithText("Lewati, buat nanti").performScrollTo(); click("Lewati, buat nanti")
            waitText("Aktifkan pengingat")
            compose.onNodeWithText("Mulai pakai SMARTKID").performScrollTo(); click("Mulai pakai SMARTKID")
        }

        // --- Home ---
        waitText("Motivasi hari ini", 20_000)
        waitText("Target belajar hari ini")

        // --- Tab Jadwal ---
        navTab("Jadwal")
        waitText("Kelola")

        // --- Tab Belajar (Habit Tracker) ---
        navTab("Belajar")
        waitText("Ceklis hari ini")
        click("Modul Belajar")
        waitText("Tahap 2 sedang disiapkan")

        // --- Tab AI Coach ---
        navTab("AI Coach")
        waitText("AI Learning Coach")

        // --- Tab Profil -> Pengaturan pengingat ---
        navTab("Profil")
        waitText("Pengaturan pengingat")
        click("Pengaturan pengingat")
        waitText("Uji notifikasi")
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

        // --- Parent Mode ---
        waitText("Parent Mode")
        click("Parent Mode")
        waitText("PIN orang tua")
        if (exists("Buat PIN orang tua")) {
            typePin("1234")
            click("Lanjut")
            waitText("Ketik ulang PIN")
            typePin("1234")
            click("Simpan PIN")
        } else {
            typePin("1234")
            click("Buka")
        }
        waitText("Parent Dashboard")
        waitText("Persentase tugas selesai")

        click("Jadwal")
        waitText("jadwal aktif")
        click("Tambah jadwal")
        waitText("Jadwal baru")
        compose.onNodeWithText("Nama aktivitas").performTextInput("Tes UI Otomatis")
        compose.onNodeWithText("Simpan jadwal").performScrollTo(); click("Simpan jadwal")
        waitText("jadwal aktif")

        val container = (compose.activity.application as SmartKidApp).container
        val saved = runBlocking { container.scheduleRepository.getActive().any { it.title == "Tes UI Otomatis" } }
        assertTrue("Jadwal baru harus tersimpan di database", saved)

        click("Laporan")
        waitText("Bagikan laporan")
        click("Lainnya")
        waitText("Target belajar harian")

        // Bersihkan jadwal uji
        runBlocking {
            container.scheduleRepository.getActive().filter { it.title == "Tes UI Otomatis" }
                .forEach { container.scheduleRepository.delete(it.id) }
        }
    }
}
