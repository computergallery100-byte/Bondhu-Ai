package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.InflaterInputStream

sealed interface PdfLoadResult {
    data class Ready(
        val fileName: String,
        val sizeBytes: Long,
        val pageCount: Int,
        val extractedText: String,
        val isScannedOrImageOnly: Boolean,
        val isTruncated: Boolean,
        val previewBitmap: Bitmap?
    ) : PdfLoadResult

    data class PasswordProtected(val fileName: String, val sizeBytes: Long) : PdfLoadResult
    data class Error(val message: String) : PdfLoadResult
}

object MediaProcessor {
    const val MAX_IMAGE_BYTES = 18 * 1024 * 1024L // Stay comfortably under 20MB inline limit
    const val MAX_IMAGE_DIMENSION = 1536
    const val MAX_PDF_BYTES = 12 * 1024 * 1024L
    const val MAX_PDF_PAGES = 50
    const val MAX_EXTRACTED_CHARS = 24_000

    fun getFileMeta(context: Context, uri: Uri): Pair<String, Long> {
        var name = "document"
        var size = 0L
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                if (sizeIdx >= 0) size = cursor.getLong(sizeIdx)
            }
        }
        return name to size
    }

    suspend fun decodeAndScaleBitmap(context: Context, uri: Uri): Result<Bitmap> =
        withContext(Dispatchers.IO) {
            try {
                val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
                if (mime.isNotEmpty() && !mime.startsWith("image/")) {
                    return@withContext Result.failure(IllegalArgumentException("Unsupported format: $mime"))
                }
                val (_, size) = getFileMeta(context, uri)
                if (size > MAX_IMAGE_BYTES) {
                    return@withContext Result.failure(
                        IllegalArgumentException("Image is too large (${size / (1024 * 1024)} MB). Please pick an image under 18 MB.")
                    )
                }

                // Pass 1: bounds only
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, boundsOpts)
                }
                if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
                    return@withContext Result.failure(IllegalArgumentException("Could not decode the selected image."))
                }

                var sampleSize = 1
                while (boundsOpts.outWidth / sampleSize > MAX_IMAGE_DIMENSION * 2 ||
                    boundsOpts.outHeight / sampleSize > MAX_IMAGE_DIMENSION * 2
                ) {
                    sampleSize *= 2
                }

                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: return@withContext Result.failure(IllegalArgumentException("Failed to open image stream."))

                val maxSide = maxOf(decoded.width, decoded.height)
                val finalBitmap = if (maxSide > MAX_IMAGE_DIMENSION) {
                    val scale = MAX_IMAGE_DIMENSION.toFloat() / maxSide.toFloat()
                    Bitmap.createScaledBitmap(
                        decoded,
                        (decoded.width * scale).toInt().coerceAtLeast(1),
                        (decoded.height * scale).toInt().coerceAtLeast(1),
                        true
                    ).also {
                        if (it !== decoded) decoded.recycle()
                    }
                } else {
                    decoded
                }
                Result.success(finalBitmap)
            } catch (e: OutOfMemoryError) {
                Result.failure(IllegalArgumentException("Image resolution is too large for memory."))
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /**
     * Reads a PDF strictly locally (no upload until user explicitly submits to Gemini with consent).
     * Uses Android PdfRenderer for encryption check, page count, and page-1 preview,
     * plus a pure-Kotlin stream extractor supporting uncompressed and FlateDecode text streams.
     */
    suspend fun processPdf(context: Context, uri: Uri): PdfLoadResult = withContext(Dispatchers.IO) {
        val (fileName, reportedSize) = getFileMeta(context, uri)
        if (!fileName.lowercase().endsWith(".pdf")) {
            val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
            if (mime != "application/pdf") {
                return@withContext PdfLoadResult.Error("Please select a valid PDF document (.pdf).")
            }
        }
        if (reportedSize > MAX_PDF_BYTES) {
            return@withContext PdfLoadResult.Error(
                "PDF is too large (${formatBytes(reportedSize)}). Maximum supported size is 12 MB."
            )
        }

        val tempFile = File.createTempFile("bondhu_pdf_", ".pdf", context.cacheDir)
        try {
            val copiedBytes = context.contentResolver.openInputStream(uri)?.use { input ->
                tempFile.outputStream().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_PDF_BYTES) {
                            throw IllegalStateException("PDF exceeds 12 MB size limit.")
                        }
                        output.write(buffer, 0, read)
                    }
                    total
                }
            } ?: return@withContext PdfLoadResult.Error("Unable to read the selected PDF file.")

            if (copiedBytes == 0L) {
                return@withContext PdfLoadResult.Error("This PDF file is empty (0 bytes).")
            }

            // Validate header signature
            val rawBytes = tempFile.readBytes()
            val header = String(rawBytes, 0, minOf(1024, rawBytes.size), Charsets.ISO_8859_1)
            if (!header.contains("%PDF-")) {
                return@withContext PdfLoadResult.Error("This file does not appear to be a valid PDF.")
            }

            // Render check via PdfRenderer (detects password-protected / corrupt PDFs & gets page count)
            var pageCount = 0
            var previewBitmap: Bitmap? = null
            val pfd = ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY)
            try {
                pfd.use { descriptor ->
                    PdfRenderer(descriptor).use { renderer ->
                        pageCount = renderer.pageCount
                        if (pageCount > 0) {
                            renderer.openPage(0).use { page ->
                                val scale = minOf(1f, 600f / maxOf(page.width, page.height).coerceAtLeast(1))
                                val bmp = Bitmap.createBitmap(
                                    (page.width * scale).toInt().coerceAtLeast(1),
                                    (page.height * scale).toInt().coerceAtLeast(1),
                                    Bitmap.Config.ARGB_8888
                                )
                                bmp.eraseColor(Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                previewBitmap = bmp
                            }
                        }
                    }
                }
            } catch (_: SecurityException) {
                return@withContext PdfLoadResult.PasswordProtected(fileName, copiedBytes)
            } catch (e: Exception) {
                val msg = e.message.orEmpty().lowercase()
                if ("password" in msg || "encrypt" in msg) {
                    return@withContext PdfLoadResult.PasswordProtected(fileName, copiedBytes)
                }
                return@withContext PdfLoadResult.Error(
                    "Unable to open PDF. It may be corrupted or use an unsupported format."
                )
            }

            if (pageCount == 0) {
                return@withContext PdfLoadResult.Error("This PDF contains 0 pages.")
            }
            if (pageCount > MAX_PDF_PAGES) {
                return@withContext PdfLoadResult.Error(
                    "This PDF has $pageCount pages. Please choose a document with up to $MAX_PDF_PAGES pages."
                )
            }

            val fullText = extractPdfText(rawBytes)
            val cleaned = fullText.replace(Regex("[ \\t]+"), " ").replace(Regex("\\n{3,}"), "\n\n").trim()
            val isTruncated = cleaned.length > MAX_EXTRACTED_CHARS
            val safeText = if (isTruncated) cleaned.take(MAX_EXTRACTED_CHARS) else cleaned
            val isScanned = safeText.length < 20

            PdfLoadResult.Ready(
                fileName = fileName,
                sizeBytes = copiedBytes,
                pageCount = pageCount,
                extractedText = safeText,
                isScannedOrImageOnly = isScanned,
                isTruncated = isTruncated,
                previewBitmap = previewBitmap
            )
        } catch (e: Exception) {
            PdfLoadResult.Error(e.localizedMessage ?: "Failed to process PDF document.")
        } finally {
            // Never permanently store documents on disk
            runCatching { tempFile.delete() }
        }
    }

    /** Renders up to 2 pages of a scanned PDF as Bitmaps for optional multimodal Gemini analysis. */
    suspend fun renderPdfPagesForScan(context: Context, uri: Uri, maxPages: Int = 2): List<Bitmap> =
        withContext(Dispatchers.IO) {
            val tempFile = File.createTempFile("bondhu_scan_", ".pdf", context.cacheDir)
            val bitmaps = mutableListOf<Bitmap>()
            try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    tempFile.outputStream().use { output -> input.copyTo(output) }
                } ?: return@withContext emptyList()
                ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val count = minOf(renderer.pageCount, maxPages)
                        for (i in 0 until count) {
                            renderer.openPage(i).use { page ->
                                val scale = minOf(1.5f, 1280f / maxOf(page.width, page.height).coerceAtLeast(1))
                                val bmp = Bitmap.createBitmap(
                                    (page.width * scale).toInt().coerceAtLeast(1),
                                    (page.height * scale).toInt().coerceAtLeast(1),
                                    Bitmap.Config.ARGB_8888
                                )
                                bmp.eraseColor(Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                bitmaps.add(bmp)
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                // Return whatever rendered successfully
            } finally {
                runCatching { tempFile.delete() }
            }
            bitmaps
        }

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return String.format("%.1f KB", kb)
        val mb = kb / 1024.0
        return String.format("%.2f MB", mb)
    }

    /**
     * Pure-Kotlin PDF content-stream extractor supporting raw and FlateDecode streams,
     * BT..ET text blocks, Tj/TJ operators, octal escapes, and UTF-16BE BOM strings.
     */
    internal fun extractPdfText(pdfBytes: ByteArray): String {
        val latin = String(pdfBytes, Charsets.ISO_8859_1)
        val result = StringBuilder()
        val streamKeyword = "stream"
        val endStreamKeyword = "endstream"
        var searchFrom = 0

        while (searchFrom < latin.length && result.length < MAX_EXTRACTED_CHARS * 2) {
            val sIdx = latin.indexOf(streamKeyword, searchFrom)
            if (sIdx == -1) break
            var dataStart = sIdx + streamKeyword.length
            if (dataStart < latin.length && latin[dataStart] == '\r') dataStart++
            if (dataStart < latin.length && latin[dataStart] == '\n') dataStart++
            val eIdx = latin.indexOf(endStreamKeyword, dataStart)
            if (eIdx == -1) break

            val headerWindowStart = (sIdx - 256).coerceAtLeast(0)
            val dictWindow = latin.substring(headerWindowStart, sIdx)
            val sliceEnd = if (eIdx > dataStart && latin[eIdx - 1] == '\n') {
                if (eIdx - 1 > dataStart && latin[eIdx - 2] == '\r') eIdx - 2 else eIdx - 1
            } else eIdx

            val streamBytes = pdfBytes.copyOfRange(dataStart, sliceEnd.coerceAtLeast(dataStart))
            val contentText = if (dictWindow.contains("/FlateDecode")) {
                inflateQuietly(streamBytes)
            } else {
                String(streamBytes, Charsets.ISO_8859_1)
            }

            if (contentText != null && contentText.contains("BT") && contentText.contains("ET")) {
                val extracted = parseTextOperators(contentText)
                if (extracted.isNotBlank()) {
                    if (result.isNotEmpty()) result.append('\n')
                    result.append(extracted)
                }
            }
            searchFrom = eIdx + endStreamKeyword.length
        }
        return result.toString()
    }

    private fun inflateQuietly(bytes: ByteArray): String? {
        return try {
            InflaterInputStream(ByteArrayInputStream(bytes)).use { inf ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(4096)
                var total = 0
                while (total < 1_000_000) {
                    val r = inf.read(buf)
                    if (r <= 0) break
                    out.write(buf, 0, r)
                    total += r
                }
                String(out.toByteArray(), Charsets.ISO_8859_1)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseTextOperators(stream: String): String {
        val out = StringBuilder()
        val tjPattern = Regex("\\(([^\\\\()]|\\\\.)*\\)\\s*Tj")
        val tjArrayPattern = Regex("\\[(.*?)\\]\\s*TJ", RegexOption.DOT_MATCHES_ALL)
        val hexPattern = Regex("<([0-9A-Fa-f\\s]+)>\\s*Tj")
        val strInArray = Regex("\\(([^\\\\()]|\\\\.)*\\)|<([0-9A-Fa-f\\s]+)>")

        var cursor = 0
        while (cursor < stream.length) {
            val bt = stream.indexOf("BT", cursor)
            if (bt == -1) break
            val et = stream.indexOf("ET", bt + 2)
            if (et == -1) break
            val block = stream.substring(bt + 2, et)

            val tokens = mutableListOf<Pair<Int, String>>()
            tjPattern.findAll(block).forEach { m ->
                val raw = m.value.substring(1, m.value.lastIndexOf(')'))
                tokens.add(m.range.first to decodePdfString(raw))
            }
            hexPattern.findAll(block).forEach { m ->
                tokens.add(m.range.first to decodePdfHex(m.groupValues[1]))
            }
            tjArrayPattern.findAll(block).forEach { m ->
                val inner = m.groupValues[1]
                val arrBuf = StringBuilder()
                strInArray.findAll(inner).forEach { part ->
                    val v = part.value
                    if (v.startsWith("(")) {
                        arrBuf.append(decodePdfString(v.substring(1, v.length - 1)))
                    } else if (v.startsWith("<")) {
                        arrBuf.append(decodePdfHex(v.substring(1, v.length - 1)))
                    }
                }
                if (arrBuf.isNotEmpty()) tokens.add(m.range.first to arrBuf.toString())
            }
            tokens.sortBy { it.first }
            if (tokens.isNotEmpty()) {
                tokens.forEach { (_, txt) ->
                    if (txt.isNotEmpty()) {
                        out.append(txt)
                        if (!txt.endsWith(" ") && !txt.endsWith("\n")) out.append(' ')
                    }
                }
                out.append('\n')
            }
            cursor = et + 2
        }
        return out.toString().trim()
    }

    private fun decodePdfString(raw: String): String {
        val bytes = ByteArrayOutputStream()
        var i = 0
        while (i < raw.length) {
            val c = raw[i]
            if (c == '\\' && i + 1 < raw.length) {
                val next = raw[i + 1]
                when (next) {
                    'n' -> { bytes.write('\n'.code); i += 2 }
                    'r' -> { bytes.write('\r'.code); i += 2 }
                    't' -> { bytes.write('\t'.code); i += 2 }
                    'b' -> { bytes.write('\b'.code); i += 2 }
                    'f' -> { bytes.write(0x0C); i += 2 }
                    '(', ')', '\\' -> { bytes.write(next.code); i += 2 }
                    in '0'..'7' -> {
                        var oct = ""
                        var j = i + 1
                        while (j < raw.length && j < i + 4 && raw[j] in '0'..'7') {
                            oct += raw[j]; j++
                        }
                        bytes.write(oct.toInt(8) and 0xFF)
                        i = j
                    }
                    else -> { bytes.write(next.code); i += 2 }
                }
            } else {
                bytes.write(c.code and 0xFF)
                i++
            }
        }
        val b = bytes.toByteArray()
        return if (b.size >= 2 && b[0] == 0xFE.toByte() && b[1] == 0xFF.toByte()) {
            String(b, 2, b.size - 2, Charsets.UTF_16BE)
        } else {
            String(b, Charsets.ISO_8859_1)
        }
    }

    private fun decodePdfHex(rawHex: String): String {
        val clean = rawHex.filter { !it.isWhitespace() }
        val padded = if (clean.length % 2 == 1) "${clean}0" else clean
        val bytes = ByteArray(padded.length / 2) { idx ->
            padded.substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
        }
        return if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        } else if (bytes.size >= 2 && bytes.size % 2 == 0 && bytes[0] == 0x09.toByte()) {
            // Heuristic for raw UTF-16BE Bengali Unicode range (U+0980..U+09FF)
            String(bytes, Charsets.UTF_16BE)
        } else {
            String(bytes, Charsets.ISO_8859_1)
        }
    }
}
