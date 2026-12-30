package cn.mindnook.mobile.ui.screens.notebook

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.data.repository.MindNookRepository
import cn.mindnook.mobile.data.source.LocalSourceCache
import cn.mindnook.mobile.data.source.LocalSourceEntry
import cn.mindnook.mobile.ui.components.LocalMindNookToast
import cn.mindnook.mobile.ui.components.MineralPill
import cn.mindnook.mobile.ui.components.ToastTone
import cn.mindnook.mobile.ui.components.mnPressScale
import cn.mindnook.mobile.ui.state.LocalLearningPrefs
import cn.mindnook.mobile.ui.state.NotebookSourceItem
import cn.mindnook.mobile.ui.state.SubjectSpace
import cn.mindnook.mobile.ui.theme.MindNookRadius
import cn.mindnook.mobile.ui.theme.MindNookTheme
import cn.mindnook.mobile.ui.theme.TABULAR_NUMBERS
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 笔记本工作台 · 页签 1「来源（Sources）」：
 * - 顶部等高双按钮：`上传 PDF`、`拍照入库`（新增内容直接归属本笔记本）；
 * - 列表每项左侧带 Checkbox，顶部显示「已勾选 X/Y 份作为 AI 参考范围」与「全选/取消全选」；
 * - 勾选状态实时持久化并同步给「对话」页签。
 */
@Composable
fun NotebookSourcesTab(
    notebook: SubjectSpace,
    sources: List<NotebookSourceItem>,
    isUploading: Boolean,
    onUploadPdf: () -> Unit,
    onCameraUpload: () -> Unit,
    modifier: Modifier = Modifier,
    repository: MindNookRepository? = null,
) {
    val colors = MindNookTheme.colors
    val checkedCount = sources.count { it.checked }
    val allChecked = sources.isNotEmpty() && checkedCount == sources.size
    val qualityStateMap by SourceQualitySessionStore.stateByNotebook.collectAsState()
    val pendingQualityCount = SourceQualitySessionStore.pendingIssueCount(
        notebookId = notebook.id,
        sources = sources,
        mapSnapshot = qualityStateMap,
    )
    var showQualitySheet by remember(notebook.id) { mutableStateOf(false) }

    val context = LocalContext.current
    val toast = LocalMindNookToast.current
    val scope = rememberCoroutineScope()
    val cache = remember(repository, context) {
        repository?.localSourceCache ?: LocalSourceCache.create(context)
    }
    var local by remember(cache, notebook.id) { mutableStateOf(emptyList<LocalSourceEntry>()) }
    var busy by remember(cache, notebook.id) { mutableStateOf(false) }
    var revision by remember(cache, notebook.id) { mutableStateOf(0) }
    LaunchedEffect(cache, notebook.id, revision) {
        try {
            local = cache.listSources(notebook.id)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            toast.show("无法读取本地资料", tone = ToastTone.Error)
        }
    }

    fun updateCache(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                action()
                revision++
            } catch (e: CancellationException) {
                throw e
            } catch (_: SourceTooLarge) {
                toast.show("文件超过 10 MB，请选择较小的文件", tone = ToastTone.Error)
            } catch (_: Exception) {
                toast.show("本地资料操作失败，请检查文件和存储空间", tone = ToastTone.Error)
            } finally {
                busy = false
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) updateCache {
            val result = withContext(Dispatchers.IO) {
                val resolver = context.contentResolver
                val mime = resolver.getType(uri).orEmpty()
                val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "本地资料"
                cache.saveOrReuse(resolver.readBoundedSource(uri), name, mime, subjectId = notebook.id)
            }
            when {
                result.isReused -> toast.show("检测到相同文件，已复用本地缓存", tone = ToastTone.Info)
                result.entry.cachedTextPath == null ->
                    toast.show("已原样缓存源文件，可配合后端/OCR 解析", tone = ToastTone.Info)
                else -> toast.show("已缓存源文件和可检索正文", tone = ToastTone.Success)
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 顶部等高双按钮卡片
        item {
            Surface(
                color = colors.card,
                shape = MindNookRadius.CardShape,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "添加来源到「${notebook.name}」",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = onUploadPdf,
                            enabled = !isUploading,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primary,
                                contentColor = colors.onPrimary,
                            ),
                            shape = MindNookRadius.ControlShape,
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                        ) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.size(6.dp))
                            Text(
                                text = if (isUploading) "正在上传…" else "上传 PDF",
                                maxLines = 1,
                                softWrap = false,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                        Button(
                            onClick = onCameraUpload,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primarySoft,
                                contentColor = colors.primary,
                            ),
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp),
                            shape = MindNookRadius.ControlShape,
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.size(6.dp))
                            Text(
                                text = "拍照入库",
                                maxLines = 1,
                                softWrap = false,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                    Button(
                        onClick = {
                            picker.launch(arrayOf("text/plain", "text/markdown", "application/pdf", "text/csv", "application/json"))
                        },
                        enabled = !busy,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.primarySoft, contentColor = colors.primary),
                        shape = MindNookRadius.ControlShape,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
                    ) {
                        Text(if (busy) "正在处理…" else "导入本地文件 · 最大 10 MB")
                    }
                }
            }
        }

        if (local.isNotEmpty()) {
            item {
                Text("本地缓存 · 仅保存在此设备", style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
            }
            items(local, key = { "local-${it.sha256}" }) { entry ->
                Surface(
                    color = colors.card,
                    shape = MindNookRadius.CardShape,
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(entry.originalName, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                            val status = if (entry.cachedTextPath == null) "仅原件" else "正文可检索"
                            Text("已缓存 · $status · ${Formatter.formatFileSize(context, entry.sizeBytes)}",
                                style = MaterialTheme.typography.bodySmall, color = colors.primary)
                            Text("SHA-256  ${entry.sha256.take(12)}…",
                                style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                        }
                        IconButton(
                            enabled = !busy,
                            modifier = Modifier.size(48.dp),
                            onClick = {
                                updateCache {
                                    cache.deleteSource(entry.sha256, notebook.id)
                                    toast.show("已从本笔记本移除本地缓存", tone = ToastTone.Info)
                                }
                            },
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = "移除${entry.originalName}", tint = colors.textSecondary)
                        }
                    }
                }
            }
        }

        // 勾选范围统计 + 资料自检徽章 + 全选/取消快捷栏
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "已勾选 $checkedCount/${sources.size} 份参考",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFeatureSettings = TABULAR_NUMBERS,
                    ),
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SourceQualityBadgeButton(
                        pendingCount = pendingQualityCount,
                        onClick = { showQualitySheet = true },
                    )
                    if (sources.isNotEmpty()) {
                        Text(
                            text = if (allChecked) "取消全选" else "全选",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.primary,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier
                                .clip(MindNookRadius.ChipShape)
                                .clickable { LocalLearningPrefs.setAllSourcesChecked(notebook.id, !allChecked) }
                                .heightIn(min = 44.dp)
                                .padding(horizontal = 8.dp, vertical = 12.dp),
                        )
                    }
                }
            }
        }

        if (sources.isEmpty() && local.isEmpty()) {
            item {
                Surface(
                    color = colors.card,
                    shape = MindNookRadius.CardShape,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "本笔记本还没有参考来源",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = "上传 PDF 教材、拍照拍笔记，或到「发现」页收入社区高赞资料，勾选后 AI 将严格基于这些来源作答。",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                }
            }
        } else {
            items(sources, key = { it.id }) { source ->
                SourceSelectableCard(
                    source = source,
                    onToggle = { LocalLearningPrefs.toggleSourceChecked(source.id) },
                )
            }
        }
    }

    if (showQualitySheet) {
        SourceQualitySheet(
            notebook = notebook,
            sources = sources,
            onDismiss = { showQualitySheet = false },
        )
    }
}

@Composable
private fun SourceSelectableCard(
    source: NotebookSourceItem,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    Surface(
        color = colors.card,
        shape = MindNookRadius.CardShape,
        border = BorderStroke(1.dp, colors.border),
        modifier = modifier
            .fillMaxWidth()
            .clip(MindNookRadius.CardShape)
            .mnPressScale(pressedScale = 0.98f, onClick = onToggle),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Checkbox(
                checked = source.checked,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(
                    checkedColor = colors.primary,
                    checkmarkColor = colors.onPrimary,
                    uncheckedColor = colors.textSecondary,
                ),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = source.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MineralPill(
                        text = source.typeLabel,
                        foreground = colors.primary,
                        background = colors.primarySoft,
                    )
                    Text(
                        text = "${source.pagesLabel} · p.${source.pageNumber}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                    )
                }
                Text(
                    text = source.excerpt,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private class SourceTooLarge : Exception()

private fun ContentResolver.readBoundedSource(uri: Uri): ByteArray {
    require(uri.scheme == ContentResolver.SCHEME_CONTENT)
    val limit = 10 * 1024 * 1024
    return checkNotNull(openInputStream(uri)).use { input ->
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val count = input.read(buffer, 0, minOf(buffer.size, limit - output.size() + 1))
            if (count < 0) break
            if (output.size() + count > limit) throw SourceTooLarge()
            output.write(buffer, 0, count)
        }
        output.toByteArray()
    }
}
