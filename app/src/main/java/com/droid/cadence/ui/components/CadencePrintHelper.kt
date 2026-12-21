package com.droid.cadence.ui.components

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import com.droid.cadence.domain.model.CadenceSettings
import com.droid.cadence.domain.model.Playlist
import com.droid.cadence.domain.tempo.TempoEngine
import java.io.FileOutputStream
import java.util.Locale

object CadencePrintHelper {

    fun printPaceSheet(
        activity: Activity,
        playlist: Playlist,
        settings: CadenceSettings
    ): Boolean {
        val printManager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return false
        val jobName = "Cadence - ${playlist.name} (${settings.targetBpm} BPM)"
        printManager.print(jobName, PaceSheetPrintAdapter(playlist, settings), null)
        return true
    }

    private class PaceSheetPrintAdapter(
        private val playlist: Playlist,
        private val settings: CadenceSettings
    ) : PrintDocumentAdapter() {

        override fun onLayout(
            oldAttributes: PrintAttributes?,
            newAttributes: PrintAttributes,
            cancellationSignal: CancellationSignal?,
            callback: LayoutResultCallback,
            extras: Bundle?
        ) {
            if (cancellationSignal?.isCanceled == true) {
                callback.onLayoutCancelled()
                return
            }
            val info = PrintDocumentInfo.Builder("Cadence_${settings.targetBpm}BPM.pdf")
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(1)
                .build()
            callback.onLayoutFinished(info, true)
        }

        override fun onWrite(
            pages: Array<out PageRange>,
            destination: ParcelFileDescriptor,
            cancellationSignal: CancellationSignal?,
            callback: WriteResultCallback
        ) {
            val pdf = PdfDocument()
            try {
                val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
                val page = pdf.startPage(pageInfo)
                drawPaceSheet(page.canvas)
                pdf.finishPage(page)
                FileOutputStream(destination.fileDescriptor).use { out ->
                    pdf.writeTo(out)
                }
                callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (e: Exception) {
                callback.onWriteFailed(e.message)
            } finally {
                pdf.close()
            }
        }

        private fun drawPaceSheet(canvas: Canvas) {
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 20f
                isFakeBoldText = true
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.DKGRAY
                textSize = 12f
            }
            val rowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 11f
            }

            var y = 52f
            canvas.drawText("Cadence Pace Sheet — ${playlist.name}", 40f, y, titlePaint)
            y += 22f
            canvas.drawText(
                "Target Cadence: ${settings.targetBpm} BPM  |  Harmonic Match: ${if (settings.smartHarmonicMatch) "Smart Half/Double" else "Direct"}  |  Pitch Lock: ${if (settings.preservePitch) "On" else "Off"}",
                40f,
                y,
                subPaint
            )
            y += 28f
            canvas.drawText("#   Track                                  Orig BPM    Speed     New Time", 40f, y, rowPaint)
            y += 16f

            playlist.tracks.take(36).forEachIndexed { idx, track ->
                val calc = TempoEngine.calculate(track.originalBpm, track.durationSeconds, settings)
                val bpmLabel = track.originalBpm?.let { "${it.toInt()}" } ?: "--"
                val titleTrunc = track.title.take(34)
                val line = String.format(
                    Locale.US,
                    "%2d. %-34s  %6s    %5s    %s",
                    idx + 1,
                    titleTrunc,
                    bpmLabel,
                    TempoEngine.formatRate(calc.playbackRate),
                    TempoEngine.formatDuration(calc.adjustedDurationSeconds)
                )
                canvas.drawText(line, 40f, y, rowPaint)
                y += 18f
            }
        }
    }
}
