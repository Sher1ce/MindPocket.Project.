package cn.mindnook.mobile

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import cn.mindnook.mobile.data.media.ImageCompressor
import cn.mindnook.mobile.data.network.DataResult
import cn.mindnook.mobile.data.repository.MindNookRepository
import cn.mindnook.mobile.data.repository.MindNookRepositoryImpl
import cn.mindnook.mobile.model.OcrMode
import cn.mindnook.mobile.ui.components.HardwareActionBridge
import cn.mindnook.mobile.ui.components.IncomingShareBottomSheet
import cn.mindnook.mobile.ui.components.MindNookBrandSplashOverlay
import cn.mindnook.mobile.ui.components.PhotoPickerBottomSheet
import cn.mindnook.mobile.ui.navigation.MindNookApp
import cn.mindnook.mobile.ui.state.LocalLearningPrefs
import cn.mindnook.mobile.ui.theme.MindNookTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private data class PendingSharePayload(
    val title: String,
    val previewText: String,
    val sharedText: String? = null,
    val sharedUri: Uri? = null,
    val mimeType: String = "text/plain",
)

/**
 * MindNook 原生安卓主入口：
 * - 通过 `MindNookRepositoryImpl.create(applicationContext)` 自动启用持久化配置、CookieJar 与 DataStore 缓存；
 * - 完整承载真机硬件四件套：相机拍题 + 相册选图（经 ImageCompressor 压缩至 ≤1MB 后走 previewOcr）、
 *   真文件上传（uploadDocument）、微信/WPS 系统分享（ACTION_SEND）、原生语音提问（RecognizerIntent）。
 */
class MainActivity : ComponentActivity() {

    private val repository: MindNookRepository by lazy {
        MindNookRepositoryImpl.create(applicationContext, enableLogging = BuildConfig.DEBUG)
    }

    private var pendingCameraFile: File? = null
    private var showPhotoPickerSheet by mutableStateOf(false)
    private var pendingShare by mutableStateOf<PendingSharePayload?>(null)
    private var incomingChatPrompt by mutableStateOf<String?>(null)
    private var incomingAutoSend by mutableStateOf(false)
    private var hardwareStatusText by mutableStateOf<String?>(null)
    private var isHardwareBusy by mutableStateOf(false)
    private var voiceResultText by mutableStateOf<String?>(null)
    private var uploadCompletedVersion by mutableIntStateOf(0)

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) launchSystemCamera() else hardwareStatusText = "未授予相机权限，可在系统设置中开启或改用相册选图"
    }

    private val takePictureLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture(),
    ) { saved ->
        val file = pendingCameraFile
        if (saved && file != null && file.exists()) {
            processImageForOcrAndQa(file)
        }
    }

    private val pickPhotoLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            lifecycleScope.launch {
                val copied = copyUriToCacheFile(uri, "gallery_pick.jpg")
                if (copied != null) processImageForOcrAndQa(copied)
                else hardwareStatusText = "读取相册图片失败，请重试"
            }
        }
    }

    private val pickDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            uploadUriAsDocument(uri)
        }
    }

    private val voiceRecognizerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val recognized = matches?.firstOrNull()?.trim()
            if (!recognized.isNullOrEmpty()) {
                voiceResultText = recognized
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LocalLearningPrefs.init(applicationContext)
        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        handleIncomingShareIntent(intent)

        setContent {
            val systemDark = isSystemInDarkTheme()
            var isNightTheme by rememberSaveable { mutableStateOf(systemDark) }

            val hardwareBridge = HardwareActionBridge(
                onRequestPhotoSolve = { showPhotoPickerSheet = true },
                onRequestFileUpload = {
                    pickDocumentLauncher.launch(
                        arrayOf(
                            "application/pdf",
                            "image/*",
                            "text/plain",
                            "application/msword",
                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                        ),
                    )
                },
                onRequestVoiceInput = ::launchVoiceRecognition,
                hardwareStatusText = hardwareStatusText,
                isHardwareBusy = isHardwareBusy,
                voiceResultText = voiceResultText,
                onConsumeVoiceResult = { voiceResultText = null },
                uploadCompletedVersion = uploadCompletedVersion,
            )

            MindNookTheme(darkTheme = isNightTheme) {
                MindNookApp(
                    repository = repository,
                    isNightTheme = isNightTheme,
                    onToggleTheme = { isNightTheme = !isNightTheme },
                    hardware = hardwareBridge,
                    incomingSharePrompt = incomingChatPrompt,
                    incomingAutoSend = incomingAutoSend,
                    onConsumeIncomingShare = {
                        incomingChatPrompt = null
                        incomingAutoSend = false
                    },
                    onDismissHardwareStatus = { hardwareStatusText = null },
                )

                // 0.7 秒极简品牌开屏过渡，消除冷启动瞬间白屏生硬感
                MindNookBrandSplashOverlay()

                if (showPhotoPickerSheet) {
                    PhotoPickerBottomSheet(
                        onTakePhoto = ::requestCameraAndCapture,
                        onPickGallery = {
                            pickPhotoLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        onDismiss = { showPhotoPickerSheet = false },
                    )
                }

                pendingShare?.let { share ->
                    IncomingShareBottomSheet(
                        title = share.title,
                        previewText = share.previewText,
                        onAskAi = {
                            pendingShare = null
                            if (!share.sharedText.isNullOrBlank()) {
                                incomingChatPrompt = share.sharedText
                                incomingAutoSend = true
                            } else if (share.sharedUri != null && share.mimeType.startsWith("image/")) {
                                lifecycleScope.launch {
                                    val copied = copyUriToCacheFile(share.sharedUri, "shared_image.jpg")
                                    if (copied != null) processImageForOcrAndQa(copied)
                                }
                            } else {
                                incomingChatPrompt = "我分享了一份资料（${share.previewText}），请帮我梳理核心考点。"
                                incomingAutoSend = true
                            }
                        },
                        onImportMaterial = {
                            pendingShare = null
                            if (share.sharedUri != null) {
                                uploadUriAsDocument(share.sharedUri)
                            } else if (!share.sharedText.isNullOrBlank()) {
                                lifecycleScope.launch {
                                    val noteFile = withContext(Dispatchers.IO) {
                                        val dir = File(cacheDir, "uploads").apply { mkdirs() }
                                        File(dir, "share_note_${System.currentTimeMillis()}.txt").apply {
                                            writeText(share.sharedText)
                                        }
                                    }
                                    uploadLocalFileAsDocument(noteFile)
                                }
                            }
                        },
                        onDismiss = { pendingShare = null },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingShareIntent(intent)
    }

    private fun requestCameraAndCapture() {
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) launchSystemCamera() else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
    }

    private fun launchSystemCamera() {
        val cameraDir = File(cacheDir, "camera").apply { mkdirs() }
        val photoFile = File(cameraDir, "snap_${System.currentTimeMillis()}.jpg")
        pendingCameraFile = photoFile
        val photoUri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", photoFile)
        takePictureLauncher.launch(photoUri)
    }

    private fun launchVoiceRecognition() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.CHINA.toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PROMPT, "请说出你的问题或题目内容")
        }
        try {
            voiceRecognizerLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            hardwareStatusText = "当前手机未安装系统语音识别服务，请直接打字或拍照提问"
        }
    }

    private fun processImageForOcrAndQa(sourceFile: File) {
        lifecycleScope.launch {
            isHardwareBusy = true
            hardwareStatusText = "正在压缩图片并识别题目…"
            try {
                val outDir = File(cacheDir, "uploads").apply { mkdirs() }
                val compressed = ImageCompressor.compressToJpegUnderLimit(sourceFile, outDir)
                when (val res = repository.previewOcr(compressed.file, mode = OcrMode.FAST)) {
                    is DataResult.Success -> {
                        val recognized = res.data.text.trim()
                        incomingChatPrompt = if (recognized.isNotBlank()) {
                            "请帮我详细拆解这道拍题内容：\n$recognized"
                        } else {
                            "我拍了一道题（${compressed.file.name}），请帮我分步解答。"
                        }
                        incomingAutoSend = true
                        hardwareStatusText = "识图完成（已压缩至 ${compressed.sizeBytes / 1024}KB），正在进入答疑"
                    }
                    is DataResult.Error -> {
                        hardwareStatusText = "识图失败：${res.error.detail}"
                    }
                    else -> {
                        hardwareStatusText = "识图未能返回内容，请重新拍摄清晰照片"
                    }
                }
            } catch (t: Throwable) {
                hardwareStatusText = "图片处理失败：${t.message ?: "请重试"}"
            } finally {
                isHardwareBusy = false
            }
        }
    }

    private fun uploadUriAsDocument(uri: Uri) {
        lifecycleScope.launch {
            isHardwareBusy = true
            hardwareStatusText = "正在读取并上传资料…"
            val displayName = resolveDisplayName(uri) ?: "upload_${System.currentTimeMillis()}.pdf"
            val copied = copyUriToCacheFile(uri, displayName)
            if (copied == null) {
                isHardwareBusy = false
                hardwareStatusText = "无法读取所选文件，请重新选择"
                return@launch
            }
            uploadLocalFileAsDocument(copied)
        }
    }

    private suspend fun uploadLocalFileAsDocument(file: File) {
        val activeSpace = LocalLearningPrefs.state.value.activeSpace
        isHardwareBusy = true
        hardwareStatusText = "正在上传《${file.name}》到「${activeSpace.name}」…"
        when (val res = repository.uploadDocument(file = file, subjectId = activeSpace.backendSubjectId)) {
            is DataResult.Success -> {
                LocalLearningPrefs.bindUploadedDocumentToActiveSpace(res.data.id)
                LocalLearningPrefs.addSourceToNotebook(
                    notebookId = activeSpace.id,
                    title = res.data.title.ifBlank { file.name },
                    typeLabel = "本地上传",
                    pagesLabel = "${res.data.totalPages ?: 1} 页",
                    excerpt = "已上传至「${activeSpace.name}」的参考来源，勾选后将参与 AI 问答溯源。",
                )
                uploadCompletedVersion += 1
                hardwareStatusText = "已收入《${res.data.title}》到「${activeSpace.name}」来源"
            }
            is DataResult.Error -> {
                hardwareStatusText = "上传失败：${res.error.detail}"
            }
            else -> {
                hardwareStatusText = "上传已提交，请在来源页刷新查看"
            }
        }
        isHardwareBusy = false
    }

    private suspend fun copyUriToCacheFile(uri: Uri, targetName: String): File? = withContext(Dispatchers.IO) {
        runCatching {
            val safeName = targetName.replace(Regex("""[\\/:*?"<>|]"""), "_")
            val dir = File(cacheDir, "uploads").apply { mkdirs() }
            val target = File(dir, safeName)
            contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            } ?: return@withContext null
            target
        }.getOrNull()
    }

    private fun resolveDisplayName(uri: Uri): String? {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx)
            }
        }
        return uri.lastPathSegment
    }

    private fun handleIncomingShareIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val mime = intent.type ?: return
        val streamUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
        pendingShare = when {
            mime.startsWith("text/") -> {
                val txt = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
                if (txt.isEmpty()) null
                else PendingSharePayload(
                    title = "收到分享文本",
                    previewText = txt,
                    sharedText = txt,
                    mimeType = mime,
                )
            }
            mime.startsWith("image/") && streamUri != null -> PendingSharePayload(
                title = "收到分享图片",
                previewText = resolveDisplayName(streamUri) ?: "题目图片",
                sharedUri = streamUri,
                mimeType = mime,
            )
            mime == "application/pdf" && streamUri != null -> PendingSharePayload(
                title = "收到分享 PDF 资料",
                previewText = resolveDisplayName(streamUri) ?: "PDF 文档",
                sharedUri = streamUri,
                mimeType = mime,
            )
            else -> null
        }
    }
}
