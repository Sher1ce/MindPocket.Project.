package cn.mindnook.mobile.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.ui.state.LocalLearningPrefs
import cn.mindnook.mobile.ui.state.SubjectSpace
import cn.mindnook.mobile.ui.theme.MindNookTheme

/**
 * 极简 ColorOS 风格「学科空间切换胶囊」：
 * - 显示当前学科空间（如 `高等数学空间 ▾`）；
 * - 点击弹出大圆角底部切换卡片，支持在已有空间间一键切换或 `+ 新建学科空间`；
 * - 4 个 Tab 共享同一持久化状态，切换后全 App 自动联动。
 */
@Composable
fun SubjectSpaceSwitcher(
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onSpaceSelected: ((SubjectSpace) -> Unit)? = null,
) {
    val colors = MindNookTheme.colors
    val profile by LocalLearningPrefs.state.collectAsState()
    val activeSpace = profile.activeSpace
    var showSheet by remember { mutableStateOf(false) }

    Surface(
        color = colors.card,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .pressScaleClickable { showSheet = true },
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 12.dp else 14.dp,
                vertical = if (compact) 7.dp else 9.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(colors.primary),
            )
            Text(
                text = activeSpace.displaySpaceName,
                style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "切换学科空间",
                tint = colors.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }

    if (showSheet) {
        SubjectSpacePickerSheet(
            spaces = profile.subjectSpaces,
            activeSpaceId = activeSpace.id,
            onSelect = { space ->
                LocalLearningPrefs.selectSubjectSpace(space.id)
                onSpaceSelected?.invoke(space)
                showSheet = false
            },
            onCreate = { name, goal ->
                val created = LocalLearningPrefs.createSubjectSpace(name, goal)
                onSpaceSelected?.invoke(created)
                showSheet = false
            },
            onDismiss = { showSheet = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubjectSpacePickerSheet(
    spaces: List<SubjectSpace>,
    activeSpaceId: String,
    onSelect: (SubjectSpace) -> Unit,
    onCreate: (name: String, goal: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MindNookTheme.colors
    var showCreateForm by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var newGoal by remember { mutableStateOf("") }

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
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "切换学习空间",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary,
                )
                Text(
                    text = "问答、课程、资料与专属薄弱点将随空间自动联动",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }

            Spacer(Modifier.height(2.dp))

            spaces.forEach { space ->
                val selected = space.id == activeSpaceId
                Surface(
                    color = if (selected) colors.primarySoft else colors.canvas,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onSelect(space) },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = space.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (selected) colors.primary else colors.textPrimary,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            )
                            Text(
                                text = space.goal.ifBlank { "独立资料、课程与问答上下文" },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (selected) colors.primary.copy(alpha = 0.85f) else colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "当前空间",
                                tint = colors.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = !showCreateForm) {
                Surface(
                    color = colors.subtle,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { showCreateForm = true },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.size(6.dp))
                        Text(
                            text = "新建学科空间",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.primary,
                        )
                    }
                }
            }

            AnimatedVisibility(visible = showCreateForm) {
                Surface(
                    color = colors.canvas,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "新建学科空间",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary,
                        )
                        OutlinedTextField(
                            value = newName,
                            onValueChange = { newName = it },
                            label = { Text("学科名称（必填）") },
                            placeholder = { Text("例如：线性代数、数据结构、大学物理") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = newGoal,
                            onValueChange = { newGoal = it },
                            label = { Text("学习目标（选填）") },
                            placeholder = { Text("例如：期末冲刺、考研稳过") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(onClick = { showCreateForm = false }) {
                                Text("取消", color = colors.textSecondary)
                            }
                            Button(
                                onClick = {
                                    if (newName.isNotBlank()) {
                                        onCreate(newName, newGoal)
                                    }
                                },
                                enabled = newName.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.primary,
                                    contentColor = colors.onPrimary,
                                ),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text("创建并进入")
                            }
                        }
                    }
                }
            }
        }
    }
}
