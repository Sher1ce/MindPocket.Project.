package cn.mindnook.mobile.ui.screens.qa

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import cn.mindnook.mobile.data.ConnectionMode
import cn.mindnook.mobile.data.RuntimeConfigSnapshot
import cn.mindnook.mobile.data.media.ImageCompressionOptions
import cn.mindnook.mobile.data.media.ImageCompressor
import cn.mindnook.mobile.data.mock.MockStudentFixtures
import cn.mindnook.mobile.data.network.DataResult
import cn.mindnook.mobile.data.network.DirectLlmClient
import cn.mindnook.mobile.data.network.DirectLlmConfig
import cn.mindnook.mobile.data.network.DirectLlmEvent
import cn.mindnook.mobile.data.network.DirectLlmMessage
import cn.mindnook.mobile.data.network.JsonConfig
import cn.mindnook.mobile.data.repository.MindNookRepository
import cn.mindnook.mobile.model.ChatStreamEvent
import cn.mindnook.mobile.model.OcrMode
import cn.mindnook.mobile.model.SendMessageInput
import cn.mindnook.mobile.ui.components.HairlineDivider
import cn.mindnook.mobile.ui.components.HardwareActionBridge
import cn.mindnook.mobile.ui.components.LocalMindNookToast
import cn.mindnook.mobile.ui.components.MindNookShimmerCard
import cn.mindnook.mobile.ui.components.PhotoPickerBottomSheet
import cn.mindnook.mobile.ui.components.RichLearningText
import cn.mindnook.mobile.ui.components.ToastTone
import cn.mindnook.mobile.ui.components.mnPressScale
import cn.mindnook.mobile.ui.components.rememberMindNookHaptics
import cn.mindnook.mobile.ui.state.LocalLearningPrefs
import cn.mindnook.mobile.ui.state.SubjectSpace
import cn.mindnook.mobile.ui.theme.MindNookRadius
import cn.mindnook.mobile.ui.theme.MindNookTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import java.io.File
import kotlin.math.max

private const val PHOTO_QA_BOTTOM_ANCHOR_KEY = "standalone_photo_qa_bottom_anchor"
private const val PHOTO_QA_SYSTEM_PROMPT = "你是 MindPocket 伴学助手，回答清晰、克制、重在启发理解。"
private const val PHOTO_DIRECT_IMAGE_ONLY_PROMPT = "请识别图片中的题目，先简述你看到的题干与条件，再分步给出清晰解答与易错提醒。"
private const val MAX_MULTIMODAL_IMAGE_BYTES = 900L * 1024L
private const val MULTIMODAL_TARGET_MAX_BYTES = 512L * 1024L
private const val MULTIMODAL_TARGET_MAX_DIM_PX = 1280
private const val THUMBNAIL_TARGET_PX = 240
private const val MAX_PICKED_STREAM_BYTES = 20L * 1024L * 1024L

@Serializable
private data class StandaloneQaTurn(
    val id: String,
    val isUser: Boolean,
    val content: String,
    val imageLabel: String? = null,
)

private data class PhotoReviewDraft(
    val compressedFile: File,
    val displayName: String,
    val sizeBytes: Long,
    val thumbnail: ImageBitmap?,
    val modeBadge: String,
    val statusLine: String,
    val isLowConfidence: Boolean = false,
    val editedStem: String = "",
    val visionFallbackNotice: String? = null,
    val forceTextOnly: Boolean = false,
)

/**
 * 独立纯净全屏「AI 拍题答疑」页面（类似主流 AI 对话 App）：
 * - 顶栏极简：`← 返回` + `AI 拍题答疑` + 右侧 `新对话`，不含任何笔记本「来源 / 章节」元素；
 * - 拍照/选图后先呈现克制的书院纸墨「识题核对」卡片，支持检查缩略图与直接修改识别文本再发问；
 * - `DIRECT_LLM` 支持压缩 JPEG 转 Base64 Data URL 真实多模态流式答疑，并在模型不支持图片时优雅降级引导改发文本；
 * - `DIRECT_LLM` 系统提示自动注入本地学习记忆（仅进 system message），并在回复完成后异步沉淀记忆；
 * - 流式输出仅在底部时吸附，用户上滑立即停止强制拉底，支持生成中一键停止；
 * - 每条 AI 解答下方提供可选轻量按钮 `收入笔记本 ▾`，由用户主动决定是否收入。
 */
@Composable
fun StandalonePhotoQaScreen(
    repository: MindNookRepository,
    hardware: HardwareActionBridge,
    initialPrompt: String? = null,
    autoSendInitialPrompt: Boolean = false,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    val context = LocalContext.current
    val toast = LocalMindNookToast.current
    val haptics = rememberMindNookHaptics()
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val profile by LocalLearningPrefs.state.collectAsState()

    var savedTurnsJson by rememberSaveable { mutableStateOf("") }
    val turns = remember {
        mutableStateListOf<StandaloneQaTurn>().apply {
            if (savedTurnsJson.isNotBlank()) {
                val restored = runCatching {
                    JsonConfig.instance.decodeFromString<List<StandaloneQaTurn>>(savedTurnsJson)
                }.getOrDefault(emptyList())
                addAll(restored)
            }
        }
    }
    var inputText by rememberSaveable(initialPrompt) {
        mutableStateOf(if (autoSendInitialPrompt) "" else initialPrompt.orEmpty())
    }
    var lastHandledAutoPrompt by rememberSaveable { mutableStateOf<String?>(null) }
    var streamingStage by remember { mutableStateOf<String?>(null) }
    var isStreaming by remember { mutableStateOf(false) }
    var activeStreamJob by remember { mutableStateOf<Job?>(null) }
    var photoPrepJob by remember { mutableStateOf<Job?>(null) }
    var pendingSaveTurn by remember { mutableStateOf<StandaloneQaTurn?>(null) }
    var selectedHelpLevelName by rememberSaveable { mutableStateOf(HelpLevel.STEP_BY_STEP.name) }
    val selectedHelpLevel = runCatching { HelpLevel.valueOf(selectedHelpLevelName) }
        .getOrDefault(HelpLevel.STEP_BY_STEP)

    // 本地拍题 / 选图与「识题核对」状态
    var showPhotoPickerSheet by remember { mutableStateOf(false) }
    var pendingCameraPath by rememberSaveable { mutableStateOf<String?>(null) }
    var isPreparingPhoto by remember { mutableStateOf(false) }
    var photoPrepHint by remember { mutableStateOf("正在压缩图片并准备识题核对…") }
    var pendingPhotoDraft by remember { mutableStateOf<PhotoReviewDraft?>(null) }

    // 智能吸底控制：已在底部才吸附，用户手指上滑立即停止强制拉底
    var shouldStickToBottom by remember { mutableStateOf(true) }
    val isUserDragging by listState.interactionSource.collectIsDraggedAsState()
    val isAtBottom by remember(listState) {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val total = layoutInfo.totalItemsCount
            if (total == 0) {
                true
            } else {
                val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()
                lastVisible != null &&
                    (lastVisible.key == PHOTO_QA_BOTTOM_ANCHOR_KEY || lastVisible.index >= total - 1)
            }
        }
    }

    LaunchedEffect(isUserDragging, isAtBottom) {
        if (isUserDragging) {
            shouldStickToBottom = isAtBottom
        } else if (isAtBottom) {
            shouldStickToBottom = true
        }
    }

    fun persistTurnsSnapshot() {
        runCatching {
            savedTurnsJson = JsonConfig.instance.encodeToString(turns.takeLast(30))
        }
    }

    fun stopCurrentStreaming() {
        activeStreamJob?.cancel()
        activeStreamJob = null
        streamingStage = null
        isStreaming = false
        val last = turns.lastOrNull()
        if (last != null && !last.isUser && last.content.isBlank()) {
            turns.removeAt(turns.lastIndex)
        }
        persistTurnsSnapshot()
    }

    fun triggerAsyncMemoryExtract(
        config: RuntimeConfigSnapshot,
        userMessage: String,
        assistantReply: String,
    ) {
        if (userMessage.isBlank() || assistantReply.isBlank()) return
        repository.memoryExtractor.launchExtractAsync(
            scope = scope,
            profileMode = config.connectionMode,
            subjectId = null,
            userMessage = userMessage,
            assistantReply = assistantReply,
            directConfig = DirectLlmConfig.fromSnapshot(config),
        ) { saved ->
            val fresh = saved.firstOrNull { !it.deduplicated } ?: return@launchExtractAsync
            val clean = fresh.entry.content.trim()
            if (clean.isNotEmpty()) {
                val snippet = if (clean.length > 22) "${clean.take(22)}…" else clean
                toast.show("已记住：$snippet", ToastTone.Memory)
            }
        }
    }

    fun preparePhotoForReview(sourceFile: File, displayNameHint: String? = null) {
        photoPrepJob?.cancel()
        photoPrepJob = scope.launch {
            isPreparingPhoto = true
            val config = repository.currentRuntimeConfig()
            photoPrepHint = when (config.connectionMode) {
                ConnectionMode.BACKEND -> "正在压缩图片并调用后端 OCR 预填题干…"
                ConnectionMode.DIRECT_LLM -> "正在压缩图片以适配直连多模态识图…"
                ConnectionMode.MOCK -> "正在压缩图片并预填演示识题文本…"
            }
            try {
                val outDir = File(context.cacheDir, "uploads").apply { mkdirs() }
                val compressed = ImageCompressor.compressToJpegUnderLimit(
                    sourceFile = sourceFile,
                    outputDir = outDir,
                    options = ImageCompressionOptions(
                        maxBytes = MULTIMODAL_TARGET_MAX_BYTES,
                        maxDimensionPx = MULTIMODAL_TARGET_MAX_DIM_PX,
                        initialQuality = 85,
                        minQuality = 45,
                        qualityStep = 10,
                    ),
                )
                val thumbnail = decodeSafeThumbnail(compressed.file, THUMBNAIL_TARGET_PX)
                val sizeKb = max(1L, compressed.sizeBytes / 1024L)
                val labelName = displayNameHint?.takeIf { it.isNotBlank() } ?: compressed.file.name

                when (config.connectionMode) {
                    ConnectionMode.BACKEND -> {
                        when (val ocrRes = repository.previewOcr(compressed.file, mode = OcrMode.FAST)) {
                            is DataResult.Success -> {
                                val text = ocrRes.data.text.trim()
                                val lowConf = ocrRes.data.lowConfidence == true
                                pendingPhotoDraft = PhotoReviewDraft(
                                    compressedFile = compressed.file,
                                    displayName = labelName,
                                    sizeBytes = compressed.sizeBytes,
                                    thumbnail = thumbnail,
                                    modeBadge = "OCR 预填",
                                    statusLine = when {
                                        text.isBlank() -> "已压缩 ${sizeKb}KB · 未检测到清晰文字，请手动补充题干"
                                        lowConf -> "已压缩 ${sizeKb}KB · 部分符号置信度偏低，请重点核对"
                                        else -> "已压缩 ${sizeKb}KB · 后端 OCR 已预填，可直接修正"
                                    },
                                    isLowConfidence = lowConf || text.isBlank(),
                                    editedStem = text,
                                )
                            }

                            is DataResult.Error -> {
                                pendingPhotoDraft = PhotoReviewDraft(
                                    compressedFile = compressed.file,
                                    displayName = labelName,
                                    sizeBytes = compressed.sizeBytes,
                                    thumbnail = thumbnail,
                                    modeBadge = "手动核对",
                                    statusLine = "已压缩 ${sizeKb}KB · OCR 暂不可用，请直接输入或粘贴题干",
                                    isLowConfidence = true,
                                    editedStem = "",
                                )
                                toast.show("识字预填失败：${ocrRes.error.detail}", ToastTone.Error)
                            }

                            else -> {
                                pendingPhotoDraft = PhotoReviewDraft(
                                    compressedFile = compressed.file,
                                    displayName = labelName,
                                    sizeBytes = compressed.sizeBytes,
                                    thumbnail = thumbnail,
                                    modeBadge = "手动核对",
                                    statusLine = "已压缩 ${sizeKb}KB · 请核对或补充题干后发问",
                                    editedStem = "",
                                )
                            }
                        }
                    }

                    ConnectionMode.DIRECT_LLM -> {
                        val status = if (config.directApiKey.isNotBlank()) {
                            "已压缩 ${sizeKb}KB · 支持直连 ${config.directModel} 识图，也可先补充题干"
                        } else {
                            "已压缩 ${sizeKb}KB · 未配置直连 Key，发送时将降级为本地演示答疑"
                        }
                        pendingPhotoDraft = PhotoReviewDraft(
                            compressedFile = compressed.file,
                            displayName = labelName,
                            sizeBytes = compressed.sizeBytes,
                            thumbnail = thumbnail,
                            modeBadge = "直连识图",
                            statusLine = status,
                            editedStem = "",
                        )
                    }

                    ConnectionMode.MOCK -> {
                        val mockOcr = (repository.previewOcr(compressed.file, mode = OcrMode.FAST) as? DataResult.Success)
                            ?.data?.text?.trim().orEmpty()
                        pendingPhotoDraft = PhotoReviewDraft(
                            compressedFile = compressed.file,
                            displayName = labelName,
                            sizeBytes = compressed.sizeBytes,
                            thumbnail = thumbnail,
                            modeBadge = "离线演示",
                            statusLine = "已压缩 ${sizeKb}KB · 已预填演示识题文本，可直接修改后发问",
                            editedStem = mockOcr,
                        )
                    }
                }
                haptics.confirm()
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                haptics.warning()
                toast.show("图片处理失败：${t.message ?: "请重新拍摄或选择清晰照片"}", ToastTone.Error)
            } finally {
                isPreparingPhoto = false
            }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { saved ->
        val path = pendingCameraPath
        pendingCameraPath = null
        val file = path?.let(::File)
        if (saved && file != null && file.exists() && file.length() > 0L) {
            preparePhotoForReview(sourceFile = file, displayNameHint = file.name)
        }
    }

    fun launchSystemCamera() {
        runCatching {
            val cameraDir = File(context.cacheDir, "camera").apply { mkdirs() }
            val photoFile = File(cameraDir, "snap_${System.currentTimeMillis()}.jpg")
            pendingCameraPath = photoFile.absolutePath
            val photoUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
            takePictureLauncher.launch(photoUri)
        }.onFailure {
            pendingCameraPath = null
            haptics.warning()
            toast.show("无法拉起系统相机，可改用相册选图", ToastTone.Error)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            launchSystemCamera()
        } else {
            haptics.warning()
            toast.show("未授予相机权限，可在系统设置开启或改用相册选图", ToastTone.Error)
        }
    }

    val pickPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val copied = copyUriToPhotoCache(context, uri)
                if (copied != null) {
                    preparePhotoForReview(sourceFile = copied, displayNameHint = copied.name)
                } else {
                    haptics.warning()
                    toast.show("读取相册图片失败，请重试", ToastTone.Error)
                }
            }
        }
    }

    fun requestCameraAndCapture() {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            launchSystemCamera()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun openPhotoPicker() {
        if (isStreaming || activeStreamJob?.isActive == true) {
            toast.show("请先等待或停止当前解答", ToastTone.Info)
            return
        }
        haptics.tap()
        showPhotoPickerSheet = true
    }

    DisposableEffect(Unit) {
        onDispose {
            activeStreamJob?.cancel()
            activeStreamJob = null
            photoPrepJob?.cancel()
            photoPrepJob = null
        }
    }

    fun sendQuestion(
        raw: String,
        attachedDraft: PhotoReviewDraft? = null,
        imageOnly: Boolean = false,
    ) {
        val cleanText = raw.trim()
        if (cleanText.isEmpty() && !imageOnly) return
        if (isStreaming || activeStreamJob?.isActive == true) return

        val config = repository.currentRuntimeConfig()
        val useDirectLlm = config.connectionMode == ConnectionMode.DIRECT_LLM && config.directApiKey.isNotBlank()
        val shouldAttachImage = useDirectLlm && attachedDraft != null && !attachedDraft.forceTextOnly

        val promptForModel = when {
            cleanText.isNotEmpty() && shouldAttachImage ->
                "以下是用户核对后的题干与补充说明（如与原图有细微出入，请结合图片核对并优先回应用户关注点）：\n$cleanText"
            cleanText.isNotEmpty() -> cleanText
            imageOnly -> PHOTO_DIRECT_IMAGE_ONLY_PROMPT
            else -> return
        }

        val displayUserText = when {
            cleanText.isNotEmpty() -> cleanText
            attachedDraft != null -> "请识别并解答这张拍题图片中的题目"
            else -> return
        }
        val attachmentLabel = attachedDraft?.let {
            val kb = max(1L, it.sizeBytes / 1024L)
            "${it.displayName} · ${kb}KB"
        }

        if (config.connectionMode == ConnectionMode.DIRECT_LLM && config.directApiKey.isBlank()) {
            toast.show("直连模式未配置 API Key，已自动使用本地演示回复", ToastTone.Info)
        }

        val draftSnapshot = attachedDraft
        if (attachedDraft != null) {
            pendingPhotoDraft = null
        }

        shouldStickToBottom = true
        val priorTurns = turns.toList()
        val now = System.currentTimeMillis()
        turns.add(
            StandaloneQaTurn(
                id = "u_$now",
                isUser = true,
                content = displayUserText,
                imageLabel = attachmentLabel,
            ),
        )
        val aiId = "a_${now + 1}"
        turns.add(StandaloneQaTurn(id = aiId, isUser = false, content = ""))

        isStreaming = true
        activeStreamJob = scope.launch {
            val sb = StringBuilder()
            var encodedImageDataUrl: String? = null
            try {
                if (shouldAttachImage) {
                    val safeDraft = draftSnapshot ?: return@launch
                    streamingStage = "正在安全编码拍题图片…"
                    encodedImageDataUrl = encodeImageFileToDataUrl(safeDraft.compressedFile)
                    if (encodedImageDataUrl == null) {
                        if (cleanText.isBlank()) {
                            // 仅发图模式下编码失败：回退并恢复核对卡引导填文字
                            haptics.warning()
                            toast.show("图片读取失败或超出安全体积，请在「识题核对」输入题干后发问", ToastTone.Error)
                            turns.removeAll { it.id == "u_$now" || it.id == aiId }
                            pendingPhotoDraft = safeDraft.copy(
                                visionFallbackNotice = "本地图片编码失败，请直接编辑或粘贴题干后点击「确认题干并发问」。",
                                forceTextOnly = true,
                            )
                            return@launch
                        } else {
                            toast.show("图片编码失败，已自动降级为纯文本提问", ToastTone.Info)
                        }
                    }
                }

                val sentWithImage = encodedImageDataUrl != null
                streamingStage = when {
                    useDirectLlm && sentWithImage -> "正在直连 ${config.directModel} 多模态识图并拆解思路…"
                    useDirectLlm -> "正在直连 ${config.directModel} 拆解思路…"
                    else -> "正在拆解思路…"
                }

                if (useDirectLlm) {
                    val memoryBundle = repository.buildLocalMemoryContext(
                        subjectId = null,
                        userQuery = displayUserText,
                        profileMode = config.connectionMode,
                    )
                    val systemPrompt = buildString {
                        append(PHOTO_QA_SYSTEM_PROMPT)
                        append("\n当前帮助程度：${selectedHelpLevel.label}。教学指令：${selectedHelpLevel.promptDirective}。")
                        if (selectedHelpLevel == HelpLevel.FULL_SOLUTION) {
                            append("\n学习证据要求：本轮提供了完整解答，不能据此判定学生已独立掌握，请在结尾提醒学生过两天无提示独立重做验证。")
                        }
                        if (memoryBundle.promptBlock.isNotBlank()) {
                            append("\n\n")
                            append(memoryBundle.promptBlock)
                        }
                    }
                    val directMessages = buildList {
                        add(DirectLlmMessage(role = "system", content = systemPrompt))
                        priorTurns
                            .filter { it.content.isNotBlank() }
                            .takeLast(12)
                            .forEach { t ->
                                add(
                                    DirectLlmMessage(
                                        role = if (t.isUser) "user" else "assistant",
                                        content = t.content,
                                    ),
                                )
                            }
                        add(
                            DirectLlmMessage(
                                role = "user",
                                content = promptForModel,
                                imageDataUrl = encodedImageDataUrl,
                            ),
                        )
                    }
                    DirectLlmClient.default.streamChat(config, directMessages)
                        .catch { t ->
                            if (t is CancellationException) throw t
                            val safeMsg = DirectLlmClient.sanitizeErrorText(
                                t.message?.takeIf { it.isNotBlank() } ?: "直连模型请求失败，请检查网络或配置后重试。",
                                config.directApiKey,
                            )
                            haptics.warning()
                            toast.show(safeMsg, ToastTone.Error)
                            val idx = turns.indexOfFirst { it.id == aiId }
                            if (idx >= 0) {
                                turns[idx] = if (turns[idx].content.isBlank()) {
                                    turns[idx].copy(content = "直连模型暂未返回回复：$safeMsg\n\n你可以稍后重试，或在「我的」检查直连配置。")
                                } else {
                                    turns[idx].copy(content = "${turns[idx].content}\n\n（回复中断：$safeMsg）")
                                }
                            }
                        }
                        .collect { ev ->
                            when (ev) {
                                is DirectLlmEvent.Delta -> {
                                    if (ev.text.isNotEmpty()) {
                                        sb.append(ev.text)
                                        streamingStage = null
                                        val idx = turns.indexOfFirst { it.id == aiId }
                                        if (idx >= 0) turns[idx] = turns[idx].copy(content = sb.toString())
                                    }
                                }

                                is DirectLlmEvent.Done -> {
                                    val finalReply = if (sb.isEmpty() && ev.fullText.isNotEmpty()) {
                                        val idx = turns.indexOfFirst { it.id == aiId }
                                        if (idx >= 0) turns[idx] = turns[idx].copy(content = ev.fullText)
                                        ev.fullText
                                    } else {
                                        sb.toString()
                                    }
                                    streamingStage = null
                                    triggerAsyncMemoryExtract(
                                        config = config,
                                        userMessage = displayUserText,
                                        assistantReply = finalReply,
                                    )
                                }

                                is DirectLlmEvent.Error -> {
                                    val safeMsg = DirectLlmClient.sanitizeErrorText(ev.message, config.directApiKey)
                                    val unsupportedVision = sentWithImage &&
                                        DirectLlmClient.isUnsupportedImageError(ev.code, safeMsg)
                                    haptics.warning()
                                    if (unsupportedVision) {
                                        val guideToast = "当前模型不支持图片输入，请在「识题核对」框编辑文字后发送"
                                        toast.show(guideToast, ToastTone.Error)
                                        if (draftSnapshot != null) {
                                            pendingPhotoDraft = draftSnapshot.copy(
                                                visionFallbackNotice = "当前模型（${config.directModel}）暂不支持图片输入。请直接核对或粘贴题干到下方文本框，点击「确认题干并发问」改用纯文本解答。",
                                                forceTextOnly = true,
                                            )
                                        }
                                        val idx = turns.indexOfFirst { it.id == aiId }
                                        if (idx >= 0) {
                                            turns[idx] = turns[idx].copy(
                                                content = "当前直连模型 **${config.directModel}** 暂不支持直接读图。\n\n" +
                                                    "已为你保留刚才的「识题核对」卡片：请直接在文本框中核对、补充或粘贴题干，点击 **「确认题干并发问」** 即可改为纯文本解答；也可前往「我的」切换支持视觉的模型（如 `gpt-4o-mini`、`qwen-vl-max`）。",
                                            )
                                        }
                                    } else {
                                        toast.show(safeMsg, ToastTone.Error)
                                        val idx = turns.indexOfFirst { it.id == aiId }
                                        if (idx >= 0) {
                                            turns[idx] = if (turns[idx].content.isBlank()) {
                                                turns[idx].copy(content = "直连模型暂未返回回复：$safeMsg\n\n你可以稍后重试，或在「我的」检查直连配置。")
                                            } else {
                                                turns[idx].copy(content = "${turns[idx].content}\n\n（回复中断：$safeMsg）")
                                            }
                                        }
                                    }
                                    streamingStage = null
                                }
                            }
                        }
                } else {
                    val resolvedSessionId = if (config.useRealBackend) {
                        val sessionsRes = repository.listChatSessions()
                        (sessionsRes as? DataResult.Success)?.data?.firstOrNull()?.id
                            ?: MockStudentFixtures.SESSION_MATH_ID
                    } else {
                        "sess-standalone-qa"
                    }
                    repository.streamChatMessage(
                        sessionId = resolvedSessionId,
                        input = SendMessageInput(content = promptForModel),
                    ).collect { ev ->
                        when (ev) {
                            is ChatStreamEvent.Stage -> streamingStage = ev.stage.detail
                            is ChatStreamEvent.Delta -> {
                                sb.append(ev.text)
                                val idx = turns.indexOfFirst { it.id == aiId }
                                if (idx >= 0) turns[idx] = turns[idx].copy(content = sb.toString())
                            }

                            is ChatStreamEvent.Done -> {
                                streamingStage = null
                                triggerAsyncMemoryExtract(
                                    config = config,
                                    userMessage = displayUserText,
                                    assistantReply = sb.toString(),
                                )
                            }

                            is ChatStreamEvent.Error -> {
                                haptics.warning()
                                toast.show(ev.detail, ToastTone.Error)
                                val idx = turns.indexOfFirst { it.id == aiId }
                                if (idx >= 0 && turns[idx].content.isBlank()) {
                                    turns[idx] = turns[idx].copy(content = "回复中断：${ev.detail}")
                                }
                                streamingStage = null
                            }

                            else -> Unit
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                val idx = turns.indexOfFirst { it.id == aiId }
                if (idx >= 0 && turns[idx].content.isBlank()) {
                    turns[idx] = turns[idx].copy(content = "暂时无法连接解答服务，请检查网络或稍后重试。")
                }
            } finally {
                streamingStage = null
                isStreaming = false
                activeStreamJob = null
                persistTurnsSnapshot()
            }
        }
    }

    val lastTurnLength = turns.lastOrNull()?.content?.length ?: 0
    LaunchedEffect(turns.size, lastTurnLength, streamingStage) {
        if (turns.isNotEmpty() && shouldStickToBottom && !isUserDragging) {
            val targetIndex = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
            if (isStreaming) {
                listState.scrollToItem(targetIndex)
            } else {
                listState.animateScrollToItem(targetIndex)
            }
        }
    }

    LaunchedEffect(initialPrompt, autoSendInitialPrompt) {
        if (autoSendInitialPrompt && !initialPrompt.isNullOrBlank()) {
            if (lastHandledAutoPrompt != initialPrompt) {
                lastHandledAutoPrompt = initialPrompt
                sendQuestion(initialPrompt)
            }
        }
    }

    LaunchedEffect(hardware.voiceResultText) {
        hardware.voiceResultText?.let { spoken ->
            val currentDraft = pendingPhotoDraft
            if (currentDraft != null) {
                val merged = if (currentDraft.editedStem.isBlank()) spoken else "${currentDraft.editedStem} $spoken"
                pendingPhotoDraft = currentDraft.copy(editedStem = merged)
            } else {
                inputText = if (inputText.isBlank()) spoken else "$inputText $spoken"
            }
            hardware.onConsumeVoiceResult()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0),
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "返回",
                                tint = colors.textPrimary,
                            )
                        }
                        Text(
                            text = "AI 拍题答疑",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = {
                                haptics.tap()
                                stopCurrentStreaming()
                                photoPrepJob?.cancel()
                                isPreparingPhoto = false
                                pendingPhotoDraft = null
                                turns.clear()
                                savedTurnsJson = ""
                                toast.show("已开启新对话", ToastTone.Info)
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddComment,
                                contentDescription = "新对话",
                                tint = colors.primary,
                            )
                        }
                    }
                    HairlineDivider()
                }
            },
            bottomBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.canvas.copy(alpha = 0.94f))
                        .navigationBarsPadding()
                        .imePadding(),
                ) {
                    HairlineDivider()
                    HelpLevelSelectorBar(
                        selected = selectedHelpLevel,
                        onSelected = { selectedHelpLevelName = it.name },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                    QaInputCapsuleBar(
                        text = inputText,
                        placeholder = "拍道题，或直接输入你的问题…",
                        activeSkill = null,
                        onTextChange = { inputText = it },
                        onToggleQuick = {},
                        onClearSkill = {},
                        onVoiceClick = hardware.onRequestVoiceInput,
                        onCameraClick = ::openPhotoPicker,
                        onSend = {
                            val pending = inputText
                            inputText = ""
                            haptics.tap()
                            sendQuestion(pending)
                        },
                        isStreaming = isStreaming,
                        onStop = ::stopCurrentStreaming,
                        showQuickAction = false,
                    )
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .clipToBounds(),
            ) {
                val hasActivePhotoPanel = isPreparingPhoto || pendingPhotoDraft != null

                if (turns.isEmpty() && !hasActivePhotoPanel) {
                    Box(modifier = Modifier.weight(1f)) {
                        StandalonePhotoQaEmptyGuide(
                            onTakePhoto = ::openPhotoPicker,
                            onQuickAsk = { sample ->
                                haptics.tap()
                                sendQuestion(sample)
                            },
                        )
                    }
                } else if (turns.isEmpty() && hasActivePhotoPanel) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (isPreparingPhoto) {
                            MindNookShimmerCard(label = photoPrepHint)
                        }
                        pendingPhotoDraft?.let { draft ->
                            PhotoReviewCard(
                                draft = draft,
                                isStreaming = isStreaming,
                                onStemChange = { updated ->
                                    pendingPhotoDraft = draft.copy(editedStem = updated)
                                },
                                onConfirmStemAndAsk = {
                                    haptics.confirm()
                                    sendQuestion(
                                        raw = draft.editedStem,
                                        attachedDraft = draft,
                                        imageOnly = false,
                                    )
                                },
                                onSendImageOnly = {
                                    haptics.tap()
                                    sendQuestion(
                                        raw = "",
                                        attachedDraft = draft,
                                        imageOnly = true,
                                    )
                                },
                                onRetakePhoto = ::openPhotoPicker,
                                onDismiss = {
                                    haptics.tap()
                                    pendingPhotoDraft = null
                                },
                            )
                        }
                        Text(
                            text = "可先核对题干里的上下标、分式与负号，确认无误后再发起解答。",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clipToBounds(),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        itemsIndexed(turns, key = { _, item -> item.id }) { index, turn ->
                            if (turn.isUser) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    turn.imageLabel?.let { imgLabel ->
                                        Surface(
                                            color = colors.subtle,
                                            shape = MindNookRadius.ChipShape,
                                            border = BorderStroke(1.dp, colors.border),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Image,
                                                    contentDescription = null,
                                                    tint = colors.primary,
                                                    modifier = Modifier.size(13.dp),
                                                )
                                                Text(
                                                    text = "拍题图片 · $imgLabel",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.textSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                    QaUserBubble(content = turn.content)
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    if (turn.content.isNotBlank()) {
                                        RichLearningText(markdown = turn.content, textColor = colors.textBody)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End,
                                        ) {
                                            Surface(
                                                color = colors.card,
                                                shape = MindNookRadius.ControlShape,
                                                border = BorderStroke(1.dp, colors.border),
                                                modifier = Modifier
                                                    .clip(MindNookRadius.ControlShape)
                                                    .mnPressScale { pendingSaveTurn = turn },
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.BookmarkAdd,
                                                        contentDescription = null,
                                                        tint = colors.primary,
                                                        modifier = Modifier.size(14.dp),
                                                    )
                                                    Text(
                                                        text = "收入笔记本",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = colors.primary,
                                                    )
                                                    Icon(
                                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                                        contentDescription = null,
                                                        tint = colors.primary,
                                                        modifier = Modifier.size(14.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (index < turns.lastIndex) {
                                        Spacer(Modifier.height(6.dp))
                                        HairlineDivider()
                                    }
                                }
                            }
                        }

                        streamingStage?.let { stage ->
                            item(key = "streaming_stage") {
                                Text(text = stage, style = MaterialTheme.typography.bodySmall, color = colors.primary)
                            }
                        }

                        item(key = PHOTO_QA_BOTTOM_ANCHOR_KEY) {
                            Spacer(Modifier.height(1.dp))
                        }
                    }

                    AnimatedVisibility(
                        visible = hasActivePhotoPanel,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        ) {
                            if (isPreparingPhoto) {
                                MindNookShimmerCard(label = photoPrepHint)
                            }
                            pendingPhotoDraft?.let { draft ->
                                PhotoReviewCard(
                                    draft = draft,
                                    isStreaming = isStreaming,
                                    onStemChange = { updated ->
                                        pendingPhotoDraft = draft.copy(editedStem = updated)
                                    },
                                    onConfirmStemAndAsk = {
                                        haptics.confirm()
                                        sendQuestion(
                                            raw = draft.editedStem,
                                            attachedDraft = draft,
                                            imageOnly = false,
                                        )
                                    },
                                    onSendImageOnly = {
                                        haptics.tap()
                                        sendQuestion(
                                            raw = "",
                                            attachedDraft = draft,
                                            imageOnly = true,
                                        )
                                    },
                                    onRetakePhoto = ::openPhotoPicker,
                                    onDismiss = {
                                        haptics.tap()
                                        pendingPhotoDraft = null
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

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

    pendingSaveTurn?.let { turn ->
        PickNotebookForReplySheet(
            notebooks = profile.subjectSpaces,
            onPick = { nb ->
                haptics.confirm()
                val title = turn.content
                    .lineSequence()
                    .map { it.trim().trimStart('#', '*', '-', ' ') }
                    .firstOrNull { it.isNotBlank() }
                    ?.take(22)
                    ?: "拍题答疑总结"
                LocalLearningPrefs.saveNoteToNotebook(
                    notebookId = nb.id,
                    title = title,
                    content = turn.content,
                    sourceSummary = "来自 AI 拍题答疑",
                )
                pendingSaveTurn = null
                toast.show("已收入「${nb.name}」笔记", ToastTone.Success)
            },
            onDismiss = { pendingSaveTurn = null },
        )
    }
}

/**
 * 书院纸墨风「识题核对」卡片：
 * - 展示已压缩图片缩略图、文件名、压缩体积与当前模式标签；
 * - 提供多行可编辑题干输入框，标注「识别如有误字或符号偏差，可直接改完再问」；
 * - 主按钮「确认题干并发问」+ 轻按钮「仅直接发图」；
 * - 若直连模型返回不支持图片，内联提示引导用户直接用核对框改发纯文本。
 */
@Composable
private fun PhotoReviewCard(
    draft: PhotoReviewDraft,
    isStreaming: Boolean,
    onStemChange: (String) -> Unit,
    onConfirmStemAndAsk: () -> Unit,
    onSendImageOnly: () -> Unit,
    onRetakePhoto: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    val cardBorderColor = if (draft.visionFallbackNotice != null) {
        colors.amber.copy(alpha = 0.52f)
    } else {
        colors.border
    }

    Surface(
        color = colors.card,
        shape = MindNookRadius.CardShape,
        border = BorderStroke(1.dp, cardBorderColor),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 顶行：标题 + 模式标签 + 重拍 / 关闭
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(colors.primarySoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EditNote,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Text(
                    text = "识题核对",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
                Surface(
                    color = if (draft.forceTextOnly) colors.amberSoft else colors.primarySoft,
                    shape = MindNookRadius.ChipShape,
                ) {
                    Text(
                        text = if (draft.forceTextOnly) "纯文本降级" else draft.modeBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (draft.forceTextOnly) colors.amberInk else colors.primary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = onRetakePhoto,
                    enabled = !isStreaming,
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "重新拍题或换图",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    enabled = !isStreaming,
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "移除图片",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            // 缩略图 + 文件名与压缩状态
            Surface(
                color = colors.subtle,
                shape = MindNookRadius.ControlShape,
                border = BorderStroke(1.dp, colors.rule),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(MindNookRadius.ControlShape)
                            .background(colors.card),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (draft.thumbnail != null) {
                            Image(
                                bitmap = draft.thumbnail,
                                contentDescription = "已选拍题图片缩略图",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Image,
                                contentDescription = null,
                                tint = colors.textSecondary,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = draft.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = draft.statusLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (draft.isLowConfidence) colors.amberInk else colors.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // 模型不支持图片时的中文降级引导条
            draft.visionFallbackNotice?.let { notice ->
                Surface(
                    color = colors.amberSoft,
                    shape = MindNookRadius.ControlShape,
                    border = BorderStroke(1.dp, colors.amber.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = colors.amberInk,
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .size(16.dp),
                        )
                        Text(
                            text = notice,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.amberInk,
                        )
                    }
                }
            }

            // 多行可编辑题干文本框
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "识别如有误字或符号偏差，可直接改完再问",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                )
                Surface(
                    color = colors.canvas,
                    shape = MindNookRadius.ControlShape,
                    border = BorderStroke(1.dp, colors.controlBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 78.dp, max = 148.dp)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        if (draft.editedStem.isEmpty()) {
                            Text(
                                text = if (draft.forceTextOnly) {
                                    "请在此输入或粘贴题干内容，然后点击「确认题干并发问」…"
                                } else {
                                    "可在此核对、粘贴或补充题干与关键条件（留空也可直接发图）…"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                            )
                        }
                        BasicTextField(
                            value = draft.editedStem,
                            onValueChange = onStemChange,
                            singleLine = false,
                            minLines = 3,
                            maxLines = 6,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                            cursorBrush = SolidColor(colors.primary),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // 底部双操作：确认题干并发问（主）+ 仅直接发图（轻）
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onConfirmStemAndAsk,
                    enabled = !isStreaming && draft.editedStem.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                    shape = MindNookRadius.ControlShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = if (draft.forceTextOnly) {
                            Icons.AutoMirrored.Rounded.Send
                        } else {
                            Icons.Rounded.CheckCircle
                        },
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "确认题干并发问",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (!draft.forceTextOnly) {
                    OutlinedButton(
                        onClick = onSendImageOnly,
                        enabled = !isStreaming,
                        shape = MindNookRadius.ControlShape,
                        border = BorderStroke(1.dp, colors.controlBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = colors.textPrimary,
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = "仅直接发图",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StandalonePhotoQaEmptyGuide(
    onTakePhoto: () -> Unit,
    onQuickAsk: (String) -> Unit,
) {
    val colors = MindNookTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(colors.primarySoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.CameraAlt,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(30.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "遇到不会的题？拍下来问我",
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "拍完先核对修正题干，或直连视觉模型直接识图，解答可按需收入笔记本",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(22.dp))
        Button(
            onClick = onTakePhoto,
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.primary,
                contentColor = colors.onPrimary,
            ),
            shape = MindNookRadius.CardShape,
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
        ) {
            Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text("拍照 / 相册选图答疑", style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("洛必达何时失效？", "const 指针怎么分？").forEach { sample ->
                Surface(
                    color = colors.card,
                    shape = MindNookRadius.CardShape,
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier
                        .clip(MindNookRadius.CardShape)
                        .mnPressScale { onQuickAsk(sample) },
                ) {
                    Text(
                        text = sample,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickNotebookForReplySheet(
    notebooks: List<SubjectSpace>,
    onPick: (SubjectSpace) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MindNookTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = MindNookRadius.Sheet, topEnd = MindNookRadius.Sheet),
        containerColor = colors.card,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("收入哪本笔记本？", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
            Text("将作为一条笔记沉淀到所选笔记本的「学习 → 笔记」中", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
            Spacer(Modifier.height(2.dp))
            notebooks.forEach { nb ->
                Surface(
                    color = colors.canvas,
                    shape = MindNookRadius.CardShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MindNookRadius.CardShape)
                        .clickable { onPick(nb) },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(nb.name, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary, modifier = Modifier.weight(1f))
                        Text("收入", style = MaterialTheme.typography.labelLarge, color = colors.primary)
                    }
                }
            }
        }
    }
}

/** 安全拷贝相册 Uri 到应用缓存目录（限制最大读取体积防 OOM）。 */
private suspend fun copyUriToPhotoCache(context: Context, uri: Uri): File? = withContext(Dispatchers.IO) {
    runCatching {
        val dir = File(context.cacheDir, "uploads").apply { mkdirs() }
        val target = File(dir, "photo_qa_pick_${System.currentTimeMillis()}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output ->
                val buffer = ByteArray(16 * 1024)
                var copied = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    copied += read
                    if (copied > MAX_PICKED_STREAM_BYTES) {
                        target.delete()
                        return@withContext null
                    }
                    output.write(buffer, 0, read)
                }
            }
        } ?: return@withContext null
        target.takeIf { it.exists() && it.length() > 0L }
    }.getOrNull()
}

/** 按目标尺寸下采样解码轻量缩略图，避免加载原图导致 OOM。 */
private suspend fun decodeSafeThumbnail(file: File, targetPx: Int): ImageBitmap? = withContext(Dispatchers.IO) {
    try {
        if (!file.exists() || !file.isFile) return@withContext null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val sample = ImageCompressor.calculateInSampleSize(bounds.outWidth, bounds.outHeight, targetPx)
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeFile(file.absolutePath, decodeOpts)?.asImageBitmap()
    } catch (_: OutOfMemoryError) {
        null
    } catch (_: Throwable) {
        null
    }
}

/**
 * 将压缩后的 JPEG 文件安全编码为 `data:image/jpeg;base64,...`：
 * - 严格限制文件体积 <= [MAX_MULTIMODAL_IMAGE_BYTES] 防 OOM 与超大请求体；
 * - 任何读取或 OOM 异常均返回 `null`，由调用方优雅降级为纯文本提问；
 * - 返回值经过 [DirectLlmClient.sanitizeImageDataUrl] 安全前缀校验。
 */
private suspend fun encodeImageFileToDataUrl(file: File): String? = withContext(Dispatchers.IO) {
    try {
        if (!file.exists() || !file.isFile) return@withContext null
        val length = file.length()
        if (length <= 0L || length > MAX_MULTIMODAL_IMAGE_BYTES) return@withContext null
        val bytes = file.readBytes()
        if (bytes.isEmpty() || bytes.size.toLong() > MAX_MULTIMODAL_IMAGE_BYTES) return@withContext null
        val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
        DirectLlmClient.sanitizeImageDataUrl("data:image/jpeg;base64,$encoded")
    } catch (_: OutOfMemoryError) {
        null
    } catch (_: Throwable) {
        null
    }
}
