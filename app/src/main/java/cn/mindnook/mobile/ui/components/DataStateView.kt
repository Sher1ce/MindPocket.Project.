package cn.mindnook.mobile.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.PersonAddAlt
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.data.network.DataResult
import cn.mindnook.mobile.data.network.EmptyReason
import cn.mindnook.mobile.ui.theme.MindNookTheme

/**
 * 全应用统一的 4 态数据容器：
 * 严格区分 加载中 / 正常数据 / 空数据（未建档 vs 无资料 vs 暂无记录） / 网络报错（带重试按钮）。
 * 态与态之间采用柔和淡入淡出过渡，加载态配备纸墨呼吸骨架微光，绝不把后端报错吞成“今天没有任务”。
 */
@Composable
fun <T> DataStateView(
    state: DataResult<T>,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onStartOnboarding: (() -> Unit)? = null,
    onImportMaterial: (() -> Unit)? = null,
    loadingLabel: String = "正在同步你的学习证据…",
    content: @Composable (T) -> Unit,
) {
    AnimatedContent(
        targetState = state,
        contentKey = { it::class },
        transitionSpec = {
            fadeIn(animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)) togetherWith
                fadeOut(animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing))
        },
        modifier = modifier,
        label = "data_state_transition",
    ) { currentState ->
        when (currentState) {
            is DataResult.Loading -> {
                LoadingStateView(
                    loadingLabel = loadingLabel,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            is DataResult.Empty -> {
                EmptyStateCard(
                    reason = currentState.reason,
                    message = currentState.message,
                    onStartOnboarding = onStartOnboarding,
                    onImportMaterial = onImportMaterial,
                    onRetry = onRetry,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            is DataResult.Error -> {
                ErrorStateCard(
                    detail = currentState.error.detail,
                    statusCode = currentState.error.statusCode,
                    onRetry = onRetry,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            is DataResult.Success -> content(currentState.data)
        }
    }
}

@Composable
private fun LoadingStateView(
    loadingLabel: String,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    Box(
        modifier = modifier.padding(horizontal = 24.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            MindNookShimmerCard(
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = loadingLabel,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun EmptyStateCard(
    reason: EmptyReason,
    message: String,
    onStartOnboarding: (() -> Unit)?,
    onImportMaterial: (() -> Unit)?,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    val (icon, title, primaryLabel, primaryAction) = when (reason) {
        EmptyReason.NOT_ONBOARDED -> Quadruple(
            Icons.Outlined.PersonAddAlt,
            "先花 30 秒建立学习档案",
            "开始 4 步建档",
            onStartOnboarding,
        )
        EmptyReason.NO_MATERIALS -> Quadruple(
            Icons.AutoMirrored.Outlined.MenuBook,
            "还没有导入课程资料",
            "导入资料 / 教材",
            onImportMaterial,
        )
        EmptyReason.NO_ITEMS -> Quadruple(
            Icons.Outlined.TaskAlt,
            "当前暂无记录",
            "刷新看看",
            onRetry,
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = colors.card,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, colors.border),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(colors.primarySoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(18.dp))
                if (primaryAction != null) {
                    Button(
                        onClick = primaryAction,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary,
                        ),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(primaryLabel)
                    }
                } else {
                    OutlinedButton(
                        onClick = onRetry,
                        border = BorderStroke(1.dp, colors.border),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text("重新加载", color = colors.textPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun ErrorStateCard(
    detail: String,
    statusCode: Int,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = colors.card,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, colors.alert.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(colors.alertSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CloudOff,
                        contentDescription = null,
                        tint = colors.alert,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = if (statusCode > 0) "服务响应异常（$statusCode）" else "网络连接不可用",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.alert,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textBody,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.size(6.dp))
                    Text("点击重试")
                }
            }
        }
    }
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
)
