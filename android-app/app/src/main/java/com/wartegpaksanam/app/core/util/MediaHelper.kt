package com.wartegpaksanam.app.core.util

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Helper resolusi URL media, kompresi foto upload <= 5 MB, URI kamera FileProvider, dan simpan QRIS ke galeri.
 */
object MediaHelper {

    private const val MAX_INITIAL_DIMENSION_PX = 2048
    private val ALLOWED_UPLOAD_MIMES = setOf("image/jpeg", "image/png", "image/webp")

    internal enum class UploadPlan {
        KEEP_ORIGINAL,
        COMPRESS_TO_JPEG,
        REJECT_INVALID_IMAGE
    }

    internal data class UploadDecision(
        val plan: UploadPlan,
        val effectiveMime: String?
    )

    internal fun decideUploadAction(
        fileSizeBytes: Long,
        maxBytes: Int,
        decodedMime: String?,
        decodedWidth: Int,
        decodedHeight: Int,
        resolverMime: String?
    ): UploadDecision {
        if (decodedWidth <= 0 || decodedHeight <= 0) {
            return UploadDecision(UploadPlan.REJECT_INVALID_IMAGE, null)
        }
        val effectiveMime = (decodedMime?.takeIf { it.isNotBlank() } ?: resolverMime)
            ?.trim()
            ?.lowercase(Locale.ROOT)
        val canKeepOriginal = fileSizeBytes in 1..maxBytes.toLong() && effectiveMime in ALLOWED_UPLOAD_MIMES
        return if (canKeepOriginal) {
            UploadDecision(UploadPlan.KEEP_ORIGINAL, effectiveMime)
        } else {
            UploadDecision(UploadPlan.COMPRESS_TO_JPEG, effectiveMime)
        }
    }

    private fun detectImageBounds(file: File): BitmapFactory.Options {
        return BitmapFactory.Options().apply { inJustDecodeBounds = true }.also { options ->
            BitmapFactory.decodeFile(file.absolutePath, options)
        }
    }

    fun resolveMediaUrl(
        rawPath: String?,
        bucket: String?,
        baseUrl: String
    ): String? {
        val cleanBase = baseUrl.trim().trimEnd('/')
        val raw = rawPath?.trim().orEmpty()
        if (raw.isEmpty()) return null
        if (raw.startsWith("storage:", ignoreCase = true)) return null
        if (
            raw.startsWith("https://", ignoreCase = true) ||
            raw.startsWith("http://", ignoreCase = true) ||
            raw.startsWith("data:image/", ignoreCase = true)
        ) {
            return raw
        }
        if (raw.startsWith("/")) {
            return if (cleanBase.isEmpty()) raw else "$cleanBase$raw"
        }
        if (raw.startsWith("uploads/")) {
            return if (cleanBase.isEmpty()) "/$raw" else "$cleanBase/$raw"
        }

        val cleanRaw = raw.trimStart('/')
        val cleanBucket = bucket?.trim()?.trim('/')?.takeIf { it.isNotEmpty() }
        val relativePath = if (cleanBucket != null) {
            "/uploads/$cleanBucket/$cleanRaw"
        } else {
            "/uploads/$cleanRaw"
        }
        return if (cleanBase.isEmpty()) relativePath else "$cleanBase$relativePath"
    }

    /**
     * Membuat URI sementara di direktori `cache/camera/` sesuai `res/xml/file_paths.xml`.
     */
    fun createTempCameraUri(context: Context): Uri {
        val cameraDir = File(context.cacheDir, "camera").apply { mkdirs() }
        val photoFile = File.createTempFile("camera_${System.currentTimeMillis()}_", ".jpg", cameraDir)
        val authority = "${context.packageName}.fileprovider"
        return FileProvider.getUriForFile(context, authority, photoFile)
    }

    /**
     * Menyalin gambar dari [uri] ke `cache/uploads/` dan otomatis mengompresi ke JPEG jika melebihi [maxBytes].
     */
    suspend fun prepareUploadImage(
        context: Context,
        uri: Uri,
        maxBytes: Int = WartegConstants.MAX_UPLOAD_BYTES
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            require(maxBytes > 0) { "Batas ukuran file harus lebih dari 0 byte." }

            val uploadDir = File(context.cacheDir, "uploads").apply { mkdirs() }
            val resolverMime = context.contentResolver.getType(uri)?.lowercase(Locale.ROOT)
            val rawFile = File(uploadDir, "raw_${System.currentTimeMillis()}.tmp")

            try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(rawFile).use { output ->
                        input.copyTo(output)
                    }
                } ?: return@withContext Result.failure(
                    IOException("Gagal membuka file gambar yang dipilih.")
                )

                if (rawFile.length() <= 0L) {
                    return@withContext Result.failure(
                        IllegalArgumentException("File gambar kosong atau tidak dapat dibaca.")
                    )
                }

                val bounds = detectImageBounds(rawFile)
                val decision = decideUploadAction(
                    fileSizeBytes = rawFile.length(),
                    maxBytes = maxBytes,
                    decodedMime = bounds.outMimeType,
                    decodedWidth = bounds.outWidth,
                    decodedHeight = bounds.outHeight,
                    resolverMime = resolverMime
                )

                when (decision.plan) {
                    UploadPlan.REJECT_INVALID_IMAGE -> {
                        return@withContext Result.failure(
                            IllegalArgumentException("File bukan gambar yang valid untuk diunggah.")
                        )
                    }
                    UploadPlan.KEEP_ORIGINAL -> {
                        val ext = extensionForMime(decision.effectiveMime)
                        val finalFile = File(uploadDir, "upload_${System.currentTimeMillis()}.$ext")
                        if (rawFile.renameTo(finalFile)) {
                            return@withContext Result.success(finalFile)
                        }
                        rawFile.copyTo(finalFile, overwrite = true)
                        return@withContext Result.success(finalFile)
                    }
                    UploadPlan.COMPRESS_TO_JPEG -> {
                        val compressed = compressImageFileToJpeg(rawFile, uploadDir, maxBytes, bounds)
                        Result.success(compressed)
                    }
                }
            } finally {
                if (rawFile.exists()) {
                    rawFile.delete()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private fun compressImageFileToJpeg(
        sourceFile: File,
        targetDir: File,
        maxBytes: Int,
        bounds: BitmapFactory.Options
    ): File {
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw IllegalArgumentException("File bukan gambar yang valid untuk diunggah.")
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, MAX_INITIAL_DIMENSION_PX)
        }
        var bitmap = BitmapFactory.decodeFile(sourceFile.absolutePath, decodeOptions)
            ?: throw IllegalArgumentException("Gagal memproses gambar untuk kompresi.")

        val outputFile = File(targetDir, "upload_${System.currentTimeMillis()}.jpg")
        try {
            val qualitySteps = intArrayOf(90, 80, 70, 60, 50, 40, 30)
            for (scaleRound in 0..3) {
                for (quality in qualitySteps) {
                    val bytes = compressBitmapToBytes(bitmap, quality)
                    if (bytes.size <= maxBytes) {
                        outputFile.writeBytes(bytes)
                        return outputFile
                    }
                }
                val nextW = (bitmap.width * 0.75f).roundToInt().coerceAtLeast(320)
                val nextH = (bitmap.height * 0.75f).roundToInt().coerceAtLeast(320)
                if (nextW == bitmap.width && nextH == bitmap.height) break
                val scaled = Bitmap.createScaledBitmap(bitmap, nextW, nextH, true)
                if (scaled !== bitmap) {
                    bitmap.recycle()
                    bitmap = scaled
                }
            }
            outputFile.delete()
            throw IllegalStateException(
                "Ukuran gambar tetap melebihi batas maksimal ${maxBytes / (1024 * 1024)} MB setelah kompresi."
            )
        } finally {
            if (!bitmap.isRecycled) {
                bitmap.recycle()
            }
        }
    }

    private fun compressBitmapToBytes(bitmap: Bitmap, quality: Int): ByteArray {
        val buffer = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, buffer)
        return buffer.toByteArray()
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDimension: Int): Int {
        var sampleSize = 1
        val largest = max(width, height)
        while ((largest / sampleSize) > maxDimension) {
            sampleSize *= 2
        }
        return sampleSize
    }

    /**
     * Mengunduh gambar (misalnya QRIS merchant) dan menyimpannya ke Galeri melalui `MediaStore`.
     * Mendukung Android Q+ (Scoped Storage) dan Android 8/9 legacy.
     */
    suspend fun saveImageUrlToGallery(
        context: Context,
        imageUrl: String,
        displayName: String
    ): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            val cleanUrl = imageUrl.trim()
            if (cleanUrl.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("URL gambar tidak boleh kosong."))
            }

            val payload = downloadOrDecodeImage(cleanUrl)
            val mimeType = payload.mimeType
            val ext = extensionForMime(mimeType)
            val safeName = sanitizeDisplayName(displayName, ext)

            val savedUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                saveImageMediaStoreQPlus(context, payload.bytes, safeName, mimeType)
            } else {
                saveImageLegacy(context, payload.bytes, safeName, mimeType)
            }
            Result.success(savedUri)
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private data class ImageBytes(val bytes: ByteArray, val mimeType: String)

    private fun downloadOrDecodeImage(url: String): ImageBytes {
        if (url.startsWith("data:image/", ignoreCase = true)) {
            val commaIdx = url.indexOf(',')
            require(commaIdx > 0) { "Format data URL gambar tidak valid." }
            val header = url.substring(5, commaIdx)
            val mime = header.substringBefore(';').ifBlank { "image/jpeg" }
            val rawPayload = url.substring(commaIdx + 1)
            val bytes = Base64.decode(rawPayload, Base64.DEFAULT)
            require(bytes.isNotEmpty()) { "Data gambar kosong." }
            return ImageBytes(bytes, mime)
        }

        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 20_000
            instanceFollowRedirects = true
            requestMethod = "GET"
        }
        return try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IOException("Gagal mengunduh gambar (HTTP $code).")
            }
            val contentType = connection.contentType
                ?.substringBefore(';')
                ?.trim()
                ?.lowercase(Locale.ROOT)
                ?.takeIf { it.startsWith("image/") }
                ?: inferMimeFromUrl(url)
            val bytes = connection.inputStream.use { it.readBytes() }
            if (bytes.isEmpty()) {
                throw IOException("Respons gambar dari server kosong.")
            }
            ImageBytes(bytes, contentType)
        } finally {
            connection.disconnect()
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun saveImageMediaStoreQPlus(
        context: Context,
        bytes: ByteArray,
        fileName: String,
        mimeType: String
    ): Uri {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, mimeType)
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/WartegPakSanam")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }

        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("Gagal membuat entri galeri MediaStore.")

        try {
            resolver.openOutputStream(uri)?.use { stream ->
                stream.write(bytes)
                stream.flush()
            } ?: throw IOException("Gagal membuka stream output MediaStore.")

            val doneValues = ContentValues().apply {
                put(MediaStore.Images.Media.IS_PENDING, 0)
            }
            resolver.update(uri, doneValues, null, null)
            return uri
        } catch (t: Throwable) {
            resolver.delete(uri, null, null)
            throw t
        }
    }

    internal fun resolveUniqueTargetFile(
        dir: File,
        fileName: String,
        suffixProvider: () -> String = { System.currentTimeMillis().toString() }
    ): File {
        val candidate = File(dir, fileName)
        if (!candidate.exists()) return candidate
        val dotIdx = fileName.lastIndexOf('.')
        val base = if (dotIdx > 0) fileName.substring(0, dotIdx) else fileName
        val ext = if (dotIdx > 0) fileName.substring(dotIdx) else ""
        val suffix = suffixProvider()
        var unique = File(dir, "${base}_$suffix$ext")
        var counter = 1
        while (unique.exists()) {
            unique = File(dir, "${base}_${suffix}_$counter$ext")
            counter++
        }
        return unique
    }

    @Suppress("DEPRECATION")
    private fun saveImageLegacy(
        context: Context,
        bytes: ByteArray,
        fileName: String,
        mimeType: String
    ): Uri {
        val hasStoragePermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasStoragePermission) {
            throw SecurityException("Izin penyimpanan diperlukan untuk menyimpan gambar ke galeri pada Android 8/9.")
        }

        val picturesRoot = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
        val targetDir = File(picturesRoot, "WartegPakSanam")
        if (!targetDir.exists() && !targetDir.mkdirs()) {
            throw SecurityException("Gagal membuat folder Pictures/WartegPakSanam untuk menyimpan gambar.")
        }

        val targetFile = resolveUniqueTargetFile(targetDir, fileName)
        try {
            FileOutputStream(targetFile).use { stream ->
                stream.write(bytes)
                stream.flush()
            }
        } catch (se: SecurityException) {
            throw SecurityException("Izin penyimpanan diperlukan untuk menyimpan gambar ke galeri pada Android 8/9.", se)
        }

        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, targetFile.name)
            put(MediaStore.Images.Media.MIME_TYPE, mimeType)
            put(MediaStore.Images.Media.DATA, targetFile.absolutePath)
        }
        val insertedUri = runCatching {
            context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        }.getOrNull()

        MediaScannerConnection.scanFile(
            context,
            arrayOf(targetFile.absolutePath),
            arrayOf(mimeType),
            null
        )

        return insertedUri ?: Uri.fromFile(targetFile)
    }

    private fun inferMimeFromUrl(url: String): String {
        val path = url.substringBefore('?').lowercase(Locale.ROOT)
        return when {
            path.endsWith(".png") -> "image/png"
            path.endsWith(".webp") -> "image/webp"
            else -> "image/jpeg"
        }
    }

    private fun extensionForMime(mimeType: String?): String = when (mimeType) {
        "image/png" -> "png"
        "image/webp" -> "webp"
        else -> "jpg"
    }

    private fun sanitizeDisplayName(displayName: String, defaultExt: String): String {
        val base = displayName
            .trim()
            .replace(Regex("""[^a-zA-Z0-9._-]"""), "_")
            .trim('_')
            .ifEmpty { "warteg_${System.currentTimeMillis()}" }
        return if (
            base.endsWith(".jpg", ignoreCase = true) ||
            base.endsWith(".jpeg", ignoreCase = true) ||
            base.endsWith(".png", ignoreCase = true) ||
            base.endsWith(".webp", ignoreCase = true)
        ) {
            base
        } else {
            "$base.$defaultExt"
        }
    }
}
