package cn.mindnook.mobile.data.media

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 拍题图片压缩参数配置：默认压缩至 `<= 1MB` JPEG，长边不超过 `1920px`。
 */
data class ImageCompressionOptions(
    val maxBytes: Long = DEFAULT_MAX_BYTES,
    val maxDimensionPx: Int = DEFAULT_MAX_DIMENSION_PX,
    val initialQuality: Int = 88,
    val minQuality: Int = 45,
    val qualityStep: Int = 10,
) {
    init {
        require(maxBytes > 0L) { "maxBytes 必须大于 0" }
        require(maxDimensionPx > 0) { "maxDimensionPx 必须大于 0" }
        require(initialQuality in 1..100) { "initialQuality 需在 1..100 之间" }
        require(minQuality in 1..initialQuality) { "minQuality 需在 1..initialQuality 之间" }
        require(qualityStep > 0) { "qualityStep 必须大于 0" }
    }

    companion object {
        const val DEFAULT_MAX_BYTES: Long = 1024L * 1024L // 1 MB
        const val DEFAULT_MAX_DIMENSION_PX: Int = 1920
    }
}

data class CompressedImageResult(
    val file: File,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val qualityUsed: Int,
    val bypassed: Boolean,
)

/**
 * 纯后台协程图片压缩工具类：
 * 将相机拍题产生的高像素原图缩放并迭代压缩为 `<= 1MB` 的 JPEG 临时文件，避免上传 OCR 超时。
 */
object ImageCompressor {

    /**
     * 计算 2 的幂次 `inSampleSize`，保证解码后至少有一边不小于目标尺寸，兼顾内存与文字清晰度。
     */
    fun calculateInSampleSize(srcWidth: Int, srcHeight: Int, maxDimensionPx: Int): Int {
        if (srcWidth <= 0 || srcHeight <= 0 || maxDimensionPx <= 0) return 1
        var sampleSize = 1
        val longest = max(srcWidth, srcHeight)
        while ((longest / (sampleSize * 2)) >= maxDimensionPx) {
            sampleSize *= 2
        }
        return sampleSize
    }

    /**
     * 计算保持宽高比缩放后的目标宽高（若原图已不超过 [maxDimensionPx]，原样返回）。
     */
    fun calculateTargetDimensions(srcWidth: Int, srcHeight: Int, maxDimensionPx: Int): Pair<Int, Int> {
        if (srcWidth <= 0 || srcHeight <= 0 || maxDimensionPx <= 0) return srcWidth to srcHeight
        val longest = max(srcWidth, srcHeight)
        if (longest <= maxDimensionPx) return srcWidth to srcHeight
        val scale = maxDimensionPx.toDouble() / longest.toDouble()
        val targetW = max(1, (srcWidth * scale).roundToInt())
        val targetH = max(1, (srcHeight * scale).roundToInt())
        return targetW to targetH
    }

    /**
     * 生成 JPEG 压缩质量递减序列（如 `[88, 78, 68, 58, 48, 45]`），便于单测与确定性控制。
     */
    fun buildQualityLadder(options: ImageCompressionOptions): List<Int> {
        val ladder = mutableListOf<Int>()
        var q = options.initialQuality
        while (q > options.minQuality) {
            ladder.add(q)
            q = max(options.minQuality, q - options.qualityStep)
        }
        if (ladder.lastOrNull() != options.minQuality) {
            ladder.add(options.minQuality)
        }
        return ladder
    }

    /**
     * 在后台协程（默认 [Dispatchers.IO]）将 [sourceFile] 压缩至 `<= options.maxBytes` 的 JPEG 临时文件并写入 [outputDir]。
     */
    suspend fun compressToJpegUnderLimit(
        sourceFile: File,
        outputDir: File,
        options: ImageCompressionOptions = ImageCompressionOptions(),
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    ): CompressedImageResult = withContext(ioDispatcher) {
        require(sourceFile.exists() && sourceFile.isFile) { "待压缩图片不存在：${sourceFile.path}" }
        if (!outputDir.exists()) outputDir.mkdirs()

        val outputFile = File.createTempFile("mindnook_ocr_", ".jpg", outputDir)

        // 若源文件本身已是 JPEG 且体积已在 1MB 以内，直接快速拷贝到临时文件
        val isJpeg = sourceFile.extension.lowercase() in setOf("jpg", "jpeg")
        if (isJpeg && sourceFile.length() in 1L..options.maxBytes) {
            sourceFile.copyTo(outputFile, overwrite = true)
            return@withContext CompressedImageResult(
                file = outputFile,
                width = 0,
                height = 0,
                sizeBytes = outputFile.length(),
                qualityUsed = 100,
                bypassed = true,
            )
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(sourceFile.absolutePath, bounds)
        val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, options.maxDimensionPx)

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeFile(sourceFile.absolutePath, decodeOpts)
            ?: throw IllegalArgumentException("无法解码图片文件：${sourceFile.name}")

        var workingBitmap = scaleIfNeeded(decoded, options.maxDimensionPx)
        if (workingBitmap !== decoded) decoded.recycle()

        try {
            val ladder = buildQualityLadder(options)
            var bestBytes = ByteArray(0)
            var usedQuality = options.initialQuality

            for (scaleAttempt in 0..2) {
                for (quality in ladder) {
                    val baos = ByteArrayOutputStream()
                    workingBitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                    val bytes = baos.toByteArray()
                    bestBytes = bytes
                    usedQuality = quality
                    if (bytes.size <= options.maxBytes) {
                        FileOutputStream(outputFile).use { it.write(bytes) }
                        return@withContext CompressedImageResult(
                            file = outputFile,
                            width = workingBitmap.width,
                            height = workingBitmap.height,
                            sizeBytes = bytes.size.toLong(),
                            qualityUsed = usedQuality,
                            bypassed = false,
                        )
                    }
                }
                // 即使降到 minQuality 仍超过 1MB，则按 0.75 比例继续缩小一轮分辨率
                if (scaleAttempt < 2) {
                    val nextW = max(320, (workingBitmap.width * 0.75f).roundToInt())
                    val nextH = max(320, (workingBitmap.height * 0.75f).roundToInt())
                    val resized = Bitmap.createScaledBitmap(workingBitmap, nextW, nextH, true)
                    if (resized !== workingBitmap) {
                        workingBitmap.recycle()
                        workingBitmap = resized
                    }
                }
            }

            FileOutputStream(outputFile).use { it.write(bestBytes) }
            CompressedImageResult(
                file = outputFile,
                width = workingBitmap.width,
                height = workingBitmap.height,
                sizeBytes = bestBytes.size.toLong(),
                qualityUsed = min(usedQuality, options.minQuality),
                bypassed = false,
            )
        } finally {
            if (!workingBitmap.isRecycled) workingBitmap.recycle()
        }
    }

    private fun scaleIfNeeded(bitmap: Bitmap, maxDimensionPx: Int): Bitmap {
        val (targetW, targetH) = calculateTargetDimensions(bitmap.width, bitmap.height, maxDimensionPx)
        if (targetW == bitmap.width && targetH == bitmap.height) return bitmap
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }
}
