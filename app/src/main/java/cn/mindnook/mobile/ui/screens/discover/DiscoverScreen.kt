package cn.mindnook.mobile.ui.screens.discover

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.data.mock.CommunityMaterialItem
import cn.mindnook.mobile.data.mock.MockDesignFixtures
import cn.mindnook.mobile.data.network.DataResult
import cn.mindnook.mobile.data.repository.MindNookRepository
import cn.mindnook.mobile.ui.components.MineralPill
import cn.mindnook.mobile.ui.components.mnPressScale
import cn.mindnook.mobile.ui.state.LocalLearningPrefs
import cn.mindnook.mobile.ui.state.SubjectSpace
import cn.mindnook.mobile.ui.theme.MindNookTheme

/**
 * 一级 Tab 2「发现」（复用原资料社区）：
 * - 保留 ColorOS 胶囊搜索框与学科筛选胶囊；
 * - 点击资料上的「收入笔记本」时弹出「收入哪本笔记本？」选择框，导入后直接出现在对应笔记本的「来源」中。
 */
@Composable
fun DiscoverScreen(
    repository: MindNookRepository,
    onImportedNotice: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    val profile by LocalLearningPrefs.state.collectAsState()

    var communityItems by remember { mutableStateOf(MockDesignFixtures.communityMaterials()) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedSubject by remember { mutableStateOf("全部") }
    var pendingImportItem by remember { mutableStateOf<CommunityMaterialItem?>(null) }

    val subjectFilters = listOf("全部", "高等数学", "大学英语", "C++")

    LaunchedEffect(repository) {
        val res = repository.listCommunityMaterials()
        if (res is DataResult.Success) {
            communityItems = res.data
        }
    }

    val filteredItems = remember(communityItems, searchQuery, selectedSubject) {
        val q = searchQuery.trim().lowercase()
        communityItems.filter { item ->
            val subjectOk = selectedSubject == "全部" || item.subjectTag.contains(selectedSubject, ignoreCase = true)
            val queryOk = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                item.subjectTag.lowercase().contains(q) ||
                item.summary.lowercase().contains(q) ||
                item.author.lowercase().contains(q)
            subjectOk && queryOk
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        Text(
            text = "发现",
            style = MaterialTheme.typography.headlineMedium,
            color = colors.textPrimary,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 14.dp),
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(
                        color = colors.card,
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .padding(start = 16.dp, end = if (searchQuery.isNotEmpty()) 4.dp else 16.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "搜索资料",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(19.dp),
                            )
                            Box(modifier = Modifier.weight(1f)) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "搜索高赞教材、考点总结、学科或作者…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                                    cursorBrush = SolidColor(colors.primary),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "清空搜索",
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        subjectFilters.forEach { subj ->
                            val active = selectedSubject == subj
                            Surface(
                                color = if (active) colors.primary else colors.card,
                                shape = RoundedCornerShape(18.dp),
                                border = if (active) null else BorderStroke(1.dp, colors.border),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .mnPressScale { selectedSubject = subj },
                            ) {
                                Text(
                                    text = subj,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) colors.onPrimary else colors.textSecondary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (filteredItems.isEmpty()) {
                item {
                    Surface(
                        color = colors.card,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("没有找到匹配的资料", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Text("试试换个关键词或切回「全部」学科", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                            TextButton(
                                onClick = {
                                    searchQuery = ""
                                    selectedSubject = "全部"
                                },
                            ) {
                                Text("清空筛选", color = colors.primary)
                            }
                        }
                    }
                }
            } else {
                items(filteredItems, key = { it.id }) { item ->
                    DiscoverMaterialCard(
                        item = item,
                        onPickNotebook = { pendingImportItem = item },
                    )
                }
            }
        }
    }

    pendingImportItem?.let { item ->
        SelectNotebookToImportSheet(
            materialTitle = item.title,
            notebooks = profile.subjectSpaces,
            onSelectNotebook = { notebook ->
                LocalLearningPrefs.addSourceToNotebook(
                    notebookId = notebook.id,
                    title = item.title,
                    typeLabel = "社区资料 · ${item.subjectTag}",
                    pagesLabel = item.pagesLabel,
                    excerpt = item.summary,
                )
                pendingImportItem = null
                onImportedNotice("已将《${item.title}》收入「${notebook.name}」的来源")
            },
            onDismiss = { pendingImportItem = null },
        )
    }
}

@Composable
private fun DiscoverMaterialCard(
    item: CommunityMaterialItem,
    onPickNotebook: () -> Unit,
) {
    val colors = MindNookTheme.colors
    Surface(
        color = colors.card,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MineralPill(
                    text = "${item.subjectTag} · ${item.pagesLabel}",
                    foreground = colors.primary,
                    background = colors.primarySoft,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FavoriteBorder,
                        contentDescription = null,
                        tint = colors.alert,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = item.likes.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                    )
                }
            }

            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = item.summary,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = item.author,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = onPickNotebook,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primarySoft,
                        contentColor = colors.primary,
                    ),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("收入笔记本", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectNotebookToImportSheet(
    materialTitle: String,
    notebooks: List<SubjectSpace>,
    onSelectNotebook: (SubjectSpace) -> Unit,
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
                .navigationBarsPadding()
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("收入哪本笔记本？", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                Text(
                    text = "《$materialTitle》将直接出现在所选笔记本的「来源」中",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
            notebooks.forEach { nb ->
                Surface(
                    color = colors.canvas,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onSelectNotebook(nb) },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(nb.name, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                            if (nb.goal.isNotBlank()) {
                                Text(nb.goal, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                            }
                        }
                        Text("收入", style = MaterialTheme.typography.labelLarge, color = colors.primary)
                    }
                }
            }
        }
    }
}
