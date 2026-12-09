package com.tabby.app.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.tabby.app.core.Export
import com.tabby.app.core.Money
import com.tabby.app.sync.GroupState
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Writes a group out as CSV or PDF and opens the share sheet. Files live in the app's cache only. */
object ExportFiles {
    private fun dir(ctx: Context) = File(ctx.cacheDir, "exports").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
    private fun safe(name: String) = name.replace(Regex("[^A-Za-z0-9 _-]"), "").trim().ifBlank { "Tabby" }

    fun share(ctx: Context, f: File, mime: String) {
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
        ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_SUBJECT, f.nameWithoutExtension).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Export ${f.nameWithoutExtension}"))
    }

    fun csv(ctx: Context, s: GroupState) = File(dir(ctx), "${safe(s.name)}.csv").apply { writeText(Export.csv(s)) }.also { share(ctx, it, "text/csv") }

    fun pdf(ctx: Context, s: GroupState) {
        val doc = PdfDocument()
        val w = 595; val h = 842; val m = 40f
        val title = Paint().apply { textSize = 22f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val head = Paint().apply { textSize = 12f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val body = Paint().apply { textSize = 11f; isAntiAlias = true }
        val grey = Paint(body).apply { color = 0xFF6B6660.toInt() }
        val right = Paint(body).apply { textAlign = Paint.Align.RIGHT }
        val rightHead = Paint(head).apply { textAlign = Paint.Align.RIGHT }
        val day = SimpleDateFormat("d MMM yyyy", Locale.getDefault())
        var n = 0
        var page = doc.startPage(PdfDocument.PageInfo.Builder(w, h, ++n).create())
        var y = m + 10
        fun line(dy: Float = 18f) {
            y += dy
            if (y > h - m) { doc.finishPage(page); page = doc.startPage(PdfDocument.PageInfo.Builder(w, h, ++n).create()); y = m + 10 }
        }
        val cv = { page.canvas }
        cv().drawText(s.name, m, y, title); line(20f)
        cv().drawText("Exported from Tabby on ${day.format(Date())} · ${s.members.size} people", m, y, grey); line(30f)
        cv().drawText("Who", m, y, head); cv().drawText("Paid", 330f, y, rightHead); cv().drawText("Share", 430f, y, rightHead); cv().drawText("Balance", w - m, y, rightHead); line()
        Export.summary(s).forEach { p ->
            cv().drawText(p.name, m, y, body); cv().drawText(Money.format(p.paid), 330f, y, right); cv().drawText(Money.format(p.share), 430f, y, right)
            cv().drawText(when { p.net > 0 -> "gets back ${Money.format(p.net)}"; p.net < 0 -> "owes ${Money.format(-p.net)}"; else -> "settled" }, w - m, y, right); line()
        }
        line(14f)
        cv().drawText("Date", m, y, head); cv().drawText("What", 130f, y, head); cv().drawText("Paid by", 360f, y, head); cv().drawText("Amount", w - m, y, rightHead); line()
        val rows = s.expenses.map { Triple(it.at, it.title, s.memberName(it.paidBy) to Money.format(it.amount)) } +
            s.payments.filter { it.confirmed }.map { Triple(it.at, "${s.memberName(it.from)} paid ${s.memberName(it.to)}", "" to Money.format(it.amount)) }
        rows.sortedBy { it.first }.forEach { (at, what, r) ->
            cv().drawText(day.format(Date(at)), m, y, grey)
            cv().drawText(if (what.length > 38) what.take(37) + "…" else what, 130f, y, body)
            cv().drawText(r.first.take(22), 360f, y, body); cv().drawText(r.second, w - m, y, right); line()
        }
        doc.finishPage(page)
        val f = File(dir(ctx), "${safe(s.name)}.pdf")
        f.outputStream().use { doc.writeTo(it) }
        doc.close()
        share(ctx, f, "application/pdf")
    }
}
