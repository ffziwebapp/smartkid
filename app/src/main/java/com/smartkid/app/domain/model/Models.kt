package com.smartkid.app.domain.model

import java.time.DayOfWeek

/** Kategori kegiatan sesuai spesifikasi. [isStudy] = dihitung sebagai waktu belajar. */
enum class Category(
    val label: String,
    val emoji: String,
    val colorHex: Long,
    val isStudy: Boolean,
    val defaultInstruction: String,
) {
    SEKOLAH("Sekolah", "🏫", 0xFF6366F1, false, "Semangat di sekolah! Perhatikan guru dan catat hal penting."),
    BELAJAR_MANDIRI("Belajar mandiri", "📚", 0xFF0EA5E9, true, "Siapkan buku dan alat tulis. Fokus belajar, simpan HP sejenak."),
    PR("Pekerjaan rumah", "📝", 0xFFF97316, true, "Kerjakan PR satu per satu. Tandai soal yang sulit untuk ditanyakan."),
    BAHASA_INGGRIS("Bahasa Inggris", "🇬🇧", 0xFF14B8A6, true, "Time for English! Pelajari kosakata baru dan coba ucapkan dengan suara."),
    MATEMATIKA("Matematika", "➗", 0xFF8B5CF6, true, "Siapkan buku Matematika. Kerjakan latihan soal, pahami caranya, bukan hanya jawabannya."),
    TKA("Persiapan TKA", "🎯", 0xFFE11D48, true, "Latihan TKA: kerjakan soal dengan tenang dan cek kembali jawabanmu."),
    MEMBACA("Membaca buku", "📖", 0xFF84CC16, true, "Baca buku favoritmu. Coba ceritakan ulang isinya dalam 2 kalimat."),
    OLAHRAGA("Olahraga & badminton", "🏸", 0xFF22C55E, false, "Waktunya bergerak! Pemanasan dulu dan jangan lupa minum air."),
    IBADAH("Ibadah", "🕌", 0xFF10B981, false, "Waktunya ibadah. Tenangkan hati dan pikiran."),
    ISTIRAHAT("Istirahat", "😴", 0xFF94A3B8, false, "Istirahat sejenak agar tubuh dan pikiran segar kembali."),
    KELUARGA("Aktivitas keluarga", "👨‍👩‍👧", 0xFFEC4899, false, "Luangkan waktu bersama keluarga."),
    HIBURAN("Hiburan", "🎮", 0xFFF59E0B, false, "Waktu santai! Nikmati, tapi tetap ingat batas waktunya ya.");

    companion object {
        fun fromName(name: String?): Category = entries.firstOrNull { it.name == name } ?: BELAJAR_MANDIRI
    }
}

enum class Priority(val label: String, val maxFollowUps: Int, val followUpIntervalMinutes: Int) {
    LOW("Rendah", 0, 0),
    MEDIUM("Sedang", 1, 15),
    HIGH("Tinggi", 2, 10);

    companion object {
        fun fromName(name: String?): Priority = entries.firstOrNull { it.name == name } ?: MEDIUM
    }
}

enum class RepeatType(val label: String) {
    NONE("Sekali"),
    DAILY("Setiap hari"),
    WEEKLY("Hari tertentu");

    companion object {
        fun fromName(name: String?): RepeatType = entries.firstOrNull { it.name == name } ?: NONE
    }
}

enum class TaskStatus(val label: String) {
    PENDING("Belum"),
    DONE("Selesai"),
    SKIPPED("Dilewati"),
    SNOOZED("Ditunda");

    companion object {
        fun fromName(name: String?): TaskStatus = entries.firstOrNull { it.name == name } ?: PENDING
    }
}

/** Bitmask hari: Senin = bit 0 ... Minggu = bit 6. */
object DaysMask {
    const val WEEKDAYS = 0b0011111
    const val WEEKEND = 0b1100000
    const val ALL = 0b1111111

    fun bit(day: DayOfWeek): Int = 1 shl (day.value - 1)
    fun contains(mask: Int, day: DayOfWeek): Boolean = mask and bit(day) != 0
    fun toggle(mask: Int, day: DayOfWeek): Int = mask xor bit(day)

    private val shortNames = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")
    fun shortName(day: DayOfWeek): String = shortNames[day.value - 1]

    fun describe(mask: Int): String = when (mask) {
        ALL -> "Setiap hari"
        WEEKDAYS -> "Senin–Jumat"
        WEEKEND -> "Sabtu–Minggu"
        0 -> "Tidak ada hari"
        else -> DayOfWeek.entries.filter { contains(mask, it) }.joinToString(", ") { shortName(it) }
    }
}

data class ScheduleItem(
    val id: Long = 0,
    val title: String,
    val category: Category,
    val description: String = "",
    val priority: Priority = Priority.MEDIUM,
    /** Menit sejak 00:00, mis. 16:30 = 990. */
    val startMinute: Int,
    val endMinute: Int,
    val repeatType: RepeatType = RepeatType.DAILY,
    val daysMask: Int = DaysMask.ALL,
    /** Untuk jadwal sekali: tanggal (epochDay). Untuk jadwal berulang: tanggal mulai berlaku (boleh null). */
    val dateEpochDay: Long? = null,
    val notifyEnabled: Boolean = true,
    /** Notifikasi muncul X menit sebelum jam mulai (0 = tepat waktu). */
    val remindBeforeMinutes: Int = 0,
    val createdEpochDay: Long,
    val deletedEpochDay: Long? = null,
) {
    val durationMinutes: Int get() = ((endMinute - startMinute).let { if (it < 0) it + 24 * 60 else it })
    val isDeleted: Boolean get() = deletedEpochDay != null
}

/** Satu kemunculan jadwal pada tanggal tertentu, beserta statusnya. */
data class Occurrence(
    val item: ScheduleItem,
    val epochDay: Long,
    val status: TaskStatus,
    val completedAtMillis: Long? = null,
    val snoozeCount: Int = 0,
)

data class TaskLog(
    val scheduleId: Long,
    val epochDay: Long,
    val status: TaskStatus,
    val updatedAtMillis: Long,
    val snoozeCount: Int = 0,
)

data class Habit(
    val id: Long = 0,
    val name: String,
    val emoji: String,
    val isActive: Boolean = true,
    val sortOrder: Int = 0,
)

data class Appreciation(
    val id: Long = 0,
    val message: String,
    val createdAtMillis: Long,
    val seen: Boolean = false,
)
