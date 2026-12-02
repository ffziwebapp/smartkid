package com.smartkid.app.domain.logic

import com.smartkid.app.domain.model.Category
import com.smartkid.app.domain.model.Category.*
import com.smartkid.app.domain.model.DaysMask
import com.smartkid.app.domain.model.Habit
import com.smartkid.app.domain.model.Priority
import com.smartkid.app.domain.model.Priority.*
import com.smartkid.app.domain.model.RepeatType
import com.smartkid.app.domain.model.ScheduleItem

enum class ScheduleTemplate(val label: String, val description: String) {
    SCHOOL_DAY("Template hari sekolah", "Senin–Jumat, mulai bangun 05.00 sampai tidur 21.30"),
    HOLIDAY("Template hari libur", "Sabtu–Minggu, lebih santai dengan waktu keluarga dan hiburan"),
}

object Templates {

    private fun t(h: Int, m: Int) = h * 60 + m

    private data class Row(
        val start: Int, val end: Int, val title: String, val cat: Category,
        val prio: Priority, val notify: Boolean, val desc: String = "",
    )

    private val school = listOf(
        Row(t(5, 0), t(5, 30), "Bangun tidur", ISTIRAHAT, HIGH, true, "Bangun, minum air putih, rapikan tempat tidur."),
        Row(t(5, 30), t(6, 0), "Mandi dan persiapan", ISTIRAHAT, LOW, false, "Mandi, pakai seragam, cek isi tas."),
        Row(t(6, 0), t(6, 30), "Sarapan", KELUARGA, LOW, false, "Sarapan bergizi supaya kuat belajar."),
        Row(t(6, 30), t(7, 0), "Berangkat sekolah", SEKOLAH, MEDIUM, true, "Cek buku, PR, dan bekal sebelum berangkat."),
        Row(t(7, 0), t(14, 30), "Sekolah", SEKOLAH, LOW, false, "Belajar di sekolah."),
        Row(t(15, 0), t(16, 0), "Istirahat", ISTIRAHAT, LOW, false, "Makan siang dan istirahat setelah sekolah."),
        Row(t(16, 0), t(17, 0), "Belajar Matematika", MATEMATIKA, HIGH, true, "Ulangi materi hari ini dan kerjakan 5–10 soal latihan."),
        Row(t(17, 0), t(17, 30), "Bahasa Inggris", BAHASA_INGGRIS, MEDIUM, true, "Pelajari 5 kosakata baru dan buat kalimatnya."),
        Row(t(17, 30), t(18, 30), "Olahraga atau badminton", OLAHRAGA, MEDIUM, true, "Sesuai jadwal latihan. Pemanasan dulu ya."),
        Row(t(18, 30), t(19, 30), "Ibadah dan kegiatan keluarga", IBADAH, MEDIUM, true, "Ibadah lalu makan malam bersama keluarga."),
        Row(t(19, 30), t(20, 15), "Mengerjakan PR", PR, HIGH, true, "Selesaikan PR untuk besok. Tandai soal yang sulit."),
        Row(t(20, 15), t(20, 45), "Latihan TKA", TKA, HIGH, true, "Kerjakan latihan soal TKA dengan tenang."),
        Row(t(20, 45), t(21, 0), "Membaca buku", MEMBACA, LOW, true, "Baca minimal 10 halaman."),
        Row(t(21, 0), t(21, 30), "Evaluasi harian", BELAJAR_MANDIRI, MEDIUM, true, "Ingat lagi apa yang berhasil hari ini dan siapkan tas untuk besok."),
        Row(t(21, 30), t(22, 0), "Tidur", ISTIRAHAT, HIGH, true, "Simpan HP, matikan lampu, tidur cukup 7–8 jam."),
    )

    private val holiday = listOf(
        Row(t(5, 30), t(6, 0), "Bangun dan ibadah pagi", IBADAH, MEDIUM, true, "Bangun, ibadah, rapikan tempat tidur."),
        Row(t(6, 0), t(7, 30), "Olahraga pagi / badminton", OLAHRAGA, MEDIUM, true, "Jogging, bersepeda, atau badminton."),
        Row(t(7, 30), t(8, 30), "Sarapan dan merapikan kamar", KELUARGA, LOW, false, "Bantu rapikan rumah juga ya."),
        Row(t(8, 30), t(9, 15), "Membaca buku", MEMBACA, LOW, true, "Baca buku pilihanmu sendiri."),
        Row(t(9, 30), t(10, 30), "Belajar mandiri (review mingguan)", BELAJAR_MANDIRI, MEDIUM, true, "Ulangi materi minggu ini yang masih sulit."),
        Row(t(10, 30), t(12, 0), "Waktu bebas / hiburan", HIBURAN, LOW, false, "Nikmati waktu santaimu."),
        Row(t(12, 0), t(13, 0), "Ibadah dan makan siang", IBADAH, MEDIUM, true, ""),
        Row(t(13, 0), t(14, 30), "Istirahat siang", ISTIRAHAT, LOW, false, ""),
        Row(t(15, 0), t(17, 0), "Aktivitas keluarga", KELUARGA, LOW, false, "Jalan-jalan, membantu orang tua, atau bermain bersama."),
        Row(t(18, 0), t(19, 30), "Ibadah dan makan malam keluarga", IBADAH, MEDIUM, true, ""),
        Row(t(19, 30), t(20, 0), "English santai", BAHASA_INGGRIS, LOW, true, "Tonton video atau baca cerita pendek berbahasa Inggris."),
        Row(t(20, 0), t(21, 0), "Hiburan", HIBURAN, LOW, false, ""),
        Row(t(21, 0), t(21, 30), "Evaluasi mingguan", BELAJAR_MANDIRI, MEDIUM, true, "Lihat pencapaian minggu ini dan rencanakan minggu depan."),
        Row(t(21, 30), t(22, 0), "Tidur", ISTIRAHAT, HIGH, true, "Tidur cukup supaya segar besok."),
    )

    fun build(template: ScheduleTemplate, todayEpochDay: Long): List<ScheduleItem> {
        val (rows, mask) = when (template) {
            ScheduleTemplate.SCHOOL_DAY -> school to DaysMask.WEEKDAYS
            ScheduleTemplate.HOLIDAY -> holiday to DaysMask.WEEKEND
        }
        return rows.map {
            ScheduleItem(
                title = it.title,
                category = it.cat,
                description = it.desc,
                priority = it.prio,
                startMinute = it.start,
                endMinute = it.end,
                repeatType = RepeatType.WEEKLY,
                daysMask = mask,
                notifyEnabled = it.notify,
                createdEpochDay = todayEpochDay,
            )
        }
    }

    val defaultHabits = listOf(
        Habit(name = "Bangun tepat waktu", emoji = "⏰", sortOrder = 0),
        Habit(name = "Merapikan tempat tidur", emoji = "🛏️", sortOrder = 1),
        Habit(name = "Membaca buku", emoji = "📖", sortOrder = 2),
        Habit(name = "Belajar mandiri", emoji = "📚", sortOrder = 3),
        Habit(name = "Olahraga", emoji = "🏃", sortOrder = 4),
        Habit(name = "Mengurangi penggunaan HP", emoji = "📵", sortOrder = 5),
        Habit(name = "Tidur tepat waktu", emoji = "🌙", sortOrder = 6),
    )
}

object Motivation {
    private val quotes = listOf(
        "Sedikit demi sedikit, lama-lama jadi bukit. Belajar 30 menit hari ini sudah sangat berarti.",
        "Kamu tidak harus sempurna, cukup lebih baik dari kemarin.",
        "Salah itu bagian dari belajar. Yang penting kamu tahu kenapa salahnya.",
        "Disiplin adalah memilih apa yang kamu inginkan nanti dibanding yang kamu inginkan sekarang.",
        "Fokus 25 menit, istirahat 5 menit. Otakmu akan berterima kasih.",
        "Pemahaman lebih penting daripada hafalan. Tanyakan 'kenapa?' pada setiap materi.",
        "Tidur cukup juga bagian dari belajar. Otak menyimpan pelajaran saat kamu tidur.",
        "Hari yang berat bukan berarti kamu gagal. Besok bisa dicoba lagi.",
        "Setiap soal yang kamu kerjakan membuatmu sedikit lebih jago.",
        "Mulai saja dulu. Semangat biasanya datang setelah kamu memulai.",
        "Bandingkan dirimu dengan dirimu kemarin, bukan dengan orang lain.",
        "Juara badminton pun berlatih setiap hari. Belajar juga begitu.",
        "Catat hal yang sulit, lalu tanyakan. Bertanya itu tanda berani.",
        "Kebiasaan kecil yang konsisten mengalahkan usaha besar yang jarang.",
        "Selesaikan satu tugas dulu. Rasa lega setelahnya itu luar biasa.",
        "HP bisa menunggu, masa depanmu sedang kamu bangun sekarang.",
        "Istirahat bukan malas, istirahat itu mengisi ulang energi.",
        "Kamu lebih mampu dari yang kamu kira.",
        "Belajar Bahasa Inggris 15 menit sehari = lebih dari 90 jam setahun!",
        "Hari ini adalah kesempatan baru untuk berkembang.",
        "Orang hebat bukan yang tidak pernah jatuh, tapi yang selalu bangkit lagi.",
        "Rencanakan harimu, lalu jalani rencanamu.",
        "Pelan-pelan tidak apa-apa, asal tidak berhenti.",
        "Terima kasih sudah berusaha hari ini. Itu sudah keren.",
        "Ilmu yang kamu pelajari hari ini adalah bekal untuk mimpimu nanti.",
        "Coba jelaskan materi ke dirimu sendiri. Kalau bisa menjelaskan, berarti kamu paham.",
        "Satu halaman buku sehari lebih baik daripada tidak sama sekali.",
        "Badan sehat, pikiran segar, belajar pun lancar.",
        "Kegagalan adalah data, bukan vonis.",
        "Bangga pada dirimu untuk setiap langkah kecil.",
    )

    fun forDay(epochDay: Long): String = quotes[(epochDay % quotes.size).toInt().let { if (it < 0) it + quotes.size else it }]
}
