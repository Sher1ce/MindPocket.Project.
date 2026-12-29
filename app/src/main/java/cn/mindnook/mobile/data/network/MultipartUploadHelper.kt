package cn.mindnook.mobile.data.network

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.util.Locale

/**
 * 资料上传与拍题 OCR 的 Multipart 构造与体积校验工具。
 *
 * 对齐 `MindNook-src/docs/project-brain/API_CONTRACTS.md` §2：
 * - 单文档与拍题图片上传上限均为 10MB（超限前即在客户端拦截，给出明确中文错误，避免白费流量）。
 */
object MultipartUploadHelper {

    const val MAX_UPLOAD_BYTES: Long = 10L * 1024L * 1024L

    private val PLAIN_TEXT = "text/plain; charset=utf-8".toMediaType()

    /**
     * 校验待上传文件存在且体积 `<= maxBytes`（默认 10MB），不满足时抛出带明确中文说明的 [ApiError]。
     */
    fun validateFileForUpload(file: File, maxBytes: Long = MAX_UPLOAD_BYTES) {
        if (!file.exists() || !file.isFile) {
            throw ApiError(
                detail = "文件不存在或无法读取，请重新选择。",
                statusCode = 422,
                code = "FILE_NOT_FOUND",
                kind = ApiErrorKind.VALIDATION_422,
                retryable = false,
            )
        }
        val size = file.length()
        if (size <= 0L) {
            throw ApiError(
                detail = "所选文件为空（0 字节），无法上传。",
                statusCode = 422,
                code = "FILE_EMPTY",
                kind = ApiErrorKind.VALIDATION_422,
                retryable = false,
            )
        }
        if (size > maxBytes) {
            val sizeMb = String.format(Locale.US, "%.2f", size.toDouble() / (1024.0 * 1024.0))
            val limitMb = String.format(Locale.US, "%.0f", maxBytes.toDouble() / (1024.0 * 1024.0))
            throw ApiError(
                detail = "文件体积为 ${sizeMb}MB，超过 ${limitMb}MB 上传上限，请压缩或拆分后再上传。",
                statusCode = 413,
                code = "FILE_TOO_LARGE",
                kind = ApiErrorKind.VALIDATION_422,
                retryable = false,
            )
        }
    }

    fun buildFilePart(file: File, partName: String = "file"): MultipartBody.Part {
        val mime = guessMimeType(file.name)
        val body = file.asRequestBody(mime.toMediaType())
        return MultipartBody.Part.createFormData(partName, file.name, body)
    }

    fun textPart(value: String): RequestBody = value.toRequestBody(PLAIN_TEXT)

    fun guessMimeType(filename: String): String = when (filename.substringAfterLast('.', "").lowercase(Locale.US)) {
        "pdf" -> "application/pdf"
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "bmp" -> "image/bmp"
        "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
        "md" -> "text/markdown"
        "txt" -> "text/plain"
        else -> "application/octet-stream"
    }
}
