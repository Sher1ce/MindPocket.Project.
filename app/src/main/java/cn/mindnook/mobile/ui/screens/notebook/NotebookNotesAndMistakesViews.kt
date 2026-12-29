package cn.mindnook.mobile.ui.screens.notebook

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.ui.components.MindNookShimmerCard
import cn.mindnook.mobile.ui.components.MineralPill
import cn.mindnook.mobile.ui.components.RichLearningText
import cn.mindnook.mobile.ui.components.mnPressScale
import cn.mindnook.mobile.ui.components.mnStaggerEnter
import cn.mindnook.mobile.ui.state.LocalLearningPrefs
import cn.mindnook.mobile.ui.state.NotebookFlashcardItem
import cn.mindnook.mobile.ui.state.NotebookNoteItem
import cn.mindnook.mobile.ui.state.NotebookSourceItem
import cn.mindnook.mobile.ui.state.SubjectSpace
import cn.mindnook.mobile.ui.theme.MindNookTheme
import cn.mindnook.mobile.ui.theme.TABULAR_NUMBERS
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private enum class NoteArchiveFilter(val label: String) {
    ALL("全部"),
    ACTIVE("进行中"),
    ARCHIVED("已归档"),
}

/**
 * 轻量本地笔记归档状态存储（零外部依赖，独立持久化至 SharedPreferences，不侵入其他模块）。
 */
private object NoteArchiveStore {
    private const val PREFS_NAME = "mindnook_note_archive_prefs"
    private const val KEY_ARCHIVED_IDS = "archived_note_ids"

    private var initialized = false
    private val _archivedIds = MutableStateFlow<Set<String>>(emptySet())
    val archivedIds: StateFlow<Set<String>> = _archivedIds.asStateFlow()

    fun ensureLoaded(context: Context) {
        if (initialized) return
        initialized = true
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = sp.getStringSet(KEY_ARCHIVED_IDS, emptySet())?.toSet().orEmpty()
        _archivedIds.value = saved
    }

    fun toggleArchive(context: Context, noteId: String): Boolean {
        ensureLoaded(context)
        val current = _archivedIds.value
        val nowArchived = noteId !in current
        val next = if (nowArchived) current + noteId else current - noteId
        _archivedIds.value = next
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_ARCHIVED_IDS, next)
            .apply()
        return nowArchived
    }

    fun remove(context: Context, noteId: String) {
        ensureLoaded(context)
        if (noteId !in _archivedIds.value) return
        val next = _archivedIds.value - noteId
        _archivedIds.value = next
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_ARCHIVED_IDS, next)
            .apply()
    }
}

/**
 * 工作台「学习」页签 · 子视图 2「笔记」：
 * - 顶部极简「基于已选 X 份来源生成」轻工坊栏（生成考前闪卡 / 生成随堂自测）；
 * - 展示本笔记本已生成的「考点闪卡」入口卡（总数 + 已掌握进度条，点击进入翻转背诵）；
 * - 完善归档管理：轻量搜索框 + 状态筛选胶囊（全部 / 进行中 / 已归档，带 tabular-nums 计数）、
 *   单条快捷归档/恢复与无匹配空状态一键清空筛选。
 */
@Composable
fun NotebookNotesSubView(
    notebook: SubjectSpace,
    checkedSources: List<NotebookSourceItem>,
    flashcards: List<NotebookFlashcardItem>,
    notes: List<NotebookNoteItem>,
    onJumpToSources: () -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    LaunchedEffect(context) {
        NoteArchiveStore.ensureLoaded(context)
    }

    val archivedIds by NoteArchiveStore.archivedIds.collectAsState()
    var searchQuery by remember(notebook.id) { mutableStateOf("") }
    var activeFilter by remember(notebook.id) { mutableStateOf(NoteArchiveFilter.ALL) }

    var readingNote by remember { mutableStateOf<NotebookNoteItem?>(null) }
    var showFlashcardSheet by remember { mutableStateOf(false) }
    var activeQuizQuestions by remember { mutableStateOf<List<StudioQuizQuestion>?>(null) }
    var showNoSourcesDialog by remember { mutableStateOf(false) }
    var generatingLabel by remember { mutableStateOf<String?>(null) }

    val archivedCount = remember(notes, archivedIds) {
        notes.count { it.id in archivedIds }
    }
    val activeCount = notes.size - archivedCount
    val trimmedQuery = searchQuery.trim()
    val filteredNotes = remember(notes, archivedIds, activeFilter, trimmedQuery) {
        notes.filter { note ->
            val isArchived = note.id in archivedIds
            val matchesFilter = when (activeFilter) {
                NoteArchiveFilter.ALL -> true
                NoteArchiveFilter.ACTIVE -> !isArchived
                NoteArchiveFilter.ARCHIVED -> isArchived
            }
            val matchesQuery = trimmedQuery.isEmpty() ||
                note.title.contains(trimmedQuery, ignoreCase = true) ||
                note.content.contains(trimmedQuery, ignoreCase = true) ||
                note.sourceSummary.contains(trimmedQuery, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }
    val hasActiveFilters = trimmedQuery.isNotEmpty() || activeFilter != NoteArchiveFilter.ALL

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. 极简学习工坊栏：基于已选 X 份来源一键生成
        item {
            StudioQuickActionBar(
                checkedCount = checkedSources.size,
                onGenerateFlashcards = {
                    if (checkedSources.isEmpty()) {
                        showNoSourcesDialog = true
                    } else if (generatingLabel == null) {
                        scope.launch {
                            generatingLabel = "正在基于 ${checkedSources.size} 份来源提炼高频考点闪卡…"
                            delay(280L)
                            val generated = StudioContentGenerator.generateFlashcards(notebook, checkedSources)
                            LocalLearningPrefs.saveGeneratedFlashcards(notebook.id, generated)
                            generatingLabel = null
                            onShowToast("已基于 ${checkedSources.size} 份来源生成 ${generated.size} 张考点闪卡")
                            showFlashcardSheet = true
                        }
                    }
                },
                onGenerateQuiz = {
                    if (checkedSources.isEmpty()) {
                        showNoSourcesDialog = true
                    } else if (generatingLabel == null) {
                        scope.launch {
                            generatingLabel = "正在基于 ${checkedSources.size} 份来源组建 3 道随堂自测…"
                            delay(280L)
                            generatingLabel = null
                            activeQuizQuestions = StudioContentGenerator.generateSelfQuiz(notebook, checkedSources)
                        }
                    }
                },
            )
        }

        generatingLabel?.let { label ->
            item {
                MindNookShimmerCard(label = label)
            }
        }

        // 2. 已生成的「考点闪卡」入口卡
        if (flashcards.isNotEmpty()) {
            item {
                FlashcardEntryCard(
                    notebookId = notebook.id,
                    totalCount = flashcards.size,
                    masteredCount = flashcards.count { it.mastered },
                    onClick = { showFlashcardSheet = true },
                )
            }
        }

        // 3. 归档管理栏：轻量搜索框 + 状态筛选胶囊（全部 / 进行中 / 已归档）
        if (notes.isNotEmpty()) {
            item {
                NoteArchiveControlPanel(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    activeFilter = activeFilter,
                    onSelectFilter = { activeFilter = it },
                    totalCount = notes.size,
                    activeCount = activeCount,
                    archivedCount = archivedCount,
                )
            }
        }

        // 4. 我的笔记卡片列表（含空状态与无匹配一键清空）
        if (notes.isEmpty()) {
            item {
                Surface(
                    color = colors.card,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("还没有保存笔记", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Text(
                            text = "在「对话」页签点任意 AI 回复下方的「存入笔记」，即可沉淀到这里精读与归档管理。",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                }
            }
        } else if (filteredNotes.isEmpty()) {
            item {
                Surface(
                    color = colors.card,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = if (trimmedQuery.isNotEmpty()) {
                                "未找到包含「$trimmedQuery」的笔记"
                            } else if (activeFilter == NoteArchiveFilter.ARCHIVED) {
                                "还没有已归档笔记"
                            } else {
                                "当前筛选下暂无笔记"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = if (activeFilter == NoteArchiveFilter.ARCHIVED && trimmedQuery.isEmpty()) {
                                "点单条笔记右上角的归档图标，即可将学完的内容收纳至此。"
                            } else {
                                "试试更换关键词，或一键恢复查看全部笔记。"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                        if (hasActiveFilters) {
                            Surface(
                                color = colors.primarySoft,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .mnPressScale(pressedScale = 0.96f) {
                                        searchQuery = ""
                                        activeFilter = NoteArchiveFilter.ALL
                                    },
                            ) {
                                Text(
                                    text = "清空筛选",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.primary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                )
                            }
                        }
                    }
                }
            }
        } else {
            itemsIndexed(filteredNotes, key = { _, item -> item.id }) { index, note ->
                val isArchived = note.id in archivedIds
                Surface(
                    color = if (isArchived) colors.subtle else colors.card,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .mnStaggerEnter(index = index)
                        .clip(RoundedCornerShape(22.dp))
                        .mnPressScale { readingNote = note },
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = note.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isArchived) colors.textSecondary else colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (isArchived) {
                                    MineralPill(
                                        text = "已归档",
                                        foreground = colors.textSecondary,
                                        background = colors.card,
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        val nowArchived = NoteArchiveStore.toggleArchive(context, note.id)
                                        onShowToast(if (nowArchived) "已归档该条笔记" else "已恢复至进行中")
                                    },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(
                                        imageVector = if (isArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                                        contentDescription = if (isArchived) "恢复笔记" else "归档笔记",
                                        tint = if (isArchived) colors.primary else colors.textSecondary,
                                        modifier = Modifier.size(17.dp),
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString("${note.title}\n\n${note.content}"))
                                        onShowToast("已复制笔记内容")
                                    },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "复制笔记", tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = {
                                        NoteArchiveStore.remove(context, note.id)
                                        LocalLearningPrefs.deleteNote(note.id)
                                        onShowToast("已删除该条笔记")
                                    },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "删除笔记", tint = colors.textSecondary, modifier = Modifier.size(17.dp))
                                }
                            }
                        }
                        Text(
                            text = note.content,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isArchived) colors.textSecondary else colors.textBody,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${note.sourceSummary} · ${note.createdAtLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = if (isArchived) "点开精读 / 恢复" else "点开精读",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.primary,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNoSourcesDialog) {
        AlertDialog(
            onDismissRequest = { showNoSourcesDialog = false },
            containerColor = colors.card,
            title = { Text("请先勾选参考来源", color = colors.textPrimary) },
            text = {
                Text(
                    text = "请先在「来源」页勾选至少 1 份资料，工坊将严格基于已勾选内容为你生成考点闪卡与随堂自测。",
                    color = colors.textBody,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showNoSourcesDialog = false
                        onJumpToSources()
                    },
                ) {
                    Text("去「来源」页勾选", color = colors.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNoSourcesDialog = false }) {
                    Text("稍后再说", color = colors.textSecondary)
                }
            },
        )
    }

    if (showFlashcardSheet && flashcards.isNotEmpty()) {
        FlashcardDeckSheet(
            notebookTitle = notebook.name,
            cards = flashcards,
            onDismiss = { showFlashcardSheet = false },
        )
    }

    activeQuizQuestions?.let { questions ->
        StudioSelfQuizSheet(
            notebook = notebook,
            questions = questions,
            onAddedToMistakes = onShowToast,
            onDismiss = { activeQuizQuestions = null },
        )
    }

    readingNote?.let { note ->
        val isArchived = note.id in archivedIds
        NoteDetailBottomSheet(
            note = note,
            isArchived = isArchived,
            onToggleArchive = {
                val nowArchived = NoteArchiveStore.toggleArchive(context, note.id)
                onShowToast(if (nowArchived) "已归档该条笔记" else "已恢复至进行中")
            },
            onCopy = {
                clipboard.setText(AnnotatedString("${note.title}\n\n${note.content}"))
                onShowToast("已复制笔记内容")
            },
            onDelete = {
                NoteArchiveStore.remove(context, note.id)
                LocalLearningPrefs.deleteNote(note.id)
                readingNote = null
                onShowToast("已删除该条笔记")
            },
            onDismiss = { readingNote = null },
        )
    }
}

@Composable
private fun NoteArchiveControlPanel(
    query: String,
    onQueryChange: (String) -> Unit,
    activeFilter: NoteArchiveFilter,
    onSelectFilter: (NoteArchiveFilter) -> Unit,
    totalCount: Int,
    activeCount: Int,
    archivedCount: Int,
) {
    val colors = MindNookTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 轻量搜索框
        Surface(
            color = colors.card,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, colors.border),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "搜索笔记",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(18.dp),
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = "搜索笔记标题、内容或来源…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                        cursorBrush = SolidColor(colors.primary),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (query.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(colors.subtle)
                            .mnPressScale(pressedScale = 0.92f) { onQueryChange("") },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "清空搜索",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }

        // 状态筛选胶囊：全部 / 进行中 / 已归档（tabular-nums 计数）
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val items = listOf(
                NoteArchiveFilter.ALL to totalCount,
                NoteArchiveFilter.ACTIVE to activeCount,
                NoteArchiveFilter.ARCHIVED to archivedCount,
            )
            items.forEach { (filter, count) ->
                val selected = activeFilter == filter
                Surface(
                    color = if (selected) colors.primarySoft else colors.card,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (selected) colors.primary.copy(alpha = 0.45f) else colors.border,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .mnPressScale(pressedScale = 0.96f) { onSelectFilter(filter) },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = filter.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) colors.primary else colors.textSecondary,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = count.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = TABULAR_NUMBERS,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = if (selected) colors.primary else colors.textSecondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioQuickActionBar(
    checkedCount: Int,
    onGenerateFlashcards: () -> Unit,
    onGenerateQuiz: () -> Unit,
) {
    val colors = MindNookTheme.colors
    Surface(
        color = colors.card,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = colors.primary, modifier = Modifier.size(15.dp))
                Text(
                    text = "基于已选 $checkedCount 份来源生成",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFeatureSettings = TABULAR_NUMBERS,
                    ),
                    color = colors.textPrimary,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    color = colors.primarySoft,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .mnPressScale(onClick = onGenerateFlashcards),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(Icons.Rounded.Style, contentDescription = null, tint = colors.primary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("生成考前闪卡", style = MaterialTheme.typography.labelLarge, color = colors.primary, maxLines = 1)
                    }
                }
                Surface(
                    color = colors.growthSoft,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .mnPressScale(onClick = onGenerateQuiz),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(Icons.Rounded.Quiz, contentDescription = null, tint = colors.growth, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("生成随堂自测", style = MaterialTheme.typography.labelLarge, color = colors.growth, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun FlashcardEntryCard(
    notebookId: String,
    totalCount: Int,
    masteredCount: Int,
    onClick: () -> Unit,
) {
    val colors = MindNookTheme.colors
    val (accentFg, accentBg) = colors.subjectAccent(notebookId)
    val fraction = if (totalCount == 0) 0f else (masteredCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)

    Surface(
        color = colors.card,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .mnPressScale(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(accentBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Style, contentDescription = null, tint = accentFg, modifier = Modifier.size(19.dp))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("考点闪卡", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Text(
                            text = "已掌握 $masteredCount / $totalCount 张 · 点击翻转背诵",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFeatureSettings = TABULAR_NUMBERS,
                            ),
                            color = colors.textSecondary,
                        )
                    }
                }
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = accentFg, modifier = Modifier.size(20.dp))
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(colors.subtle),
            ) {
                if (fraction > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(4.dp))
                            .background(colors.growth),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoteDetailBottomSheet(
    note: NotebookNoteItem,
    isArchived: Boolean,
    onToggleArchive: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MindNookTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = colors.card,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = note.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                if (isArchived) {
                    MineralPill(
                        text = "已归档",
                        foreground = colors.textSecondary,
                        background = colors.subtle,
                    )
                }
            }
            Text(text = "${note.sourceSummary} · ${note.createdAtLabel}", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
            Surface(color = colors.canvas, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    RichLearningText(markdown = note.content, textColor = colors.textBody)
                }
            }
            Spacer(Modifier.height(2.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton(onClick = onDelete) { Text("删除", color = colors.alert) }
                    TextButton(onClick = onToggleArchive) {
                        Text(
                            text = if (isArchived) "恢复进行中" else "归档",
                            color = colors.primary,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onCopy) { Text("复制全文", color = colors.primary) }
                    TextButton(onClick = onDismiss) { Text("关闭", color = colors.textSecondary) }
                }
            }
        }
    }
}
