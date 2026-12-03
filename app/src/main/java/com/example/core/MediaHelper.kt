package com.example.core

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

data class LoadedPdfInfo(
    val displayName: String,
    val localFileName: String,
    val pageCount: Int,
    val renderedPages: List<Bitmap>
)

object MediaHelper {

    fun getDisplayName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && nameIdx >= 0) {
                val name = cursor.getString(nameIdx)
                if (!name.isNullOrBlank()) return name
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "document_${System.currentTimeMillis()}"
    }

    suspend fun decodeScaledBitmap(
        context: Context,
        uri: Uri,
        maxDimension: Int = 1400
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            val origW = boundsOpts.outWidth
            val origH = boundsOpts.outHeight
            if (origW <= 0 || origH <= 0) return@withContext null

            var sampleSize = 1
            while (origW / sampleSize > maxDimension * 2 || origH / sampleSize > maxDimension * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext null

            val maxSide = max(rawBitmap.width, rawBitmap.height)
            if (maxSide <= maxDimension) {
                rawBitmap
            } else {
                val ratio = maxDimension.toFloat() / maxSide.toFloat()
                val targetW = (rawBitmap.width * ratio).toInt().coerceAtLeast(1)
                val targetH = (rawBitmap.height * ratio).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(rawBitmap, targetW, targetH, true).also {
                    if (it !== rawBitmap) rawBitmap.recycle()
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun importAndRenderPdf(
        context: Context,
        uri: Uri,
        docId: String,
        startPageZeroIndexed: Int = 0,
        maxPagesToRender: Int = 6
    ): LoadedPdfInfo? = withContext(Dispatchers.IO) {
        try {
            val displayName = getDisplayName(context, uri)
            val docsDir = File(context.filesDir, "docs").apply { mkdirs() }
            val localFileName = "$docId.pdf"
            val destFile = File(docsDir, localFileName)

            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext null

            renderLocalPdf(destFile, displayName, localFileName, startPageZeroIndexed, maxPagesToRender)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun renderCachedPdfPages(
        context: Context,
        localFileName: String,
        displayName: String,
        startPageZeroIndexed: Int = 0,
        maxPagesToRender: Int = 6
    ): LoadedPdfInfo? = withContext(Dispatchers.IO) {
        val file = File(File(context.filesDir, "docs"), localFileName)
        if (!file.exists()) return@withContext null
        renderLocalPdf(file, displayName, localFileName, startPageZeroIndexed, maxPagesToRender)
    }

    fun deleteCachedPdf(context: Context, localFileName: String) {
        if (localFileName.isBlank()) return
        val file = File(File(context.filesDir, "docs"), localFileName)
        if (file.exists()) file.delete()
    }

    private fun renderLocalPdf(
        pdfFile: File,
        displayName: String,
        localFileName: String,
        startPageZeroIndexed: Int,
        maxPagesToRender: Int
    ): LoadedPdfInfo? {
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        return try {
            pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(pfd)
            val totalPages = renderer.pageCount
            if (totalPages <= 0) return null

            val safeStart = startPageZeroIndexed.coerceIn(0, totalPages - 1)
            val safeEnd = min(totalPages, safeStart + maxPagesToRender)
            val bitmaps = mutableListOf<Bitmap>()

            for (i in safeStart until safeEnd) {
                renderer.openPage(i).use { page ->
                    val targetWidth = 1100
                    val scale = targetWidth.toFloat() / page.width.coerceAtLeast(1)
                    val targetHeight = (page.height * scale).toInt().coerceIn(400, 1800)
                    val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bitmap)
                    canvas.drawColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmaps.add(bitmap)
                }
            }
            LoadedPdfInfo(
                displayName = displayName,
                localFileName = localFileName,
                pageCount = totalPages,
                renderedPages = bitmaps
            )
        } catch (_: Exception) {
            null
        } finally {
            try { renderer?.close() } catch (_: Exception) {}
            try { pfd?.close() } catch (_: Exception) {}
        }
    }

    fun createTempCameraUri(context: Context): Pair<Uri, File> {
        val camDir = File(context.cacheDir, "camera").apply { mkdirs() }
        val photoFile = File(camDir, "question_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            photoFile
        )
        return uri to photoFile
    }

    fun shareText(context: Context, title: String, content: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, content)
        }
        val chooser = Intent.createChooser(sendIntent, "Export $title")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }
}
