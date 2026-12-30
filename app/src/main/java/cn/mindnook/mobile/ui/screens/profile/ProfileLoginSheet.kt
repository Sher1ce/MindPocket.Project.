package cn.mindnook.mobile.ui.screens.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.data.network.DataResult
import cn.mindnook.mobile.data.repository.MindNookRepository
import cn.mindnook.mobile.model.AuthStatus
import cn.mindnook.mobile.ui.theme.MindNookTheme
import kotlinx.coroutines.launch

/**
 * ColorOS 风格真实账号登录底栏：
 * - 调用 `repository.login(username, password)`，Cookie 由 `PersistentCookieJar` 自动持久化；
 * - 完整展示加载态、成功态与清晰中文报错态，绝不静默失败。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileLoginBottomSheet(
    repository: MindNookRepository,
    isRealBackend: Boolean,
    serverUrl: String,
    onLoginSuccess: (AuthStatus) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MindNookTheme.colors
    val scope = rememberCoroutineScope()

    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = colors.card,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("登录 MindPocket 账号", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                Text(
                    text = if (isRealBackend) {
                        "将连接 $serverUrl 并自动保持登录状态"
                    } else {
                        "当前未启用后端模式，如需登录云端账号请先在「设置 → 连接与模型」切换为配套后端"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }

            OutlinedTextField(
                value = username,
                onValueChange = {
                    username = it
                    errorMessage = null
                },
                label = { Text("用户名 / 邮箱") },
                singleLine = true,
                enabled = !isSubmitting,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it
                    errorMessage = null
                },
                label = { Text("密码") },
                singleLine = true,
                enabled = !isSubmitting,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (showPassword) "隐藏密码" else "显示密码",
                            tint = colors.textSecondary,
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            errorMessage?.let { err ->
                Surface(
                    color = colors.alertSoft,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.alert,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }

            Spacer(Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !isSubmitting,
                ) {
                    Text("取消", color = colors.textSecondary)
                }
                Button(
                    onClick = {
                        val cleanUser = username.trim()
                        if (cleanUser.isEmpty() || password.isEmpty()) {
                            errorMessage = "请输入账号和密码"
                            return@Button
                        }
                        scope.launch {
                            isSubmitting = true
                            errorMessage = null
                            when (val res = repository.login(cleanUser, password)) {
                                is DataResult.Success -> {
                                    isSubmitting = false
                                    onLoginSuccess(res.data)
                                }
                                is DataResult.Error -> {
                                    isSubmitting = false
                                    errorMessage = if (res.error.statusCode > 0) {
                                        "登录失败（${res.error.statusCode}）：${res.error.detail}"
                                    } else {
                                        "无法连接服务器：${res.error.detail}"
                                    }
                                }
                                is DataResult.Empty -> {
                                    isSubmitting = false
                                    errorMessage = res.message.ifBlank { "登录未返回有效账号信息，请检查服务器配置" }
                                }
                                DataResult.Loading -> {
                                    isSubmitting = false
                                }
                            }
                        }
                    },
                    enabled = !isSubmitting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            color = colors.onPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.size(8.dp))
                        Text("正在登录…", style = MaterialTheme.typography.labelLarge)
                    } else {
                        Text("立即登录", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
