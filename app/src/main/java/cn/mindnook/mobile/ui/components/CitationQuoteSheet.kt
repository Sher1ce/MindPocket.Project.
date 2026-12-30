package cn.mindnook.mobile.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.model.CitationRef
import cn.mindnook.mobile.model.DocumentContextOut
import cn.mindnook.mobile.ui.theme.MindNookTheme

/**
 * 原文摘录卡片弹窗：点击正文引用角标 `[1]` 弹出，
 * 展示真实 `document_id / page / chunk_id / quote` 及相邻上下文，杜绝编造溯源。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CitationQuoteSheet(
    citation: CitationRef,
    contextOut: DocumentContextOut?,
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
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MineralPill(
                    text = "引用 [${citation.index}] · ${citation.locator ?: "p.${citation.page ?: "-"}"}",
                    foreground = colors.primary,
                    background = colors.primarySoft,
                )
                TextButton(onClick = onDismiss) {
                    Text("关闭", color = colors.textSecondary)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = citation.documentTitle,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "文档 ID：${citation.documentId}  ·  片段：${citation.chunkId ?: "原文段落"}",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
            Spacer(Modifier.height(14.dp))
            Surface(
                color = colors.canvas,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = citation.quote.ifBlank {
                        contextOut?.chunks?.firstOrNull()?.text ?: "正在加载原文摘录…"
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(14.dp),
                )
            }
            val extraChunks = contextOut?.chunks.orEmpty().filter { it.text != citation.quote }
            if (extraChunks.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "相邻原文上下文",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                )
                Spacer(Modifier.height(6.dp))
                extraChunks.forEach { chunk ->
                    Text(
                        text = "${chunk.locator ?: "p.${chunk.page ?: "-"} "}：${chunk.text}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }
            }
        }
    }
}
