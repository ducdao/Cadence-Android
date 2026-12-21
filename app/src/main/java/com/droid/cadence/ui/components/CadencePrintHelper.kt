package com.droid.cadence.ui.components

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.print.pdf.PrintedPdfDocument
import com.droid.cadence.domain.model.CadenceSettings
import com.droid.cadence.domain.model.Playlist
import com.droid.cadence.domain.model.Track
import com.droid.cadence.domain.tempo.TempoEngine
import java.io.ByteArrayOutputStream
import java.io.FileOutputStream
import kotlin.math.ceil
import kotlin.math.roundToInt

object CadencePrintHelper {

    private const val MARGIN_HORIZONTAL = 36f
    private const val MARGIN_TOP = 36f
    private const val MARGIN_BOTTOM = 36f
    private const val FIRST_PAGE_HEADER_HEIGHT = 112f
    private const val CONTINUATION_HEADER_HEIGHT = 48f
    private const val ROW_HEIGHT = 20f

    fun printPaceSheet(
        activity: Activity,
        playlist: Playlist,
        settings: CadenceSettings
    ): Boolean {
        val printManager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return false
        val jobName = "Cadence - ${playlist.name} (${settings.targetBpm} BPM)"
        val defaultAttrs = PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.NA_LETTER)
            .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .build()
        printManager.print(
            jobName,
            PaceSheetPrintAdapter(activity.applicationContext, playlist, settings),
            defaultAttrs
        )
        return true
    }

    /**
     * Renders the complete multi-page Pace Sheet PDF into a byte array (useful for export and verification).
     */
    fun generatePaceSheetPdfBytes(
        playlist: Playlist,
        settings: CadenceSettings,
        pageWidthPt: Int = 612,
        pageHeightPt: Int = 792
    ): ByteArray {
        val pdf = PdfDocument()
        return try {
            val pages = paginateTracks(playlist.tracks, pageHeightPt.toFloat())
            pages.forEachIndexed { pageIndex, pageSlice ->
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidthPt, pageHeightPt, pageIndex + 1).create()
                val page = pdf.startPage(pageInfo)
                drawPaceSheetPage(
                    canvas = page.canvas,
                    pageWidth = pageWidthPt.toFloat(),
                    pageHeight = pageHeightPt.toFloat(),
                    playlist = playlist,
                    settings = settings,
                    pageTracks = pageSlice.tracks,
                    startTrackNumber = pageSlice.startNumber,
                    pageNumber = pageIndex + 1,
                    totalPages = pages.size
                )
                pdf.finishPage(page)
            }
            ByteArrayOutputStream().use { out ->
                pdf.writeTo(out)
                out.flush()
                out.toByteArray()
            }
        } finally {
            pdf.close()
        }
    }

    internal data class TrackPageSlice(
        val startNumber: Int,
        val tracks: List<Track>
    )

    internal fun paginateTracks(tracks: List<Track>, pageHeight: Float): List<TrackPageSlice> {
        val firstCapacity = (((pageHeight - MARGIN_TOP - MARGIN_BOTTOM - FIRST_PAGE_HEADER_HEIGHT - 24f) / ROW_HEIGHT).toInt()).coerceAtLeast(1)
        val nextCapacity = (((pageHeight - MARGIN_TOP - MARGIN_BOTTOM - CONTINUATION_HEADER_HEIGHT - 24f) / ROW_HEIGHT).toInt()).coerceAtLeast(1)

        if (tracks.isEmpty()) {
            return listOf(TrackPageSlice(startNumber = 1, tracks = emptyList()))
        }

        val slices = mutableListOf<TrackPageSlice>()
        var idx = 0
        while (idx < tracks.size) {
            val cap = if (slices.isEmpty()) firstCapacity else nextCapacity
            val end = minOf(idx + cap, tracks.size)
            slices.add(TrackPageSlice(startNumber = idx + 1, tracks = tracks.subList(idx, end)))
            idx = end
        }
        return slices
    }

    private fun pageIncludedInRanges(pageIndex: Int, ranges: Array<out PageRange>): Boolean {
        return ranges.any { range ->
            range == PageRange.ALL_PAGES || (pageIndex >= range.start && pageIndex <= range.end)
        }
    }

    private class PaceSheetPrintAdapter(
        private val context: Context,
        private val playlist: Playlist,
        private val settings: CadenceSettings
    ) : PrintDocumentAdapter() {

        private var printAttributes: PrintAttributes = PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.NA_LETTER)
            .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .build()
        private var computedPageCount: Int = 1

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
            printAttributes = newAttributes
            val mediaSize = newAttributes.mediaSize ?: PrintAttributes.MediaSize.NA_LETTER
            val pageHeightPt = (mediaSize.heightMils / 1000f) * 72f
            computedPageCount = paginateTracks(playlist.tracks, pageHeightPt).size.coerceAtLeast(1)

            val info = PrintDocumentInfo.Builder("Cadence_${settings.targetBpm}BPM.pdf")
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(computedPageCount)
                .build()
            callback.onLayoutFinished(info, true)
        }

        override fun onWrite(
            pages: Array<out PageRange>,
            destination: ParcelFileDescriptor,
            cancellationSignal: CancellationSignal?,
            callback: WriteResultCallback
        ) {
            val pdf = PrintedPdfDocument(context, printAttributes)
            try {
                val mediaSize = printAttributes.mediaSize ?: PrintAttributes.MediaSize.NA_LETTER
                val pageWidthPt = (mediaSize.widthMils / 1000f) * 72f
                val pageHeightPt = (mediaSize.heightMils / 1000f) * 72f
                val slices = paginateTracks(playlist.tracks, pageHeightPt)

                slices.forEachIndexed { pageIndex, slice ->
                    if (cancellationSignal?.isCanceled == true) {
                        callback.onWriteCancelled()
                        return
                    }
                    if (!pageIncludedInRanges(pageIndex, pages)) return@forEachIndexed
                    val page = pdf.startPage(pageIndex)
                    val info = page.info
                    drawPaceSheetPage(
                        canvas = page.canvas,
                        pageWidth = info.pageWidth.toFloat().coerceAtLeast(pageWidthPt * 0.5f),
                        pageHeight = info.pageHeight.toFloat().coerceAtLeast(pageHeightPt * 0.5f),
                        playlist = playlist,
                        settings = settings,
                        pageTracks = slice.tracks,
                        startTrackNumber = slice.startNumber,
                        pageNumber = pageIndex + 1,
                        totalPages = slices.size
                    )
                    pdf.finishPage(page)
                }

                // Write without closing ParcelFileDescriptor prematurely; PrintSpooler owns destination
                val out = FileOutputStream(destination.fileDescriptor)
                pdf.writeTo(out)
                out.flush()
                callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (e: Exception) {
                callback.onWriteFailed(e.message ?: "Failed to generate Pace Sheet PDF")
            } finally {
                pdf.close()
            }
        }
    }

    internal fun drawPaceSheetPage(
        canvas: Canvas,
        pageWidth: Float,
        pageHeight: Float,
        playlist: Playlist,
        settings: CadenceSettings,
        pageTracks: List<Track>,
        startTrackNumber: Int,
        pageNumber: Int,
        totalPages: Int
    ) {
        // Explicit opaque white background so PrintSpooler preview never renders transparent/blank
        canvas.drawColor(Color.WHITE)

        val contentRight = pageWidth - MARGIN_HORIZONTAL
        val colNumX = MARGIN_HORIZONTAL + 4f
        val colTitleX = MARGIN_HORIZONTAL + 30f
        val colOrigBpmX = contentRight - 142f
        val colSpeedX = contentRight - 78f
        val colTimeX = contentRight - 4f

        val bannerFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(235, 241, 255)
            style = Paint.Style.FILL
        }
        val zebraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(247, 248, 250)
            style = Paint.Style.FILL
        }
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(205, 212, 224)
            strokeWidth = 1f
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(20, 32, 66)
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(72, 82, 102)
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(44, 56, 84)
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val headerRightPaint = Paint(headerPaint).apply { textAlign = Paint.Align.RIGHT }
        val rowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(26, 28, 32)
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val rowBoldRightPaint = Paint(rowPaint).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            color = Color.rgb(24, 72, 178)
            textAlign = Paint.Align.RIGHT
        }
        val rowRightPaint = Paint(rowPaint).apply { textAlign = Paint.Align.RIGHT }

        var y = MARGIN_TOP
        if (pageNumber == 1) {
            val totalOrigSec = playlist.tracks.sumOf { it.durationSeconds }
            val totalAdjSec = playlist.tracks.sumOf {
                TempoEngine.calculate(it.originalBpm, it.durationSeconds, settings).adjustedDurationSeconds
            }
            val bannerRect = RectF(MARGIN_HORIZONTAL, y, contentRight, y + 74f)
            canvas.drawRoundRect(bannerRect, 10f, 10f, bannerFillPaint)

            val safePlaylistName = ellipsizeText("Cadence Pace Sheet — ${playlist.name}", titlePaint, contentRight - MARGIN_HORIZONTAL - 24f)
            canvas.drawText(safePlaylistName, MARGIN_HORIZONTAL + 12f, y + 26f, titlePaint)

            val modeLabel = if (settings.smartHarmonicMatch) "Smart ½× Match" else "Direct Match"
            val pitchLabel = if (settings.preservePitch) "Pitch Locked" else "Pitch Scaled"
            val runSummary = if (totalOrigSec > 0) {
                "Run Time: ${TempoEngine.formatDuration(totalOrigSec)} → ${TempoEngine.formatDuration(totalAdjSec)}"
            } else {
                "${playlist.tracks.size} Tracks"
            }
            canvas.drawText(
                "Target: ${settings.targetBpm} BPM   •   $runSummary   •   $modeLabel   •   $pitchLabel",
                MARGIN_HORIZONTAL + 12f,
                y + 48f,
                subPaint
            )
            canvas.drawText(
                "Tracks: ${playlist.tracks.size}   •   Speed Bounds: ${"%.2f×".format(settings.minSpeed)} – ${"%.2f×".format(settings.maxSpeed)}",
                MARGIN_HORIZONTAL + 12f,
                y + 64f,
                subPaint
            )
            y += 90f
        } else {
            canvas.drawText(
                ellipsizeText("Cadence Pace Sheet — ${playlist.name} (cont.)", headerPaint, contentRight - MARGIN_HORIZONTAL),
                MARGIN_HORIZONTAL,
                y + 14f,
                headerPaint
            )
            y += 28f
        }

        // Table column headers
        canvas.drawText("#", colNumX, y, headerPaint)
        canvas.drawText("Song & Artist", colTitleX, y, headerPaint)
        canvas.drawText("Orig BPM", colOrigBpmX, y, headerRightPaint)
        canvas.drawText("Speed", colSpeedX, y, headerRightPaint)
        canvas.drawText("Run Time", colTimeX, y, headerRightPaint)
        y += 6f
        canvas.drawLine(MARGIN_HORIZONTAL, y, contentRight, y, dividerPaint)
        y += 14f

        val maxTitleWidth = (colOrigBpmX - 48f) - colTitleX
        if (pageTracks.isEmpty()) {
            canvas.drawText("No tracks in this playlist yet.", colTitleX, y + 8f, subPaint)
        } else {
            pageTracks.forEachIndexed { idx, track ->
                if (idx % 2 == 1) {
                    canvas.drawRect(MARGIN_HORIZONTAL, y - 13f, contentRight, y + 6f, zebraPaint)
                }
                val calc = TempoEngine.calculate(track.originalBpm, track.durationSeconds, settings)
                val bpmLabel = track.originalBpm?.let { "${it.roundToInt()} BPM" } ?: "--"
                val speedLabel = if (track.originalBpm != null) TempoEngine.formatRate(calc.playbackRate) else "1.00×"
                val timeLabel = if (track.durationSeconds > 0) {
                    TempoEngine.formatDuration(calc.adjustedDurationSeconds)
                } else {
                    "--"
                }
                val titleAndArtist = if (track.artist.isNotBlank()) {
                    "${track.title} — ${track.artist}"
                } else {
                    track.title
                }
                canvas.drawText("${startTrackNumber + idx}.", colNumX, y, rowPaint)
                canvas.drawText(ellipsizeText(titleAndArtist, rowPaint, maxTitleWidth), colTitleX, y, rowPaint)
                canvas.drawText(bpmLabel, colOrigBpmX, y, rowRightPaint)
                canvas.drawText(speedLabel, colSpeedX, y, rowBoldRightPaint)
                canvas.drawText(timeLabel, colTimeX, y, rowRightPaint)
                y += ROW_HEIGHT
            }
        }

        // Footer with page number
        val footerY = pageHeight - 18f
        canvas.drawLine(MARGIN_HORIZONTAL, footerY - 12f, contentRight, footerY - 12f, dividerPaint)
        canvas.drawText("Generated by Cadence", MARGIN_HORIZONTAL, footerY, subPaint)
        val pageLabel = "Page $pageNumber of $totalPages"
        canvas.drawText(pageLabel, contentRight, footerY, Paint(subPaint).apply { textAlign = Paint.Align.RIGHT })
    }

    private fun ellipsizeText(text: String, paint: Paint, maxWidth: Float): String {
        if (maxWidth <= 0f || paint.measureText(text) <= maxWidth) return text
        val ellipsis = "…"
        var end = text.length
        while (end > 1 && paint.measureText(text, 0, end) + paint.measureText(ellipsis) > maxWidth) {
            end--
        }
        return text.substring(0, end).trimEnd() + ellipsis
    }
}
