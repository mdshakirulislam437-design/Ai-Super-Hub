package com.example.image

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.pow
import kotlin.math.roundToInt

data class ProcessedBitmapResult(
    val bytes: ByteArray,
    val width: Int,
    val height: Int,
    val mimeType: String
)

/**
 * Pure-JVM math helpers + real Android Bitmap/Canvas image processing engine for
 * non-AI local editor tools, background composition, and honest local resize fallback.
 */
object LocalImageBitmapProcessor {

    const val MAX_LOCAL_OUTPUT_DIMENSION = 4096
    const val MAX_AI_UPSCALE_DIMENSION = 8192

    fun validateUpscaleDimensions(
        srcWidth: Int,
        srcHeight: Int,
        scaleFactor: Int,
        maxDimension: Int = MAX_AI_UPSCALE_DIMENSION
    ): Result<Pair<Int, Int>> {
        if (srcWidth <= 0 || srcHeight <= 0) {
            return Result.failure(IllegalArgumentException("Source image has invalid dimensions."))
        }
        if (scaleFactor != 2 && scaleFactor != 4) {
            return Result.failure(IllegalArgumentException("Scale factor must be 2x or 4x."))
        }
        val outW = srcWidth * scaleFactor
        val outH = srcHeight * scaleFactor
        if (outW > maxDimension || outH > maxDimension) {
            return Result.failure(
                IllegalArgumentException(
                    "Target resolution ${outW}x$outH exceeds safe ${maxDimension}px maximum."
                )
            )
        }
        return Result.success(outW to outH)
    }

    fun computeResizeTargetDimensions(
        srcWidth: Int,
        srcHeight: Int,
        maxLongEdge: Int,
        forceSquare: Boolean = false
    ): Pair<Int, Int>? {
        if (srcWidth <= 0 || srcHeight <= 0 || maxLongEdge < 16) return null
        val clampedEdge = maxLongEdge.coerceAtMost(MAX_LOCAL_OUTPUT_DIMENSION)
        if (forceSquare) return clampedEdge to clampedEdge
        return if (srcWidth >= srcHeight) {
            val outW = clampedEdge
            val outH = ((clampedEdge.toFloat() / srcWidth) * srcHeight).roundToInt().coerceIn(16, MAX_LOCAL_OUTPUT_DIMENSION)
            outW to outH
        } else {
            val outH = clampedEdge
            val outW = ((clampedEdge.toFloat() / srcHeight) * srcWidth).roundToInt().coerceIn(16, MAX_LOCAL_OUTPUT_DIMENSION)
            outW to outH
        }
    }

    /**
     * Computes a deterministic 4x5 RGBA color transformation matrix matching Android ColorMatrix.
     * Runnable in pure JVM unit tests without android.graphics framework dependencies.
     */
    fun computeColorMatrixArray(
        brightness: Float = 0f,
        contrast: Float = 1f,
        saturation: Float = 1f,
        exposure: Float = 0f,
        filter: LocalImageColorFilter = LocalImageColorFilter.NONE
    ): FloatArray {
        val exposureScale = 2f.pow(exposure.coerceIn(-1f, 1f))
        val c = (contrast.coerceIn(0.4f, 2.2f)) * exposureScale
        val translate = 128f * (1f - contrast.coerceIn(0.4f, 2.2f)) + brightness.coerceIn(-100f, 100f) * 2.55f

        val base = floatArrayOf(
            c, 0f, 0f, 0f, translate,
            0f, c, 0f, 0f, translate,
            0f, 0f, c, 0f, translate,
            0f, 0f, 0f, 1f, 0f
        )

        val effectiveSat = when (filter) {
            LocalImageColorFilter.MONOCHROME, LocalImageColorFilter.NOIR -> 0f
            LocalImageColorFilter.VIVID -> (saturation * 1.35f).coerceIn(0f, 2f)
            LocalImageColorFilter.FADE -> (saturation * 0.72f).coerceIn(0f, 2f)
            else -> saturation.coerceIn(0f, 2f)
        }

        val satMatrix = buildSaturationMatrix(effectiveSat)
        var combined = multiply4x5(satMatrix, base)

        val filterTint: FloatArray? = when (filter) {
            LocalImageColorFilter.WARM -> floatArrayOf(
                1.08f, 0f, 0f, 0f, 8f,
                0f, 1.02f, 0f, 0f, 2f,
                0f, 0f, 0.90f, 0f, -6f,
                0f, 0f, 0f, 1f, 0f
            )
            LocalImageColorFilter.COOL -> floatArrayOf(
                0.92f, 0f, 0f, 0f, -4f,
                0f, 1.01f, 0f, 0f, 2f,
                0f, 0f, 1.12f, 0f, 10f,
                0f, 0f, 0f, 1f, 0f
            )
            LocalImageColorFilter.SEPIA -> floatArrayOf(
                0.393f, 0.769f, 0.189f, 0f, 0f,
                0.349f, 0.686f, 0.168f, 0f, 0f,
                0.272f, 0.534f, 0.131f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
            LocalImageColorFilter.NOIR -> floatArrayOf(
                1.25f, 0f, 0f, 0f, -24f,
                0f, 1.25f, 0f, 0f, -24f,
                0f, 0f, 1.25f, 0f, -24f,
                0f, 0f, 0f, 1f, 0f
            )
            LocalImageColorFilter.FADE -> floatArrayOf(
                0.92f, 0f, 0f, 0f, 18f,
                0f, 0.92f, 0f, 0f, 18f,
                0f, 0f, 0.92f, 0f, 22f,
                0f, 0f, 0f, 1f, 0f
            )
            else -> null
        }

        if (filterTint != null) {
            combined = multiply4x5(filterTint, combined)
        }
        return combined
    }

    private fun buildSaturationMatrix(sat: Float): FloatArray {
        val invSat = 1f - sat
        val r = 0.213f * invSat
        val g = 0.715f * invSat
        val b = 0.072f * invSat
        return floatArrayOf(
            r + sat, g, b, 0f, 0f,
            r, g + sat, b, 0f, 0f,
            r, g, b + sat, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
    }

    private fun multiply4x5(a: FloatArray, b: FloatArray): FloatArray {
        val out = FloatArray(20)
        for (row in 0..3) {
            val rowOff = row * 5
            for (col in 0..4) {
                var sum = 0f
                for (k in 0..3) {
                    sum += a[rowOff + k] * b[k * 5 + col]
                }
                if (col == 4) sum += a[rowOff + 4]
                out[rowOff + col] = sum
            }
        }
        return out
    }

    suspend fun applyLocalEdits(
        sourceBytes: ByteArray,
        params: LocalImageEditParams,
        exportFormat: ImageExportFormat = ImageExportFormat.PNG
    ): Result<ProcessedBitmapResult> = withContext(Dispatchers.Default) {
        runCatching {
            val decoded = BitmapFactory.decodeByteArray(sourceBytes, 0, sourceBytes.size)
                ?: error("Unable to decode image bitmap.")
            var working = decoded

            // 1. Crop
            val left = (params.cropLeftFrac.coerceIn(0f, 0.9f) * working.width).roundToInt()
            val top = (params.cropTopFrac.coerceIn(0f, 0.9f) * working.height).roundToInt()
            val right = (params.cropRightFrac.coerceIn(params.cropLeftFrac + 0.05f, 1f) * working.width).roundToInt()
            val bottom = (params.cropBottomFrac.coerceIn(params.cropTopFrac + 0.05f, 1f) * working.height).roundToInt()
            val cropW = (right - left).coerceAtLeast(16)
            val cropH = (bottom - top).coerceAtLeast(16)
            if (left > 0 || top > 0 || cropW < working.width || cropH < working.height) {
                working = Bitmap.createBitmap(working, left, top, cropW, cropH)
            }

            // 2. Rotate & Flip
            if (params.rotationDegrees != 0f || params.flipHorizontal || params.flipVertical) {
                val matrix = Matrix()
                if (params.flipHorizontal || params.flipVertical) {
                    matrix.postScale(
                        if (params.flipHorizontal) -1f else 1f,
                        if (params.flipVertical) -1f else 1f
                    )
                }
                if (params.rotationDegrees != 0f) {
                    matrix.postRotate(params.rotationDegrees)
                }
                working = Bitmap.createBitmap(working, 0, 0, working.width, working.height, matrix, true)
            }

            // 3. Resize
            val reqW = params.targetWidth
            val reqH = params.targetHeight
            if (reqW != null && reqH != null && reqW in 16..MAX_LOCAL_OUTPUT_DIMENSION && reqH in 16..MAX_LOCAL_OUTPUT_DIMENSION) {
                if (reqW != working.width || reqH != working.height) {
                    working = Bitmap.createScaledBitmap(working, reqW, reqH, true)
                }
            }

            // 4. Color adjustments + filters + text/image overlay onto ARGB_8888 output
            val outBitmap = Bitmap.createBitmap(working.width, working.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(outBitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val cm = ColorMatrix(
                computeColorMatrixArray(
                    brightness = params.brightness,
                    contrast = params.contrast,
                    saturation = params.saturation,
                    exposure = params.exposure,
                    filter = params.filter
                )
            )
            paint.colorFilter = ColorMatrixColorFilter(cm)
            canvas.drawBitmap(working, 0f, 0f, paint)

            // 5. Image overlay
            if (!params.overlayImagePath.isNullOrBlank()) {
                val overlayBmp = BitmapFactory.decodeFile(params.overlayImagePath)
                if (overlayBmp != null) {
                    val targetW = (outBitmap.width * 0.28f).roundToInt().coerceAtLeast(32)
                    val targetH = ((targetW.toFloat() / overlayBmp.width.coerceAtLeast(1)) * overlayBmp.height)
                        .roundToInt()
                        .coerceAtLeast(32)
                    val margin = (outBitmap.width * 0.04f).roundToInt()
                    val dst = Rect(
                        outBitmap.width - targetW - margin,
                        outBitmap.height - targetH - margin,
                        outBitmap.width - margin,
                        outBitmap.height - margin
                    )
                    canvas.drawBitmap(overlayBmp, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                    overlayBmp.recycle()
                }
            }

            // 6. Text overlay
            if (params.overlayText.isNotBlank()) {
                val scaledSize = (outBitmap.width / 360f).coerceIn(0.8f, 4f) * params.overlayTextSizeSp
                val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = params.overlayTextColorArgb
                    textSize = scaledSize
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                    setShadowLayer(6f, 0f, 3f, Color.argb(180, 0, 0, 0))
                }
                canvas.drawText(
                    params.overlayText.take(80),
                    outBitmap.width / 2f,
                    outBitmap.height * 0.88f,
                    textPaint
                )
            }

            val sharpened = if (params.sharpness > 1f) {
                applyUnsharpMask(outBitmap, params.sharpness / 100f)
            } else {
                outBitmap
            }

            encodeBitmap(sharpened, exportFormat)
        }
    }

    /**
     * Composites a foreground image (typically transparent PNG cutout) over a selected background
     * mode. Never generates fake checkerboard patterns into exported files.
     */
    suspend fun composeBackground(
        foregroundBytes: ByteArray,
        mode: ImageBackgroundMode,
        solidColorArgb: Int = Color.WHITE,
        customBackgroundBytes: ByteArray? = null,
        exportFormat: ImageExportFormat = if (mode == ImageBackgroundMode.TRANSPARENT) ImageExportFormat.PNG else ImageExportFormat.JPG
    ): Result<ProcessedBitmapResult> = withContext(Dispatchers.Default) {
        runCatching {
            val fg = BitmapFactory.decodeByteArray(foregroundBytes, 0, foregroundBytes.size)
                ?: error("Unable to decode subject image.")
            val out = Bitmap.createBitmap(fg.width, fg.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)

            when (mode) {
                ImageBackgroundMode.TRANSPARENT -> Unit
                ImageBackgroundMode.WHITE -> canvas.drawColor(Color.WHITE)
                ImageBackgroundMode.BLACK -> canvas.drawColor(Color.BLACK)
                ImageBackgroundMode.CUSTOM_COLOR -> canvas.drawColor(solidColorArgb)
                ImageBackgroundMode.CUSTOM_IMAGE, ImageBackgroundMode.AI_GENERATED -> {
                    val bgBmp = customBackgroundBytes?.let {
                        BitmapFactory.decodeByteArray(it, 0, it.size)
                    }
                    if (bgBmp != null) {
                        val scale = maxOf(
                            out.width.toFloat() / bgBmp.width.coerceAtLeast(1),
                            out.height.toFloat() / bgBmp.height.coerceAtLeast(1)
                        )
                        val drawW = bgBmp.width * scale
                        val drawH = bgBmp.height * scale
                        val left = (out.width - drawW) / 2f
                        val top = (out.height - drawH) / 2f
                        canvas.drawBitmap(
                            bgBmp,
                            null,
                            RectF(left, top, left + drawW, top + drawH),
                            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                        )
                        bgBmp.recycle()
                    } else {
                        canvas.drawColor(solidColorArgb)
                    }
                }
            }

            canvas.drawBitmap(fg, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            val actualFormat = if (mode == ImageBackgroundMode.TRANSPARENT) ImageExportFormat.PNG else exportFormat
            encodeBitmap(out, actualFormat)
        }
    }

    /**
     * Performs honest local bilinear resampling + mild sharpening/smoothing.
     * Explicitly labeled as local resampling rather than AI super-resolution.
     */
    suspend fun localStandardResize(
        sourceBytes: ByteArray,
        scaleFactor: Int,
        detailEnhancementPercent: Int = 0,
        noiseReductionPercent: Int = 0,
        sharpeningPercent: Int = 0
    ): Result<ProcessedBitmapResult> = withContext(Dispatchers.Default) {
        runCatching {
            val decoded = BitmapFactory.decodeByteArray(sourceBytes, 0, sourceBytes.size)
                ?: error("Unable to decode image for local resize.")
            val dims = validateUpscaleDimensions(
                srcWidth = decoded.width,
                srcHeight = decoded.height,
                scaleFactor = scaleFactor,
                maxDimension = MAX_LOCAL_OUTPUT_DIMENSION
            ).getOrThrow()

            val smoothed = if (noiseReductionPercent > 5) {
                applyNoiseSmoothing(decoded, (noiseReductionPercent / 100f) * 0.55f)
            } else {
                decoded
            }

            val scaled = Bitmap.createScaledBitmap(smoothed, dims.first, dims.second, true)
            val combinedDetail = (sharpeningPercent * 0.65f + detailEnhancementPercent * 0.35f)
            val resultBitmap = if (combinedDetail > 5f) {
                applyUnsharpMask(scaled, (combinedDetail / 100f) * 0.7f)
            } else {
                scaled
            }
            encodeBitmap(resultBitmap, ImageExportFormat.PNG)
        }
    }

    private fun applyNoiseSmoothing(src: Bitmap, blend: Float): Bitmap {
        val clamped = blend.coerceIn(0f, 0.75f)
        if (clamped <= 0.02f) return src
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        val outPixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val idx = y * w + x
                val c = pixels[idx]
                if (x == 0 || y == 0 || x == w - 1 || y == h - 1) {
                    outPixels[idx] = c
                    continue
                }
                val up = pixels[(y - 1) * w + x]
                val down = pixels[(y + 1) * w + x]
                val left = pixels[y * w + (x - 1)]
                val right = pixels[y * w + (x + 1)]
                val avgR = (((up ushr 16) and 0xff) + ((down ushr 16) and 0xff) + ((left ushr 16) and 0xff) + ((right ushr 16) and 0xff)) / 4f
                val avgG = (((up ushr 8) and 0xff) + ((down ushr 8) and 0xff) + ((left ushr 8) and 0xff) + ((right ushr 8) and 0xff)) / 4f
                val avgB = ((up and 0xff) + (down and 0xff) + (left and 0xff) + (right and 0xff)) / 4f

                val r = ((c ushr 16) and 0xff)
                val g = ((c ushr 8) and 0xff)
                val b = (c and 0xff)
                val a = (c ushr 24) and 0xff

                val nr = (r + clamped * (avgR - r)).roundToInt().coerceIn(0, 255)
                val ng = (g + clamped * (avgG - g)).roundToInt().coerceIn(0, 255)
                val nb = (b + clamped * (avgB - b)).roundToInt().coerceIn(0, 255)
                outPixels[idx] = (a shl 24) or (nr shl 16) or (ng shl 8) or nb
            }
        }
        return Bitmap.createBitmap(outPixels, w, h, Bitmap.Config.ARGB_8888)
    }

    fun inspectBitmapDimensions(bytes: ByteArray): Pair<Int, Int>? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        return if (opts.outWidth > 0 && opts.outHeight > 0) opts.outWidth to opts.outHeight else null
    }

    private fun applyUnsharpMask(src: Bitmap, amount: Float): Bitmap {
        val clamped = amount.coerceIn(0f, 0.85f)
        if (clamped <= 0.01f) return src
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        val outPixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val idx = y * w + x
                val c = pixels[idx]
                if (x == 0 || y == 0 || x == w - 1 || y == h - 1) {
                    outPixels[idx] = c
                    continue
                }
                val up = pixels[(y - 1) * w + x]
                val down = pixels[(y + 1) * w + x]
                val left = pixels[y * w + (x - 1)]
                val right = pixels[y * w + (x + 1)]
                val avgR = (((up ushr 16) and 0xff) + ((down ushr 16) and 0xff) + ((left ushr 16) and 0xff) + ((right ushr 16) and 0xff)) / 4f
                val avgG = (((up ushr 8) and 0xff) + ((down ushr 8) and 0xff) + ((left ushr 8) and 0xff) + ((right ushr 8) and 0xff)) / 4f
                val avgB = ((up and 0xff) + (down and 0xff) + (left and 0xff) + (right and 0xff)) / 4f

                val r = ((c ushr 16) and 0xff)
                val g = ((c ushr 8) and 0xff)
                val b = (c and 0xff)
                val a = (c ushr 24) and 0xff

                val nr = (r + clamped * (r - avgR)).roundToInt().coerceIn(0, 255)
                val ng = (g + clamped * (g - avgG)).roundToInt().coerceIn(0, 255)
                val nb = (b + clamped * (b - avgB)).roundToInt().coerceIn(0, 255)
                outPixels[idx] = (a shl 24) or (nr shl 16) or (ng shl 8) or nb
            }
        }
        return Bitmap.createBitmap(outPixels, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun encodeBitmap(bitmap: Bitmap, format: ImageExportFormat): ProcessedBitmapResult {
        val out = ByteArrayOutputStream()
        when (format) {
            ImageExportFormat.PNG -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            ImageExportFormat.JPG -> bitmap.compress(Bitmap.CompressFormat.JPEG, 94, out)
        }
        return ProcessedBitmapResult(
            bytes = out.toByteArray(),
            width = bitmap.width,
            height = bitmap.height,
            mimeType = format.mimeType
        )
    }
}
