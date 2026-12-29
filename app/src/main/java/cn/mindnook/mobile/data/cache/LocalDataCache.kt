package cn.mindnook.mobile.data.cache

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import cn.mindnook.mobile.data.mock.SubjectArchiveGroup
import cn.mindnook.mobile.data.network.JsonConfig
import cn.mindnook.mobile.model.Course
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString

/**
 * 轻量本地缓存接口（秒开体验）：
 * 为「错题归档」与「课程列表」提供先读缓存、后台拉新后覆盖的能力。
 */
interface LocalDataCache {
    suspend fun getCachedCourses(): List<Course>?
    suspend fun saveCourses(courses: List<Course>)

    suspend fun getCachedMistakeArchives(): List<SubjectArchiveGroup>?
    suspend fun saveMistakeArchives(groups: List<SubjectArchiveGroup>)

    suspend fun clearAll()
}

/**
 * 基于 Jetpack DataStore Preferences + Kotlinx Serialization JSON 的持久化本地缓存实现。
 */
class DataStoreLocalDataCache(
    private val dataStore: DataStore<Preferences>,
) : LocalDataCache {

    override suspend fun getCachedCourses(): List<Course>? {
        val raw = dataStore.data.first()[KEY_COURSES] ?: return null
        return runCatching {
            JsonConfig.instance.decodeFromString<List<Course>>(raw)
        }.getOrNull()
    }

    override suspend fun saveCourses(courses: List<Course>) {
        val encoded = JsonConfig.instance.encodeToString(courses)
        dataStore.edit { prefs -> prefs[KEY_COURSES] = encoded }
    }

    override suspend fun getCachedMistakeArchives(): List<SubjectArchiveGroup>? {
        val raw = dataStore.data.first()[KEY_MISTAKE_ARCHIVES] ?: return null
        return runCatching {
            JsonConfig.instance.decodeFromString<List<SubjectArchiveGroup>>(raw)
        }.getOrNull()
    }

    override suspend fun saveMistakeArchives(groups: List<SubjectArchiveGroup>) {
        val encoded = JsonConfig.instance.encodeToString(groups)
        dataStore.edit { prefs -> prefs[KEY_MISTAKE_ARCHIVES] = encoded }
    }

    override suspend fun clearAll() {
        dataStore.edit { it.clear() }
    }

    companion object {
        private val KEY_COURSES = stringPreferencesKey("cache_courses_json_v1")
        private val KEY_MISTAKE_ARCHIVES = stringPreferencesKey("cache_mistake_archives_json_v1")

        @Volatile
        private var sharedInstance: DataStoreLocalDataCache? = null

        fun create(context: Context, fileName: String = "mindnook_local_cache"): DataStoreLocalDataCache {
            return sharedInstance ?: synchronized(this) {
                sharedInstance ?: DataStoreLocalDataCache(
                    PreferenceDataStoreFactory.create(
                        produceFile = { context.applicationContext.preferencesDataStoreFile(fileName) },
                    ),
                ).also { sharedInstance = it }
            }
        }
    }
}

/**
 * JVM 单元测试及无 Context 默认构造使用的内存缓存实现（同样走 JSON 序列化验证可序列化性）。
 */
class InMemoryLocalDataCache : LocalDataCache {
    private var coursesJson: String? = null
    private var mistakeArchivesJson: String? = null

    override suspend fun getCachedCourses(): List<Course>? {
        val raw = coursesJson ?: return null
        return runCatching { JsonConfig.instance.decodeFromString<List<Course>>(raw) }.getOrNull()
    }

    override suspend fun saveCourses(courses: List<Course>) {
        coursesJson = JsonConfig.instance.encodeToString(courses)
    }

    override suspend fun getCachedMistakeArchives(): List<SubjectArchiveGroup>? {
        val raw = mistakeArchivesJson ?: return null
        return runCatching { JsonConfig.instance.decodeFromString<List<SubjectArchiveGroup>>(raw) }.getOrNull()
    }

    override suspend fun saveMistakeArchives(groups: List<SubjectArchiveGroup>) {
        mistakeArchivesJson = JsonConfig.instance.encodeToString(groups)
    }

    override suspend fun clearAll() {
        coursesJson = null
        mistakeArchivesJson = null
    }
}
