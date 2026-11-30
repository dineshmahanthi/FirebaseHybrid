package com.buildhybridai.lab

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import java.io.ByteArrayOutputStream

/** Inputs are generated in code, so every run uses the same data and no assets are needed. */
object TestInputs {

    const val SHORT_TEXT = "In two sentences, explain why running AI on a phone helps privacy."

    const val MESSAGE_WITH_TASKS =
        "Hi! Please send the invoice to Priya by Friday, book the hall for the 12th, " +
            "and remember to call the electrician."

    private val RECEIPT_LINES = listOf(
        "GREEN LEAF MARKET",
        "Rice 5 kg        420.00",
        "Milk 2 L         128.00",
        "Tomatoes 1 kg     40.00",
        "TOTAL            588.00"
    )

    private val REPORT_LINES = listOf(
        "SITE VISIT REPORT",
        "Water pump 2 is leaking at the lower seal.",
        "Replacement seal ordered, expected in three days.",
        "Pump 1 is working normally."
    )

    /** About 5,000 words, which is above the 4,000-token on-device limit. */
    fun longText(): String = buildString {
        append("Summarise the following log in one sentence.\n")
        repeat(500) { append("Entry $it: the pump was checked and no fault was found today. ") }
    }

    fun receiptBitmap(): Bitmap {
        val bitmap = Bitmap.createBitmap(640, 400, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        drawLines(canvas, RECEIPT_LINES, textSize = 34f, x = 30f)
        return bitmap
    }

    fun reportPdf(): ByteArray {
        val document = PdfDocument()
        val page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        drawLines(page.canvas, REPORT_LINES, textSize = 16f, x = 40f)
        document.finishPage(page)
        val output = ByteArrayOutputStream()
        document.writeTo(output)
        document.close()
        return output.toByteArray()
    }

    private fun drawLines(canvas: Canvas, lines: List<String>, textSize: Float, x: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            this.textSize = textSize
            typeface = android.graphics.Typeface.MONOSPACE
        }
        lines.forEachIndexed { index, line ->
            canvas.drawText(line, x, textSize * 2 * (index + 1), paint)
        }
    }
}
