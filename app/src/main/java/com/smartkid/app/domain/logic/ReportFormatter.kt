package com.smartkid.app.domain.logic

import java.time.format.DateTimeFormatter
import java.util.Locale

/** Menyusun laporan teks (untuk dibagikan lewat WhatsApp, dsb.). */
object ReportFormatter {
    private val idLocale: Locale = Locale.forLanguageTag("id-ID")
    private val dayFmt = DateTimeFormatter.ofPattern("EEE, d MMM", idLocale)
    private val fullFmt = DateTimeFormatter.ofPattern("d MMMM yyyy", idLocale)

    fun build(title: String, childName: String, p: PeriodSummary, streak: Int, targetMinutes: Int): String {
        val sb = StringBuilder()
        val name = childName.ifBlank { "Anak" }
        val from = p.days.firstOrNull()?.date
        val to = p.days.lastOrNull()?.date
        sb.appendLine("📊 *Laporan $title SMARTKID*")
        sb.appendLine("👤 $name")
        if (from != null && to != null) {
            sb.appendLine("📅 " + if (from == to) from.format(fullFmt) else "${from.format(fullFmt)} – ${to.format(fullFmt)}")
        }
        sb.appendLine()
        val pct = (p.completionRate * 100).toInt()
        sb.appendLine("✅ Tugas selesai: ${p.done}/${p.total} ($pct%)")
        if (p.skipped > 0) sb.appendLine("⏭ Dilewati: ${p.skipped}")
        val days = p.days.size.coerceAtLeast(1)
        sb.appendLine("📚 Total waktu belajar: ${StatsCalculator.formatMinutes(p.studyMinutes)}")
        if (days > 1) {
            sb.appendLine("   Rata-rata ${StatsCalculator.formatMinutes(p.studyMinutes / days)}/hari (target ${StatsCalculator.formatMinutes(targetMinutes)})")
        } else {
            sb.appendLine("   Target harian ${StatsCalculator.formatMinutes(targetMinutes)}")
        }
        if (days > 1) sb.appendLine("🗓️ Hari disiplin (≥70%): ${p.disciplinedDays}/${p.activeDays}")
        sb.appendLine("🔥 Streak saat ini: $streak hari")

        val study = p.perCategory.filter { it.key.isStudy && it.value.total > 0 }
        if (study.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("*Per mata pelajaran/kegiatan belajar:*")
            study.entries.sortedByDescending { it.value.rate }.forEach { (c, st) ->
                sb.appendLine("${c.emoji} ${c.label}: ${st.done}/${st.total} (${(st.rate * 100).toInt()}%), ${StatsCalculator.formatMinutes(st.minutes)}")
            }
        }
        p.strongest.firstOrNull()?.let { sb.appendLine().appendLine("💪 Paling konsisten: ${it.first.label}") }
        if (p.needsWork.isNotEmpty()) {
            sb.appendLine("🎯 Perlu ditingkatkan: ${p.needsWork.joinToString { it.first.label }}")
        }
        if (days in 2..10) {
            sb.appendLine()
            sb.appendLine("*Harian:*")
            p.days.forEach { d ->
                val rate = d.completionRate
                sb.appendLine("• ${d.date.format(dayFmt)}: " + if (rate == null) "tidak ada jadwal" else "${d.done}/${d.total} (${(rate * 100).toInt()}%), belajar ${StatsCalculator.formatMinutes(d.studyMinutes)}")
            }
        }
        sb.appendLine()
        sb.append(encouragement(pct, p.total))
        return sb.toString()
    }

    fun encouragement(pct: Int, total: Int): String = when {
        total == 0 -> "Belum ada jadwal pada periode ini."
        pct >= 85 -> "🌟 Konsistensi sangat baik. Beri apresiasi atas usahanya!"
        pct >= 70 -> "👍 Sudah baik. Ajak anak memilih satu hal kecil untuk ditingkatkan."
        pct >= 50 -> "🙂 Cukup. Coba diskusikan kegiatan yang sering terlewat, mungkin jadwalnya perlu disesuaikan."
        else -> "🌱 Masih berproses. Fokus pada 1–2 kebiasaan inti dulu dan pastikan jadwal tidak terlalu padat."
    }
}
