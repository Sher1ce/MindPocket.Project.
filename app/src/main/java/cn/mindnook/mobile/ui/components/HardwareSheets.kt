package cn.mindnook.mobile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.ui.theme.MindNookTheme

/** 统一硬件能力回调桥：连接 MainActivity 与各 Compose 页面。 */
data class HardwareActionBridge(
    val onRequestPhotoSolve: () -> Unit,
    val onRequestFileUpload: () -> Unit,
    val onRequestVoiceInput: () -> Unit,
    val hardwareStatusText: String? = null,
    val isHardwareBusy: Boolean = false,
    val voiceResultText: String? = null,
    val onConsumeVoiceResult: () -> Unit = {},
    val uploadCompletedVersion: Int = 0,
)

/** ColorOS 28.dp 大圆角底部选择弹窗：「拍照搜题」/「从相册选图」。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoPickerBottomSheet(
    onTakePhoto: () -> Unit,
    onPickGallery: () -> Unit,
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
            Text(
                text = "选择拍题方式",
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary,
            )
            SheetOptionTile(
                icon = Icons.Rounded.CameraAlt,
                iconTint = colors.primary,
                iconBg = colors.primarySoft,
                title = "拍照搜题",
                subtitle = "调用相机拍题，自动压缩并识图拆解",
                onClick = {
                    onDismiss()
                    onTakePhoto()
                },
            )
            SheetOptionTile(
                icon = Icons.Rounded.PhotoLibrary,
                iconTint = colors.growth,
                iconBg = colors.growthSoft,
                title = "从相册选图",
                subtitle = "选择手机截图或已拍好的题目照片",
                onClick = {
                    onDismiss()
                    onPickGallery()
                },
            )
            Spacer(Modifier.height(2.dp))
        }
    }
}

/** 微信 / WPS 系统分享接收底部 Sheet（28.dp 大圆角）。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IncomingShareBottomSheet(
    title: String,
    previewText: String,
    onAskAi: () -> Unit,
    onImportMaterial: () -> Unit,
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                TextButton(onClick = onDismiss) {
                    Text("取消", color = colors.textSecondary)
                }
            }
            Surface(
                color = colors.canvas,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = previewText.take(180),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(14.dp),
                )
            }
            Button(
                onClick = onAskAi,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text("直接向 AI 提问答疑", style = MaterialTheme.typography.labelLarge)
            }
            Button(
                onClick = onImportMaterial,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primarySoft,
                    contentColor = colors.primary,
                ),
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.AutoStories, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text("一键导入资料建课", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun SheetOptionTile(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val colors = MindNookTheme.colors
    Surface(
        color = colors.canvas,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(iconBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = title, tint = iconTint, modifier = Modifier.size(22.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
            }
        }
    }
}
