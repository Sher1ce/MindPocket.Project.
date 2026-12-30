package cn.mindnook.mobile.ui.screens.profile

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WifiFind
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.data.AppConfig
import cn.mindnook.mobile.data.ConnectionMode
import cn.mindnook.mobile.data.memory.LocalMemoryEngine
import cn.mindnook.mobile.data.memory.MemoryEntry
import cn.mindnook.mobile.data.memory.MemoryKind
import cn.mindnook.mobile.data.memory.MemoryScope
import cn.mindnook.mobile.data.memory.MemorySource
import cn.mindnook.mobile.data.memory.MemoryTier
import cn.mindnook.mobile.data.network.DataResult
import cn.mindnook.mobile.data.network.DirectLlmClient
import cn.mindnook.mobile.data.network.DirectLlmConfig
import cn.mindnook.mobile.data.repository.MindNookRepository
import cn.mindnook.mobile.ui.components.HairlineDivider
import cn.mindnook.mobile.ui.components.MineralPill
import cn.mindnook.mobile.ui.components.mindNookContentTransition
import cn.mindnook.mobile.ui.components.mnPressScale
import cn.mindnook.mobile.ui.components.rememberMindNookHaptics
import cn.mindnook.mobile.ui.state.SubjectSpace
import cn.mindnook.mobile.ui.theme.MindNookRadius
import cn.mindnook.mobile.ui.theme.MindNookTheme
import cn.mindnook.mobile.ui.theme.TABULAR_NUMBERS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class ConnectionProbeResult(
    val ok: Boolean,
    val isWarning: Boolean = false,
    val message: String,
)

private data class DirectLlmPreset(
    val label: String,
    val baseUrl: String,
    val defaultModel: String,
)

private val DIRECT_LLM_PRESETS = listOf(
    DirectLlmPreset(
        label = "OpenAI",
        baseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-4o-mini",
    ),
    DirectLlmPreset(
        label = "DeepSeek",
        baseUrl = "https://api.deepseek.com/v1",
        defaultModel = "deepseek-chat",
    ),
    DirectLlmPreset(
        label = "硅基流动",
        baseUrl = "https://api.siliconflow.cn/v1",
        defaultModel = "deepseek-ai/DeepSeek-V3",
    ),
)

/**
 * 「连接与模型设置」三模配置面板：
 * - 离线演示（[ConnectionMode.MOCK]）：开箱即用，内嵌可折叠的「演示场景调试」子区；
 * - 直连模型（[ConnectionMode.DIRECT_LLM]）：BYOK 快捷端点、Base URL / Model / API Key（脱敏提示 + 显隐 + 清除）、保存与连通性测试；
 * - MindNook 后端（[ConnectionMode.BACKEND]）：自建/线上后端地址、连通性测试与资料社区演示开关。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileDevSettingsCard(
    repository: MindNookRepository,
    onConfigOrScenarioChanged: () -> Unit,
    onReloadProfile: () -> Unit,
    initialExpandMockDebug: Boolean = false,
    onShowToast: ((String) -> Unit)? = null,
) {
    val colors = MindNookTheme.colors
    val scope = rememberCoroutineScope()
    val runtimeConfig by AppConfig.configFlow.collectAsState()

    // 直连模型（BYOK）输入状态：API Key 输入框默认留空，未编辑时仅展示脱敏提示，永不回显明文
    var directBaseUrlInput by remember(runtimeConfig.directBaseUrl) { mutableStateOf(runtimeConfig.directBaseUrl) }
    var directModelInput by remember(runtimeConfig.directModel) { mutableStateOf(runtimeConfig.directModel) }
    var directApiKeyInput by remember { mutableStateOf("") }
    var showApiKey by remember { mutableStateOf(false) }
    var isTestingDirect by remember { mutableStateOf(false) }
    var directProbeResult by remember { mutableStateOf<ConnectionProbeResult?>(null) }
    var directSaveNotice by remember { mutableStateOf<String?>(null) }

    // 后端模式状态
    var serverUrlInput by remember(runtimeConfig.baseUrl) { mutableStateOf(runtimeConfig.baseUrl) }
    var isTestingBackend by remember { mutableStateOf(false) }
    var backendProbeResult by remember { mutableStateOf<ConnectionProbeResult?>(null) }
    var backendSaveNotice by remember { mutableStateOf<String?>(null) }

    // 离线演示调试子区状态
    var showMockDebug by remember(initialExpandMockDebug) { mutableStateOf(initialExpandMockDebug) }
    var currentMockScenario by remember { mutableStateOf(AppConfig.mockScenario) }
    var mockVaultNotice by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. 三模切换分段胶囊
        ConnectionModeSegmentedCapsule(
            selectedMode = runtimeConfig.connectionMode,
            onSelectMode = { mode ->
                if (mode != runtimeConfig.connectionMode) {
                    repository.updateRuntimeConfig(connectionMode = mode)
                    directProbeResult = null
                    directSaveNotice = null
                    backendProbeResult = null
                    backendSaveNotice = null
                    onConfigOrScenarioChanged()
                    if (mode == ConnectionMode.BACKEND) {
                        onReloadProfile()
                    }
                }
            },
        )

        // 2. 分模式内容区（平滑过渡）
        AnimatedContent(
            targetState = runtimeConfig.connectionMode,
            transitionSpec = { mindNookContentTransition() },
            label = "connection_mode_content",
        ) { mode ->
            when (mode) {
                ConnectionMode.MOCK -> {
                    Surface(
                        color = colors.subtle,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "离线演示模式已启用",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.textPrimary,
                                )
                                Text(
                                    text = "无需网络或 API Key，全部笔记本、章节精讲、闪卡与模拟问答均可在本地直接体验。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                )
                            }

                            HairlineDivider()

                            // 演示记忆仓一键预装 / 清空（严格隔离在 ConnectionMode.MOCK）
                            MockDemoMemoryActionPanel(
                                repository = repository,
                                inlineStatusMessage = mockVaultNotice,
                                onFeedback = { msg ->
                                    mockVaultNotice = msg
                                    onShowToast?.invoke(msg)
                                },
                            )

                            HairlineDivider()

                            // 可折叠「演示场景调试」子区
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showMockDebug = !showMockDebug }
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "演示场景调试",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.textSecondary,
                                )
                                Icon(
                                    imageVector = if (showMockDebug) {
                                        Icons.Rounded.KeyboardArrowUp
                                    } else {
                                        Icons.Rounded.KeyboardArrowDown
                                    },
                                    contentDescription = if (showMockDebug) "收起演示场景调试" else "展开演示场景调试",
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }

                            AnimatedVisibility(visible = showMockDebug) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    AppConfig.MockScenario.entries.forEach { sc ->
                                        val active = currentMockScenario == sc
                                        Text(
                                            text = (if (active) "● " else "○ ") + sc.name,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (active) colors.primary else colors.textSecondary,
                                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable {
                                                    currentMockScenario = sc
                                                    AppConfig.mockScenario = sc
                                                    onConfigOrScenarioChanged()
                                                    onReloadProfile()
                                                }
                                                .padding(horizontal = 4.dp, vertical = 6.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                ConnectionMode.DIRECT_LLM -> {
                    Surface(
                        color = colors.subtle,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "常用端点快捷填充",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textSecondary,
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    val normalizedInput = directBaseUrlInput.trim().trimEnd('/')
                                    val presetDefaultModels = remember { DIRECT_LLM_PRESETS.map { it.defaultModel }.toSet() }
                                    DIRECT_LLM_PRESETS.forEach { preset ->
                                        val selected = normalizedInput.equals(preset.baseUrl, ignoreCase = true)
                                        MineralPill(
                                            text = preset.label,
                                            foreground = if (selected) colors.primary else colors.textPrimary,
                                            background = if (selected) colors.primarySoft else colors.card,
                                            onClick = {
                                                directBaseUrlInput = preset.baseUrl
                                                if (directModelInput.isBlank() || directModelInput.trim() in presetDefaultModels) {
                                                    directModelInput = preset.defaultModel
                                                }
                                                directProbeResult = null
                                                directSaveNotice = null
                                            },
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = directBaseUrlInput,
                                onValueChange = {
                                    directBaseUrlInput = it
                                    directProbeResult = null
                                    directSaveNotice = null
                                },
                                label = { Text("Base URL") },
                                placeholder = { Text(AppConfig.DEFAULT_DIRECT_BASE_URL) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )

                            OutlinedTextField(
                                value = directModelInput,
                                onValueChange = {
                                    directModelInput = it
                                    directProbeResult = null
                                    directSaveNotice = null
                                },
                                label = { Text("Model") },
                                placeholder = { Text(AppConfig.DEFAULT_DIRECT_MODEL) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )

                            val hasSavedKey = runtimeConfig.directApiKey.isNotBlank()
                            val maskedHint = runtimeConfig.maskedApiKey
                            OutlinedTextField(
                                value = directApiKeyInput,
                                onValueChange = {
                                    directApiKeyInput = it
                                    directProbeResult = null
                                    directSaveNotice = null
                                },
                                label = { Text("API Key") },
                                placeholder = {
                                    Text(
                                        text = if (hasSavedKey && maskedHint.isNotEmpty()) {
                                            "已保存：$maskedHint（留空保持不变）"
                                        } else {
                                            "请输入 sk-... API Key"
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                singleLine = true,
                                visualTransformation = if (showApiKey) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                trailingIcon = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(end = 4.dp),
                                    ) {
                                        if (directApiKeyInput.isNotEmpty() || hasSavedKey) {
                                            Text(
                                                text = "清除",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = colors.alert,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable {
                                                        directApiKeyInput = ""
                                                        showApiKey = false
                                                        repository.clearDirectApiKey()
                                                        directProbeResult = null
                                                        directSaveNotice = "已清除本机保存的 API Key"
                                                        onConfigOrScenarioChanged()
                                                    }
                                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                            )
                                        }
                                        IconButton(onClick = { showApiKey = !showApiKey }) {
                                            Icon(
                                                imageVector = if (showApiKey) {
                                                    Icons.Rounded.VisibilityOff
                                                } else {
                                                    Icons.Rounded.Visibility
                                                },
                                                contentDescription = if (showApiKey) "隐藏 API Key" else "显示 API Key",
                                                tint = colors.textSecondary,
                                                modifier = Modifier.size(19.dp),
                                            )
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )

                            // 保存配置 + 测试连接
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            isTestingDirect = true
                                            directProbeResult = null
                                            val effectiveKey = directApiKeyInput.trim().ifEmpty { runtimeConfig.directApiKey }
                                            val probeConfig = DirectLlmConfig(
                                                baseUrl = directBaseUrlInput.trim().ifEmpty { AppConfig.DEFAULT_DIRECT_BASE_URL },
                                                apiKey = effectiveKey,
                                                model = directModelInput.trim().ifEmpty { AppConfig.DEFAULT_DIRECT_MODEL },
                                            )
                                            val result = DirectLlmClient.default.testConnection(probeConfig)
                                            directProbeResult = result.fold(
                                                onSuccess = { msg ->
                                                    ConnectionProbeResult(
                                                        ok = true,
                                                        message = AppConfig.redactApiKey(msg, effectiveKey),
                                                    )
                                                },
                                                onFailure = { err ->
                                                    val raw = err.message ?: "连接测试失败，请检查 Base URL、模型名与 API Key"
                                                    ConnectionProbeResult(
                                                        ok = false,
                                                        message = AppConfig.redactApiKey(raw, effectiveKey),
                                                    )
                                                },
                                            )
                                            isTestingDirect = false
                                        }
                                    },
                                    enabled = !isTestingDirect,
                                    border = BorderStroke(1.dp, colors.border),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    if (isTestingDirect) {
                                        CircularProgressIndicator(
                                            color = colors.primary,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Spacer(Modifier.size(6.dp))
                                        Text("测试中…", style = MaterialTheme.typography.labelLarge, color = colors.primary)
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.WifiFind,
                                            contentDescription = null,
                                            tint = colors.primary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.size(5.dp))
                                        Text("测试连接", style = MaterialTheme.typography.labelLarge, color = colors.primary, maxLines = 1)
                                    }
                                }

                                Button(
                                    onClick = {
                                        val updated = repository.updateRuntimeConfig(
                                            connectionMode = ConnectionMode.DIRECT_LLM,
                                            directBaseUrl = directBaseUrlInput,
                                            directModel = directModelInput,
                                            directApiKey = directApiKeyInput.takeIf { it.isNotBlank() },
                                        )
                                        directBaseUrlInput = updated.directBaseUrl
                                        directModelInput = updated.directModel
                                        directApiKeyInput = ""
                                        showApiKey = false
                                        directSaveNotice = "已保存配置 · 模型：${updated.directModel}"
                                        onConfigOrScenarioChanged()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.primary,
                                        contentColor = colors.onPrimary,
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("保存配置", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                }
                            }

                            directProbeResult?.let { result ->
                                ProbeStatusBanner(result = result)
                            }

                            directSaveNotice?.let { note ->
                                Text(
                                    text = "✓ $note",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.growth,
                                )
                            }

                            // 本地安全提示
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "Key 仅保存在本机设备，直连请求不经过第三方服务器。",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary,
                                )
                            }
                        }
                    }
                }

                ConnectionMode.BACKEND -> {
                    Surface(
                        color = colors.subtle,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            OutlinedTextField(
                                value = serverUrlInput,
                                onValueChange = {
                                    serverUrlInput = it
                                    backendProbeResult = null
                                    backendSaveNotice = null
                                },
                                label = { Text("后端服务器地址（Base URL）") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MineralPill(
                                    text = "线上 mindnook.cn",
                                    foreground = colors.primary,
                                    background = colors.primarySoft,
                                    onClick = {
                                        serverUrlInput = AppConfig.RELEASE_BASE_URL
                                        backendProbeResult = null
                                    },
                                )
                                MineralPill(
                                    text = "局域网 HTTP",
                                    foreground = colors.textPrimary,
                                    background = colors.card,
                                    onClick = {
                                        serverUrlInput = AppConfig.DEBUG_LAN_BASE_URL
                                        backendProbeResult = null
                                    },
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            isTestingBackend = true
                                            backendProbeResult = null
                                            val res = repository.testServerConnection(serverUrlInput)
                                            val latest = repository.currentRuntimeConfig()
                                            serverUrlInput = latest.baseUrl
                                            backendProbeResult = when (res) {
                                                is DataResult.Success -> {
                                                    val auth = res.data
                                                    if (auth.authenticated) {
                                                        ConnectionProbeResult(
                                                            ok = true,
                                                            message = "连接成功 · 已登录账号 @${auth.user?.username ?: "user"}",
                                                        )
                                                    } else {
                                                        ConnectionProbeResult(
                                                            ok = true,
                                                            isWarning = true,
                                                            message = "连接成功 · 当前未登录，可前往账号登录页登录",
                                                        )
                                                    }
                                                }
                                                is DataResult.Error -> when (res.error.statusCode) {
                                                    401 -> ConnectionProbeResult(
                                                        ok = true,
                                                        isWarning = true,
                                                        message = "服务器可达 · 未登录 (401)",
                                                    )
                                                    in 1..599 -> ConnectionProbeResult(
                                                        ok = false,
                                                        message = "服务异常 (${res.error.statusCode})：${res.error.detail}",
                                                    )
                                                    else -> ConnectionProbeResult(
                                                        ok = false,
                                                        message = "无法连接 / 超时：${res.error.detail}",
                                                    )
                                                }
                                                else -> ConnectionProbeResult(
                                                    ok = false,
                                                    message = "未收到有效响应，请检查地址是否正确",
                                                )
                                            }
                                            isTestingBackend = false
                                        }
                                    },
                                    enabled = !isTestingBackend,
                                    border = BorderStroke(1.dp, colors.border),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    if (isTestingBackend) {
                                        CircularProgressIndicator(
                                            color = colors.primary,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Spacer(Modifier.size(6.dp))
                                        Text("探测中…", style = MaterialTheme.typography.labelLarge, color = colors.primary)
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.WifiFind,
                                            contentDescription = null,
                                            tint = colors.primary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.size(5.dp))
                                        Text("测试服务器连接", style = MaterialTheme.typography.labelLarge, color = colors.primary, maxLines = 1)
                                    }
                                }

                                Button(
                                    onClick = {
                                        val updated = repository.updateRuntimeConfig(
                                            connectionMode = ConnectionMode.BACKEND,
                                            baseUrl = serverUrlInput,
                                        )
                                        serverUrlInput = updated.baseUrl
                                        backendSaveNotice = "服务器地址已保存：${updated.baseUrl}"
                                        onConfigOrScenarioChanged()
                                        onReloadProfile()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.primary,
                                        contentColor = colors.onPrimary,
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    modifier = Modifier.weight(0.85f),
                                ) {
                                    Text("保存地址", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                }
                            }

                            backendProbeResult?.let { result ->
                                ProbeStatusBanner(result = result)
                            }

                            backendSaveNotice?.let { note ->
                                Text(
                                    text = "✓ $note",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.growth,
                                )
                            }

                            HairlineDivider()

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "资料社区使用本地演示数据",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.textPrimary,
                                    )
                                    Text(
                                        text = "开启后社区发现页继续展示本地精选示例资料",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary,
                                    )
                                }
                                Switch(
                                    checked = runtimeConfig.useMockCommunity,
                                    onCheckedChange = { useMock ->
                                        repository.updateRuntimeConfig(useMockCommunity = useMock)
                                        onConfigOrScenarioChanged()
                                    },
                                    colors = SwitchDefaults.colors(checkedTrackColor = colors.primary),
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(2.dp))
    }
}

@Composable
private fun ConnectionModeSegmentedCapsule(
    selectedMode: ConnectionMode,
    onSelectMode: (ConnectionMode) -> Unit,
) {
    val colors = MindNookTheme.colors
    val items = listOf(
        ConnectionMode.MOCK to "离线演示",
        ConnectionMode.DIRECT_LLM to "直连模型",
        ConnectionMode.BACKEND to "配套后端",
    )

    Surface(
        color = colors.subtle,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { (mode, label) ->
                val selected = mode == selectedMode
                val bgColor by animateColorAsState(
                    targetValue = if (selected) colors.card else Color.Transparent,
                    animationSpec = tween(durationMillis = 180),
                    label = "mode_segment_bg",
                )
                val textColor by animateColorAsState(
                    targetValue = if (selected) colors.primary else colors.textSecondary,
                    animationSpec = tween(durationMillis = 180),
                    label = "mode_segment_fg",
                )

                Surface(
                    color = bgColor,
                    shape = RoundedCornerShape(10.dp),
                    border = if (selected) BorderStroke(1.dp, colors.primary.copy(alpha = 0.28f)) else null,
                    shadowElevation = if (selected) 1.dp else 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .mnPressScale(pressedScale = 0.96f) { onSelectMode(mode) },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProbeStatusBanner(
    result: ConnectionProbeResult,
) {
    val colors = MindNookTheme.colors
    val bg = when {
        result.ok && !result.isWarning -> colors.growthSoft
        result.isWarning -> colors.amberSoft
        else -> colors.alertSoft
    }
    val fg = when {
        result.ok && !result.isWarning -> colors.growth
        result.isWarning -> colors.amber
        else -> colors.alert
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = result.message,
            style = MaterialTheme.typography.bodySmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
        )
    }
}

/**
 * 离线演示记忆仓操作工具：严格限定在 [ConnectionMode.MOCK] 命名空间内读写与清空，
 * 绝不触碰 [ConnectionMode.DIRECT_LLM] 或 [ConnectionMode.BACKEND] 数据仓。
 */
internal object MockDemoMemoryVault {
    const val ISOLATION_HINT = "仅影响离线演示数据，不会改动直连或后端账号记录。"

    /**
     * 向 [ConnectionMode.MOCK] 预装 4 条干净的高质量学习记忆：
     * 2 条偏好、1 条易错误区、1 条待复测薄弱点（幂等覆盖，不重复膨胀）。
     */
    fun seedDemoMemories(repository: MindNookRepository): Int {
        val now = System.currentTimeMillis()
        val samples = listOf(
            MemoryEntry(
                id = "mock_demo_pref_intuition",
                profileMode = ConnectionMode.MOCK,
                scope = MemoryScope.GLOBAL,
                subjectId = null,
                slotKey = "pref:explanation_style",
                tier = MemoryTier.CORE,
                kind = MemoryKind.PREFERENCE,
                content = "讲解新概念时更喜欢先看直觉类比与反例，再展开严谨公式推导。",
                source = MemorySource.USER_MANUAL,
                pinned = true,
                archived = false,
                createdAt = now - 3_600_000L,
                updatedAt = now - 3_600_000L,
            ),
            MemoryEntry(
                id = "mock_demo_pref_pace",
                profileMode = ConnectionMode.MOCK,
                scope = MemoryScope.GLOBAL,
                subjectId = null,
                slotKey = "pref:review_pace",
                tier = MemoryTier.CORE,
                kind = MemoryKind.PREFERENCE,
                content = "错题复盘偏好分步追问：先给最小提示让我自己想，不直接亮出完整答案。",
                source = MemorySource.CHAT,
                pinned = false,
                archived = false,
                createdAt = now - 2_400_000L,
                updatedAt = now - 2_400_000L,
            ),
            MemoryEntry(
                id = "mock_demo_misconception_lhopital",
                profileMode = ConnectionMode.MOCK,
                scope = MemoryScope.KNOWLEDGE_POINT,
                scopeId = "lhopital_conditions",
                subjectId = SubjectSpace.ID_MATH,
                slotKey = "misconception:lhopital_conditions",
                tier = MemoryTier.SUBJECT,
                kind = MemoryKind.MISCONCEPTION,
                content = "「洛必达法则」易错误区：求导后比值极限震荡不存在，不代表原极限不存在，应退回拆项或等价变形。",
                source = MemorySource.REVERSE_TEACHING,
                pinned = false,
                archived = false,
                createdAt = now - 1_200_000L,
                updatedAt = now - 1_200_000L,
            ),
            MemoryEntry(
                id = "mock_demo_weak_binary_search",
                profileMode = ConnectionMode.MOCK,
                scope = MemoryScope.KNOWLEDGE_POINT,
                scopeId = "binary_search_bounds",
                subjectId = SubjectSpace.ID_CPP,
                slotKey = LocalMemoryEngine.weakPointSlotKey("binary_search_bounds"),
                tier = MemoryTier.SUBJECT,
                kind = MemoryKind.WEAK_POINT,
                content = "「二分查找边界条件」薄弱点：左闭右开与左闭右闭混用时，容易在循环条件和 right 更新处漏掉边界元素。",
                source = MemorySource.DAILY_RETEST,
                pinned = false,
                archived = false,
                createdAt = now,
                updatedAt = now,
            ),
        )
        samples.forEach { entry ->
            repository.upsertLocalMemory(entry = entry)
        }
        return samples.size
    }

    /** 仅清空 [ConnectionMode.MOCK] 命名空间下的本地记忆。 */
    fun clearDemoMemories(repository: MindNookRepository) {
        repository.localMemoryEngine.clearProfile(ConnectionMode.MOCK)
    }
}

/**
 * 离线演示记忆仓快捷操作区（克制双按钮 + 明确隔离小字 + 清空前确认弹窗）：
 * 复用于「我的 -> 设置 -> 演示模式」下方与「连接与模型 -> 离线演示」面板。
 */
@Composable
internal fun MockDemoMemoryActionPanel(
    repository: MindNookRepository,
    onFeedback: (String) -> Unit,
    modifier: Modifier = Modifier,
    inlineStatusMessage: String? = null,
) {
    val colors = MindNookTheme.colors
    val scope = rememberCoroutineScope()
    val haptics = rememberMindNookHaptics()
    val memoryVersion by repository.localMemoryEngine.version.collectAsState()

    var isBusy by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val mockMemoryCount by produceState(
        initialValue = 0,
        key1 = memoryVersion,
    ) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                repository.localMemoryEngine.list(profileMode = ConnectionMode.MOCK).size
            }.getOrDefault(0)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "演示记忆仓",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textSecondary,
            )
            Surface(
                color = colors.subtle,
                shape = MindNookRadius.ChipShape,
                border = BorderStroke(1.dp, colors.border),
            ) {
                Text(
                    text = "离线演示 · $mockMemoryCount 条",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = TABULAR_NUMBERS,
                    ),
                    color = colors.textSecondary,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = {
                    if (isBusy) return@OutlinedButton
                    isBusy = true
                    haptics.confirm()
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            runCatching { MockDemoMemoryVault.seedDemoMemories(repository) }
                        }
                        isBusy = false
                        result.fold(
                            onSuccess = { count ->
                                onFeedback("已预装 $count 条演示记忆（2 偏好 · 1 误区 · 1 薄弱点）")
                            },
                            onFailure = { err ->
                                onFeedback("预装失败：${err.message ?: "请稍后重试"}")
                            },
                        )
                    }
                },
                enabled = !isBusy,
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = colors.primarySoft,
                    contentColor = colors.primary,
                ),
                border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.28f)),
                shape = MindNookRadius.ControlShape,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.size(5.dp))
                Text(
                    text = "预装演示记忆",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            OutlinedButton(
                onClick = {
                    if (isBusy) return@OutlinedButton
                    haptics.selection()
                    showClearConfirm = true
                },
                enabled = !isBusy,
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = colors.card,
                    contentColor = colors.alertInk,
                ),
                border = BorderStroke(1.dp, colors.border),
                shape = MindNookRadius.ControlShape,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = colors.alertInk,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.size(5.dp))
                Text(
                    text = "清空演示记忆",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        inlineStatusMessage?.let { note ->
            Text(
                text = "✓ $note",
                style = MaterialTheme.typography.bodySmall,
                color = colors.growth,
            )
        }

        Text(
            text = MockDemoMemoryVault.ISOLATION_HINT,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary,
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = colors.card,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            shape = MindNookRadius.CardShape,
            title = {
                Text(
                    text = "清空演示记忆？",
                    style = MaterialTheme.typography.titleMedium,
                )
            },
            text = {
                Text(
                    text = "将仅清空离线演示模式下的本地学习记忆。${MockDemoMemoryVault.ISOLATION_HINT}",
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("取消", color = colors.textSecondary)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        isBusy = true
                        haptics.warning()
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                runCatching { MockDemoMemoryVault.clearDemoMemories(repository) }
                            }
                            isBusy = false
                            result.fold(
                                onSuccess = {
                                    onFeedback("已清空离线演示记忆，直连与后端记录未受影响")
                                },
                                onFailure = { err ->
                                    onFeedback("清空失败：${err.message ?: "请稍后重试"}")
                                },
                            )
                        }
                    },
                ) {
                    Text(
                        text = "确认清空",
                        color = colors.alertInk,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            },
        )
    }
}
