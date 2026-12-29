package cn.mindnook.mobile.data.network

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json

/**
 * 全局统一的 Kotlinx Serialization 配置：
 * - `ignoreUnknownKeys = true`：兼容后端增量加字段（遵循 API_CONTRACTS.md §13.2）。
 * - `coerceInputValues = true`：对枚举或可空字段异常值安全回退默认值。
 * - `explicitNulls = false`：请求体省略 null 字段，避免触发后端 `extra=forbid` 或覆盖默认参数。
 */
@OptIn(ExperimentalSerializationApi::class)
object JsonConfig {
    val instance: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        coerceInputValues = true
    }
}
