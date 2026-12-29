# MindNook-Android 交接记录（HANDOFF.md）

> 最后更新：2026-12-18 · 负责会话：**窗口 B（界面交互专场）**（接力窗口 A 数据底层）  
> 工程路径：`C:\Users\xuzixuan\.gemini\antigravity\scratch\MindNook-Android`

---

## 一、本次改动与新建文件清单

- **严格遵守协作边界**：未创建/修改任何 `ui/` 页面与样式，未修改只读参考源码 `MindNook-src` 中的 `backend/` 或 `frontend/`。
- **工程配置与文档**：
  - `AGENTS.md`、`docs/mindnook_android_native_handoff.md`、`HANDOFF.md`
  - `settings.gradle.kts`、`build.gradle.kts`、`gradle.properties`、`gradle/libs.versions.toml`、`app/build.gradle.kts`
  - `app/src/main/AndroidManifest.xml`
  - `app/src/debug/AndroidManifest.xml`、`app/src/debug/res/xml/network_security_config.xml`（仅 `debug` 放行局域网 HTTP 明文）
- **全局开关与统一错误解析（`data/` & `data/network/`）**：
  - `app/src/main/java/cn/mindnook/mobile/data/AppConfig.kt`（`USE_MOCK_DATA = true`、`debug/release` Base URL、4 态 `MockScenario`）
  - `app/src/main/java/cn/mindnook/mobile/data/network/JsonConfig.kt`
  - `app/src/main/java/cn/mindnook/mobile/data/network/ApiError.kt`（兼容 `{"detail": "中文"}` 与 `{"detail": {"code", "message"}}`，明确区分 404/409/422/502/503/504，`DataResult` 4 态封装）
- **1:1 数据契约（`model/`，全部翻译自 `MindNook-src/frontend/src/api/types/`）**：
  - `model/AuthModels.kt`（认证态、脱敏个人 LLM 配置 `api_key_masked`、模型探测 `AvailableModelsOut`）
  - `model/HomeModels.kt`（4 步建档、首页聚合 `HomeDashboard`、`TodayIntent`、英语阶段 `EnglishStage`、六档掌握度 `MasteryStatus`）
  - `model/CourseDocumentModels.kt`（课程、双轨学科工作区 `SubjectWorkspacePayload`、资料与页级 OCR 进度、`WorkflowTask`）
  - `model/QuizLearningModels.kt`（无剧透 `Question` / `DrillCard`、测验与判分、讲义学习闭环）
  - `model/WisdomMemoryModels.kt`（动态人物画像 `Portrait`、`LearnerMemory`、认知演化时间线、判断依据 `EvidenceItem`、双向画像调节与撤销）
  - `model/ChatModels.kt`（会话、`SessionScopeMode`、`ChatSkill`、`CitationRef`、`RetrievalSnapshot`、审批预览与全量 `ChatStreamEvent`）
- **网络层、持久化 Cookie 与 SSE 断线续流（`data/network/`）**：
  - `data/network/PersistentCookieJar.kt`（`SharedPreferencesCookieStorage` 持久化 `HttpOnly Cookie`，杀进程重开不掉登录）
  - `data/network/MindNookApiService.kt`（Retrofit 全量核心路由）
  - `data/network/ApiClientFactory.kt`（OkHttp + Retrofit + 401 监听 + 统一异常转换）
  - `data/network/SseResumeClient.kt`（严格对齐 `sseResume.ts`：全量 10+ 事件、`turn_id + lastSeq` 去重、断线最多 2 次补拉 `GET /api/agent/turns/{turn_id}/stream?after={seq}`、`404/405/501` 与 `STREAM_SERVER_ERROR` 优雅降级）
- **大学生真实 Mock 与统一跑腿层（`data/mock/` & `data/repository/`）**：
  - `data/mock/MockStudentFixtures.kt`、`data/mock/MockWisdomChatFixtures.kt`（《高等数学》洛必达法则与极限 + 《大学英语》CET-6 长难句可折叠切换轨道）
  - `data/mock/MockMindNookDataSource.kt`（支持 4 态切换与内存级交互变更）
  - `data/repository/MindNookRepository.kt`（统一接口 + `MindNookRepositoryImpl` 按 `USE_MOCK_DATA` 一键切换）
- **JVM 单元测试（`app/src/test/java/cn/mindnook/mobile/`）**：
  - `ApiErrorParserTest.kt`、`PersistentCookieJarTest.kt`、`SseResumeClientTest.kt`、`MindNookRepositoryTest.kt`

---

## 二、与源码对齐的关键真实路由清单（以 `MindNook-src` 为最高事实源）

| 模块 | 真实路由（均挂载在 `/api/` 前缀下） | 源码核对来源 |
| :--- | :--- | :--- |
| 认证与个人模型 | `GET /api/auth/status`、`POST /api/auth/login`、`POST /api/auth/logout`、`GET/PUT/DELETE /api/system/my-llm-config`、`GET /api/system/available-models` | `client/auth.ts`、`client/misc.ts` |
| 建档与首页 | `GET /api/onboarding/status`、`POST /api/onboarding`、`GET/PUT /api/today-intent`、`GET /api/home` | `backend/app/routers/knowledge/profile.py`、`client/home.ts` |
| 课程与英语轨道 | `GET /api/courses`、`GET /api/subjects/{subject_id}/workspace`、`PUT /api/subjects/{subject_id}/stage` | `profile.py`、`client/courses.ts`、`client/wisdomReport.ts` |
| 资料与 OCR | `GET /api/documents`、`POST /api/documents/upload`、`GET /api/documents/parse-queue`、`POST /api/documents/{doc_id}/ocr/retry`、`GET /api/documents/{doc_id}/context` | `client/documents.ts` |
| 智慧画像与调节 | `GET /api/wisdom/report`、`GET/POST /api/profile/adjustments`、`POST /api/profile/adjustments/{adjustment_id}/undo`、`GET /api/memories/portrait`、`GET /api/knowledge-points/{point_id}/evidence` | `profile.py`、`client/wisdomReport.ts`、`client/memory.ts` |
| 对话、动态 RAG 与续流 | `PATCH /api/chat/sessions/{session_id}/scope`、`POST /api/chat/sessions/batch`、`POST /api/chat/sessions/{session_id}/restore`、`POST /api/chat/sessions/{session_id}/messages/stream`、`GET /api/agent/turns/{turn_id}/stream?after={seq}`、`POST /api/chat/sessions/drills/{drill_id}/submit` | `client/chat.ts`、`client/core.ts`、`client/sseResume.ts` |
| 后台任务与审批 | `GET /api/workflows`、`POST /api/agent/runs/{run_id}/confirm`、`revise`、`undo`、`retry` | `client/chat.ts` |

> **差异提示**：手写移交文档第四节 §5 曾预告 `/api/learning/today-intent`，经核对 `profile.py` 与 `client/home.ts`，真实路由已定型为 **`GET/PUT /api/today-intent`**，本工程已严格按源码实现。

---

## 三、当前 Mock 开关状态与窗口 B 接入说明

1. **当前开关状态**：`AppConfig.USE_MOCK_DATA = true`（`AppConfig.mockScenario = MockScenario.NORMAL`）。
2. **窗口 B（界面交互）接入方式**：
   - 在 `ui/` 的 ViewModel 中只注入 `MindNookRepository` 接口（默认构造 `MindNookRepositoryImpl()` 即可直接使用真实大学生 Mock 数据）；
   - 需要联调真实后端时：创建 `MindNookNetworkClient(cookieJar = PersistentCookieJar(SharedPreferencesCookieStorage(appContext)))`，将 `AppConfig.USE_MOCK_DATA` 改为 `false`（或在 debug 设置页填入局域网地址到 `AppConfig.debugBaseUrlOverride`）；
   - 验证 4 态 UI 时：在预览或调试面板切换 `AppConfig.mockScenario`（`NORMAL` / `LOADING` / `EMPTY_NOT_ONBOARDED` / `EMPTY_NO_MATERIALS` / `NETWORK_ERROR`），所有列表/数据接口均返回 `DataResult<T>`，不会将错误吞成空数据；
   - 刷题卡 UI 直接渲染 `DrillCard`（不含答案字段），用户作答或显式点击揭晓后调 `repository.submitDrill(...)` 展示 `DrillGrade` 中的 `correctAnswer` 与 `explanation`。


---

## 四、窗口 B（界面交互专场）交付清单与门禁结果

### 1. 本次改动与新建文件清单（严格遵守分工边界）
- **协作红线确认**：未改动 `model/`、`data/network/`、`data/mock/`、`data/repository/` 及 `MindNook-src` 源码目录；所有 UI 数据一律通过 `MindNookRepository` 读取（`USE_MOCK_DATA = true`，切换为 `false` 联调时无需修改 UI 代码）。
- **最小工程接入与主题资源配置**：
  - `gradle/libs.versions.toml`、`build.gradle.kts`、`app/build.gradle.kts`（仅追加 Jetpack Compose BOM、Material 3、Icons Extended、Activity/Lifecycle/Navigation Compose 与 Kotlin Compose Compiler 插件）
  - `app/src/main/AndroidManifest.xml`（注册 `MainActivity` 及 `ACTION_SEND` 接收 `text/plain`、`image/*`、`application/pdf`）
  - `app/src/main/res/values/themes.xml`、`app/src/main/res/values/colors.xml`、`app/src/main/res/values-night/colors.xml`
  - `app/src/main/java/cn/mindnook/mobile/MainActivity.kt`（136 行，边缘到边缘沉浸、系统分享轻弹窗、文件选择与相机拍题回调预留）
- **视觉底座（`ui/theme/`）**：
  - `ui/theme/Color.kt`（134 行，严格映射 Paper 日间纸墨 & Night 夜间暖炭色板与矿物色阶，0 硬编码纯黑/纯白）
  - `ui/theme/Type.kt`（100 行，统一开启 `fontFeatureSettings = "tnum"` 等宽数字与电子书阅读体）
  - `ui/theme/Theme.kt`（119 行，`MindNookTheme` + `WindowCompat.getInsetsController` 实时同步状态栏/导航栏底色与图标深浅）
- **通用组件（`ui/components/`）**：
  - `ui/components/DataStateView.kt`（261 行，4 态统一容器：加载中 / 正常 / 空态区分未建档与无资料 / 网络报错带重试）
  - `ui/components/MasteryComponents.kt`（215 行，`1dp` 细分割线、`1.5dp` 主题描边焦点卡、左侧 `3dp` 朱砂竖条待审批卡、六档掌握度胶囊、`220ms` 掌握度跃迁胶囊）
  - `ui/components/DrillCardView.kt`（228 行，纯白刷题卡，答案与解析默认严格折叠不剧透）
  - `ui/components/CitationQuoteSheet.kt`（111 行，引用角标 `[1]` 原文摘录弹窗）
- **极简主框架与后台任务抽屉**：
  - `ui/navigation/MindNookNav.kt`（398 行，固定 3 主 Tab「今天学什么 / 我的课程 / 学习报告」+ 顶栏「日夜切换 / 自由对话 / 拍题 / 后台任务徽章」+ Debug 长按标题切换 4 态 Mock 场景）
  - `ui/screens/tasks/TasksSheet.kt`（210 行，后台建课/OCR/待审批任务抽屉，待审批卡采用左侧 `3dp` 朱砂竖条）
- **核心业务页面（`ui/screens/`）**：
  - `ui/screens/home/HomeViewModel.kt`（74 行）& `HomeScreen.kt`（455 行）：问候与时间预算条 + 唯一主建议焦点卡 + 掌握度跃迁胶囊 + `TodayIntent` 聚焦学科胶囊 + 未建档空态引导建档
  - `ui/screens/onboarding/OnboardingScreen.kt`（350 行）：4 步冷启动建档页
  - `ui/screens/courses/CoursesViewModel.kt`（109 行）、`CoursesScreen.kt`（525 行）& `PracticeDrillScreen.kt`（176 行）：通识英语阶段折叠下拉（`英语 · 当前阶段：CET-6 ▾`）、导入资料按钮、OCR 页级进度与补扫、卡片式一次一题刷题页
  - `ui/screens/report/ReportViewModel.kt`（150 行）、`ReportScreen.kt`（417 行）& `EvidenceCalibrationSheet.kt`（294 行）：顶部「AI 眼中的你」画像卡、六档掌握度计数分布（无虚构百分比）、认知演化时间线、点击薄弱点弹出判断依据抽屉与双向调节阀（优先练/划掉/调难度/一键撤销 AI 校准）
  - `ui/screens/chat/ChatViewModel.kt`（322 行）、`ChatDrawers.kt`（330 行）& `ChatScreen.kt`（514 行）：顶部可折叠知识点锚点条、右上角「本节目录」跳转抽屉、视觉分层（用户右气泡 / AI 全宽电子书排版 + `1dp` 细分割线 / 练习题纯白刷题卡）、动态 RAG 来源条（本轮剔除重答 / 本会话排除）、`[1]` 引用弹窗、`/` 技能胶囊、会话多选批量删/归档 + 5 秒 Snackbar 撤销

### 2. 全量门禁检查结果
- **静态 5 条红线扫描（全部通过）**：
  1. 单文件 ≤ 600 行：**通过**（最大文件 `CoursesScreen.kt` 525 行，超限 0 个）
  2. `ui/` 无硬编码纯黑/纯白：**通过**（命中 0 处）
  3. `ui/` 与 `MainActivity` 未直连网络：**通过**（命中 0 处，全部经由 `MindNookRepository`）
  4. 未越界修改 `data/network/`、`model/` 与 `MindNook-src`：**通过**
  5. 4 态齐全：**通过**（`HomeScreen` / `CoursesScreen` / `ReportScreen` / `ChatScreen` / `TasksSheet` 均接入 `DataStateView`）
- **Gradle 编译与单测说明**：
  - 当前本机尚未安装 JDK / Android SDK（`JAVA_HOME`、`ANDROID_HOME` 为空，且无 `gradlew.bat`），待在 **Android Studio** 中打开工程完成 Gradle Sync 后补跑：
    `./gradlew testDebugUnitTest lintDebug assembleDebug`

### 3. 下一步接入真实相机 / 系统分享 / 联调清单
1. **Android Studio 首次打开**：同步 Gradle 并运行 `./gradlew testDebugUnitTest lintDebug assembleDebug` 验证编译、Lint 与窗口 A 单元测试全绿。
2. **原生相机拍题接入**：在 `MainActivity.kt` 的 `onOpenCameraCapture` 回调接入 `ActivityResultContracts.TakePicture` + `FileProvider`（或 CameraX 拍题裁切压缩），将图片转为 base64/URI 传入 `SendMessageInput.images`。
3. **系统分享与文件上传真机联调**：将 `MainActivity.kt` 的 `pickDocumentLauncher` 与 `ACTION_SEND` 收到的 `Uri` 转为 `MultipartBody.Part`，对接窗口 A 的 `POST /api/documents/upload`（如需补接口到 `MindNookRepository`，由窗口 A 统一扩展）。
4. **切真实后端联调**：在 `MainActivity.kt` 实例化 `MindNookNetworkClient(cookieJar = PersistentCookieJar(SharedPreferencesCookieStorage(applicationContext)))` 注入 `MindNookRepositoryImpl`，将 `AppConfig.USE_MOCK_DATA` 置为 `false` 并在 debug 环境配置电脑局域网 IP。


---

## 五、窗口 B 第二轮整改：极简瘦身 + 真机布局穿帮修复

### 1. 本次改动文件清单（仅修改 `ui/`，严格遵守协作边界）
- `ui/navigation/MindNookNav.kt`（448 行）：
  - `Scaffold` 显式配置 `contentWindowInsets = WindowInsets(0)`，顶栏加 `background(colors.canvas).statusBarsPadding()`，内容区加 `padding(innerPadding).clipToBounds()`，彻底根治首页顶部被 TopAppBar 切字问题；
  - 顶栏右侧从 4 个无文字图标瘦身为 2 个：「后台任务铃铛（带徽章）」+「更多/设置」（弹窗集中管理日夜主题切换、重看 3 步新手引导、Debug 4 态 Mock 场景切换）。
- `ui/screens/home/HomeScreen.kt`（533 行）& `ui/components/MasteryComponents.kt`（215 行）：
  - 列表顶部保留 `16.dp` 呼吸留白，模块间距拉大至 `20.dp`，焦点卡内边距加至 `20.dp`；
  - 首页最上方新增纯白焦点入口条「遇到不会的题？输入问题或拍照秒解…」+ 右侧松烟黛青主色「拍题」按钮；
  - 新增可一键关闭的「MindNook 3 步上手卡片」（点“我知道了”收起，可在右上角设置重看）；
  - 删掉首页平铺的「今日时间预算 4 胶囊」与「今日聚焦学科 2 胶囊」，合并收进主建议卡右上角「调整计划（45m · 高数）」轻量按钮，点击弹出底部 `TodayPlanBottomSheet`；
  - 下方精简为「继续课程」单行入口，去除多余嵌套边框。
- `ui/screens/chat/ChatScreen.kt`（532 行）：
  - `Scaffold` 显式配置 `contentWindowInsets = WindowInsets(0)`；`topBar` 补齐不透明实色背景 `background(colors.canvas).statusBarsPadding()` 并固定「当前知识点锚点条」于其下；内容区加 `padding(innerPadding).clipToBounds()`；`bottomBar` 补齐实色背景 `background(colors.rail).navigationBarsPadding().imePadding()`，彻底修复顶部顶穿状态栏和底部 RAG 按钮漏在输入框下方被截断问题。
- `ui/screens/report/ReportScreen.kt`（430 行）：
  - 「六档掌握度分布」由 6 列硬挤改为 **2 行 × 3 列整齐网格**，所有六档中文完整不截断；拉大卡片内边距（`20.dp`）与模块间距（`20.dp`），去掉外层多余边框。
- `ui/screens/courses/CoursesScreen.kt`（492 行）：
  - 将「资料与 OCR 解析进度」收紧为紧凑单行状态条（文件名 + 页码/状态 + 行内「补扫」轻按钮），去掉大段进度条占位，突出顶部英语阶段折叠、导入教材与刷题入口。
- `ui/screens/onboarding/OnboardingScreen.kt`（352 行）& `ui/screens/courses/PracticeDrillScreen.kt`（178 行）：
  - 补齐实色 `background(colors.canvas)` 防止全面屏切换时透底。

### 2. 静态 5 条红线门禁扫描结果
- 单文件 ≤ 600 行：**通过**（最大文件 `HomeScreen.kt` 533 行，超限 0 个）
- `ui/` 无硬编码纯黑/纯白：**通过**（命中 0 处）
- `ui/` 与 `MainActivity` 未直连网络：**通过**（命中 0 处）
- 未越界修改 `data/network/`、`model/`、`MindNook-src`：**通过**
- 4 态齐全：**通过**（`DataStateView` 全覆盖）
- 当前 Mock 开关状态：`AppConfig.USE_MOCK_DATA = true`（真机直接在 Android Studio 重新 Run 即可验证）。


---

## 六、窗口 B 第三轮升级：沉浸式 4 阶段随堂精讲课堂 + 功能深度融合

### 1. 本次改动与新建文件清单（仅改动 `ui/` 与 `data/mock/`，未碰 `data/network/`、`model/` 及 `MindNook-src`）
- **新增沉浸式课堂模块（`ui/screens/lesson/`）**：
  - `ui/screens/lesson/LessonComponents.kt`（586 行）：
    - 顶部 4 阶段进度条（`1.直觉引入 → 2.核心拆解 → 3.随堂思考 → 4.实战检验`）；
    - 3 种结构化教学块：独立公式/核心规则块（等宽公式居中 + 必要前提）、`01 / 02 / 03` 分步推导卡片（带例题对比）、高频避坑警示块（左侧 `3dp` 朱砂竖条 + 浅暖红底）；
    - 第 3 步互动微检查 Checkpoint 卡片（点击「我有想法了，看看导师思路」才展开导师点评与口诀）；
    - 半屏随堂答疑抽屉 `InLessonTutorSheet`（自动携带当前课程与小节阶段上下文，直连 `MindNookRepository.streamChatMessage`，问完关闭继续上课）。
  - `ui/screens/lesson/LessonScreen.kt`（474 行）：
    - 4 阶段推进式课堂流，一屏专注讲透一件事，底部固定「这一步没听懂？问随堂导师」轻入口条与「上一步 / 下一步」按钮；
    - 第 4 步融进不剧透刷题卡 `DrillCardView`，提交后走 `repository.submitDrill` 展示针对性错因归因与掌握度跃迁反馈。
- **教学内容与字体层次升级**：
  - `data/mock/MockLessonFixtures.kt`（198 行，新建）：编写《高等数学：洛必达法则的 3 个隐蔽失效陷阱》与《大学英语 CET-6：否定词前置部分倒装》两套完整 4 阶段结构化课堂数据（含直觉类比、例题对比、避坑警示、10 秒思考题与不剧透实战题）。
  - `data/mock/MockMindNookDataSource.kt`（307 行）：`submitDrill` 新增对英语倒装实战题的精准判分与错因解析。
  - `ui/theme/Type.kt`（119 行）：拉开字号与字重梯度（正文 `15.sp` 行高 `24.sp`，小标题 `18.sp` 半粗），新增 `FormulaBlockStyle` 与 `StepNumberStyle` 等宽样式。
- **彻底融合入口，消除割裂**：
  - `ui/screens/courses/CoursesScreen.kt`（483 行）：移除孤立的「卡片刷题」大按钮，顶部收束为唯一醒目主按钮「导入教材 / PDF 生成新课」；课程卡片标明「继续学习 · 第 X 讲 ▸」，点击直接进入对应 `LessonScreen`。
  - `ui/screens/home/HomeScreen.kt`（538 行）& `ui/navigation/MindNookNav.kt`（449 行）：首页「开始学习」和「继续课程」单行入口全部统一路由至 `LessonScreen(courseId)`，彻底打通「传教材 → 生成课 → 上课 → 练题 → 随堂追问」一条线。

### 2. 静态 5 条红线门禁扫描结果
- 单文件 ≤ 600 行：**通过**（最大文件 `LessonComponents.kt` 586 行，超限 0 个）
- `ui/` 无硬编码纯黑/纯白：**通过**（命中 0 处）
- `ui/` 与 `MainActivity` 未直连网络：**通过**（命中 0 处）
- 未越界修改 `data/network/`、`model/` 与 `MindNook-src`：**通过**
- 4 态齐全：**通过**


---

## 七、窗口 B 第四轮重构：全新 4 Tab 极简个人交互稿落地

### 1. 本次改动与新建文件清单（仅修改 `ui/` 与 `data/mock/`，未触碰 `data/network/`、`model/` 与 `MindNook-src`）
- **去“廉价感”视觉统一**：
  - 彻底去除生硬粗蓝描边与“框套框”，改用大留白（`20.dp–24.dp`）+ 纯纸白圆角卡片（`#FFFEFC`）落在纸墨底（`#FAF9F6`）的自然层次，分割线收敛为 `0.5dp` 极淡细线（`ui/components/MasteryComponents.kt`）；全站去除工程后台味文案。
- **Mock 深度讲义、AI 归档与社区资料数据**：
  - `data/mock/MockDesignFixtures.kt`（378 行，新建）：包含 AI 学科归档（薄弱收录 + 考前提醒）、英语/高数/C++ 章节清单、《第一章：语法（否定词前置倒装）》与《高等数学：洛必达法则与未定式》完整 6 段详实讲义（含 2 道由浅入深完整精讲例题与反例对比）以及资料社区高赞资料。
- **Tab 1 ·「问答」（`ui/screens/qa/`）**：
  - `QaHomeScreen.kt`（190 行，新建）：默认落地页，大留白主问候「Hi，我是 MindNook！/ 请问今天我们要学什么？」+ 并排两张大而干净的纯白圆角主入口卡（「拍照答疑」/「课程学习」），右上角仅保留轻巧日夜主题切换图标。
  - `QaDrawers.kt`（457 行，新建）：左侧 `☰` AI 智能归档抽屉（按高等数学/英语四级/C++ 分类，内部分「薄弱收录（不会的题）」与「考前提醒（粗心错因）」）+ 右上角 `👤`「我的学习画像」手动调节面板。
  - `QaChatScreen.kt`（491 行，新建）：`ModalNavigationDrawer` + 电子书式问答 + 每条 AI 解题末尾轻巧归因标签（支持一键修正归因）+ 底部极简单行圆角胶囊输入栏（`/` 快捷技能 + 「有什么问题？」+ 语音话筒 + 拍照相机）。
- **Tab 2 ·「课程」（`ui/screens/courses/` & `ui/screens/lesson/`）**：
  - `CoursesScreen.kt`（342 行，重写）：顶部「我的课程」+ 学科胶囊（`大学英语 / 高等数学 / C++ / +`）+ 英语阶段折叠条（`英语 · 当前阶段：CET-6 ▾`）+ 清爽章节列表与右侧明确「进入」按钮。
  - `LessonScreen.kt`（591 行，重写）：老师认真授课完整讲义（一、核心目标 → 二、底层逻辑 → 三、标准结构/公式与边界 → 四、2 道逐行拆解精讲例题与反例 → 五、常见踩坑总结 → 六、不剧透随堂自测）+ 底部「有疑问？随时问老师」半屏答疑抽屉。
- **Tab 3 ·「资料」（`ui/screens/materials/`）**：
  - `MaterialsScreen.kt`（390 行，新建）：顶部两段切换器「我的资料 | 资料社区」；我的资料含上传 PDF/拍照入库与「生成课程」按钮；资料社区展示高赞学习资料并支持一键「收藏并导入课程」。
- **Tab 4 ·「我的」（`ui/screens/profile/`）**：
  - `ProfileScreen.kt`（368 行，新建）：个人账号登录/退出、我的学习画像快捷入口、个人大模型配置（脱敏 Key 与模型切换）、日间纸墨/夜间暖炭切换，以及最底部默认折叠的「开发者与联调设置」。
- **全新 4 Tab 导航壳**：
  - `ui/navigation/MindNookNav.kt`（226 行，重写）：底部极简 4 Tab（`问答 / 课程 / 资料 / 我的`），路由管理 `QaChat` / `Lesson` / `Onboarding`。

### 2. 静态 5 条红线门禁扫描结果
- 单文件 ≤ 600 行：**通过**（最长 `LessonScreen.kt` 591 行，超限 0 个）
- `ui/` 无硬编码纯黑/纯白：**通过**（0 处）
- `ui/` 与 `MainActivity` 未直连网络：**通过**（0 处）
- 未越界修改 `data/network/`、`model/` 与 `MindNook-src`：**通过**
- 4 态齐全：**通过**（`QaChatScreen` / `CoursesScreen` / `MaterialsScreen` / `ProfileScreen` 均已接入 `DataStateView`）


---

## 八、窗口 B 第五轮重塑：OPPO ColorOS 水生视觉 + 左右双栏归档 + 上下文智能答疑

### 1. 本次改动与新建文件清单（仅修改 `ui/`、`res/values*` 与 `data/mock/`，未触碰 `data/network/`、`model/` 与 `MindNook-src`）
- **OPPO ColorOS 水生视觉与编辑排版（`ui/theme/` & `res/`）**：
  - `ui/theme/Color.kt`（140 行）、`Theme.kt`（119 行）、`res/values/colors.xml`、`res/values-night/colors.xml`：切换为极净浅灰 `#F5F7FA`（夜间 `#0D0E11`）+ 纯净白 `#FFFFFF`（夜间 `#181A20`）大圆角无边框卡片 + 水生蓝 `#1677FF` / 柔和青绿 `#18A058` / 暖琥珀 `#F0A020` / 轻珊瑚红 `#E8594F`。
  - `ui/theme/Type.kt`（118 行）：精调字号行距阶梯（主标题 `24.sp/32.sp` Bold、区块小标题 `17.sp/24.sp` SemiBold、正文 `15.sp/25.sp` Normal、辅助说明 `12.5.sp`）。
  - `ui/navigation/MindNookNav.kt`（242 行）：底部导航栏移除笨重灰色药丸选中块（`indicatorColor = Color.Transparent`），选中态水生蓝、未选中态 `#8A9099`；Tab 切换采用 `Spring.DampingRatioNoBouncy` 弹簧动效。
- **极简首页与左右双栏「错题归档」**：
  - `ui/screens/qa/QaHomeScreen.kt`（171 行）：删除底部 AI 说明书废话，两张主卡升级为 `24.dp` 大圆角纯白卡，副标题精简至 6 字（「拍题即时拆解」「按章系统精讲」）。
  - `ui/screens/qa/QaDrawers.kt`（450 行）：重做为手绘图**左右双栏「错题归档」侧边栏**（左 32% 浅灰底竖向学科栏 + 选中纯白底与左侧 `3.dp` 水生蓝竖条；右 68% 纯白底直出「薄弱收录（不会）」与「考前提醒（粗心）」）；抽屉与画像弹窗统一 `28.dp` 大圆角。
- **上下文智能答疑修复与选择题独立分行**：
  - `data/mock/MockMindNookDataSource.kt`（356 行）：重写 `streamChatMessage`，按章节上下文与提问关键词精准分流英语（含例题一 `Seldom have I read` 3 步拆解与例题二 `Not only did he meet`）、高数、C++ 与通用提问，彻底杜绝跨学科答非所问。
  - `data/mock/MockDesignFixtures.kt`（389 行）、`ui/screens/lesson/LessonScreen.kt`（451 行）、`ui/screens/lesson/LessonTutorSheet.kt`（192 行，新建）：将例题 `A / B / C / D` 拆为独立选项行（每项独立轻盈浅灰圆角条），授课页与刷题卡 `DrillCardView.kt`（220 行）、`CoursesScreen.kt`、`MaterialsScreen.kt`、`ProfileScreen.kt` 统一为无生硬边框 `22.dp` 大圆角纯白卡。

### 2. 静态红线门禁结果
- 单文件 ≤ 600 行：**通过**（超限 0 个）
- 业务 UI 无硬编码黑白：**通过**（0 处，色彩集中于 `Color.kt` 语义 Token）
- UI 未直连网络：**通过**（0 处）
- 未越界修改 `data/network/`、`model/` 与 `MindNook-src`：**通过**
- 4 态覆盖：**通过**


---

## 九、窗口 A 第二轮升级：分模块动态切真 + Multipart 上传/拍题 OCR + DataStore 秒开缓存

> 最后更新：2026-12-19 · 负责会话：**窗口 A（数据底层专场）**  
> 严格边界：仅修改 `model/`、`data/` 与 `app/src/test/`，未改动 `ui/` 与 `MindNook-src`。

### 1. 本次改动与新建文件清单
- **分模块切真 + 动态持久化联调配置**：
  - `data/AppConfig.kt`：升级为持久化 `RuntimeConfigSnapshot`（`SharedPreferencesConfigStorage`，重启不丢失），支持 `baseUrl`（默认 `https://mindnook.cn/api/`，可随时改局域网地址）、`useRealBackend`（默认 `false`，首次启动开箱可用不白屏）与 `useMockCommunity = true`（社区默认保留高质量本地假数据）；向下兼容 `USE_MOCK_DATA` 与 `MockScenario`。
  - `data/network/ApiClientFactory.kt`：`MindNookNetworkClient` 自动监听 `AppConfig` 变更，修改 `baseUrl` 后即时重建 Retrofit 与 `SseResumeClient`（共享同一持久化 `PersistentCookieJar`）。
- **真实文件上传、拍题 OCR 与图片压缩**：
  - `model/CourseDocumentModels.kt`：补齐 1:1 契约 `OcrMode`、`OcrBlock`、`OcrPreview`。
  - `data/network/MindNookApiService.kt`：补齐 `POST ocr/preview?mode=fast|vision` 与 `POST documents/upload`（`ai_enhance`）。
  - `data/network/MultipartUploadHelper.kt`（新建）：上传前严格校验文件存在性与体积 `≤ 10MB`，超限返回明确中文错误（`413 / FILE_TOO_LARGE`）。
  - `data/media/ImageCompressor.kt`（新建）：后台协程（`Dispatchers.IO`）将拍题图片等比缩放并迭代压缩至 `≤ 1MB` JPEG 临时文件。
- **秒开轻量本地缓存（DataStore JSON）**：
  - `data/cache/LocalDataCache.kt`（新建）：基于 Jetpack DataStore Preferences + Kotlinx Serialization JSON 持久化缓存「课程列表」与「错题归档」。
  - `data/mock/MockDesignFixtures.kt`：为 `SubjectArchiveGroup`、`ArchivedWeakQuestion`、`ExamCarelessReminder`、`CommunityMaterialItem` 补充 `@Serializable`。
  - `data/mock/MockMindNookDataSource.kt` & `data/repository/MindNookRepository.kt`：接入动态分模块开关、上传/OCR 与秒开缓存流，提供 `MindNookRepositoryImpl.create(context)` 一键初始化工厂。
- **新增单元测试（`app/src/test/java/cn/mindnook/mobile/`）**：
  - `AppConfigAndCacheTest.kt`（分模块持久化、动态改 URL 即时重建客户端、社区独立 Mock、课程与错题归档先缓存后覆盖）
  - `UploadAndCompressorTest.kt`（图片采样率/缩放尺寸/质量阶梯/1MB 直通、10MB 超限中文报错、MockWebServer 真实 Multipart 上传与 OCR 预览）

### 2. 窗口 B 接入新 Repository 方法签名清单
1. **初始化（建议在 `MainActivity.kt` 替换无参构造）**：
   - `MindNookRepositoryImpl.create(context: Context, enableLogging: Boolean = BuildConfig.DEBUG)`（自动恢复持久化的 `AppConfig`、挂载 `SharedPreferencesCookieStorage` 与 `DataStoreLocalDataCache`）。
2. **手机设置页动态联调配置**：
   - `repository.currentRuntimeConfig(): RuntimeConfigSnapshot`
   - `repository.updateRuntimeConfig(baseUrl: String? = null, useRealBackend: Boolean? = null, useMockCommunity: Boolean? = null): RuntimeConfigSnapshot`
3. **文件上传与拍题 OCR（拍题前先用 `ImageCompressor` 压缩）**：
   - `ImageCompressor.compressToJpegUnderLimit(sourceFile: File, outputDir: File): CompressedImageResult`
   - `repository.uploadDocument(file: File, subjectId: String? = null, autoClassify: Boolean = true, tags: String = ""): DataResult<DocumentItem>`
   - `repository.previewOcr(imageFile: File, mode: OcrMode = OcrMode.FAST): DataResult<OcrPreview>`
4. **秒开本地缓存流与资料社区**：
   - `repository.observeCourses(): Flow<DataResult<List<Course>>>`（先吐上次缓存秒开，后台拉新后自动覆盖缓存）
   - `repository.observeMistakeArchives(): Flow<DataResult<List<SubjectArchiveGroup>>>`（先吐上次缓存秒开，后台拉新后自动覆盖缓存）
   - `repository.listCommunityMaterials(): DataResult<List<CommunityMaterialItem>>`（独立受 `useMockCommunity` 控制）



---

## 十、窗口 B 第六轮升级：真机硬件四件套 + Markdown/LaTeX 渲染 + 可视化真后端联调面板

> 最后更新：2026-12-19 · 负责会话：**窗口 B（界面交互专场）**  
> 严格边界：仅修改 `ui/`、`MainActivity.kt`、`AndroidManifest.xml` 与 `res/xml/file_paths.xml`，未触碰 `data/network/`、`model/` 与 `MindNook-src`。

### 1. 本次新建与改动文件清单
- **真机硬件四件套（拍题/相册、真文件上传、微信/WPS 分享、原生语音）**：
  - `app/src/main/res/xml/file_paths.xml`（新建）与 `app/src/main/AndroidManifest.xml`：新增 `CAMERA` 权限、`FileProvider` 注册、`singleTask` 启动模式与 `ACTION_SEND`（`text/plain`、`image/*`、`application/pdf`）接收。
  - `ui/components/HardwareSheets.kt`（222 行，新建）：`HardwareActionBridge`、ColorOS `28.dp` 大圆角 `PhotoPickerBottomSheet`（拍照搜题 / 从相册选图）与 `IncomingShareBottomSheet`（直接向 AI 提问答疑 / 一键导入资料建课）。
  - `MainActivity.kt`（373 行）：改用 `MindNookRepositoryImpl.create(applicationContext, enableLogging = BuildConfig.DEBUG)` 初始化持久化配置/CookieJar/DataStore 缓存；完整接入 `RequestPermission` + `TakePicture` + `PickVisualMedia`（经 `ImageCompressor.compressToJpegUnderLimit` 压缩至 `≤ 1MB` 后调 `repository.previewOcr` 自动带题干进入问答页）、`OpenDocument`（调用 `repository.uploadDocument` 真实上传）、`ACTION_SEND` 系统分享与 `RecognizerIntent.ACTION_RECOGNIZE_SPEECH`（无服务时温和提示不闪退）。
- **Markdown + LaTeX 数学公式美观渲染**：
  - `ui/components/RichLearningText.kt`（385 行，新建）：轻量原生 Compose 富文本组件，支持 `**加粗**`、标题、有序/无序列表、引用块、等宽代码块（适配 C++/Python）以及常见 LaTeX 数学表达式（`\frac`、`\lim`、`\to`、`\infty`、`\int`、`\sum`、`\sqrt`、上下标等）自动美化与独立居中公式卡片。
  - 已接入 `QaChatScreen.kt`（510 行）、`LessonScreen.kt`（451 行）与 `LessonTutorSheet.kt`（192 行）；同时 `QaChatScreen` 接入 `repository.observeMistakeArchives()` 秒开缓存流与语音回填。
- **「资料」页真上传与「我的」页可视化联调面板**：
  - `ui/screens/materials/MaterialsScreen.kt`（399 行）& `ui/navigation/MindNookNav.kt`（252 行）& `ui/screens/qa/QaHomeScreen.kt`（201 行）：打通真实文件上传进度、上传后自动刷新资料列表与社区接口读取。
  - `ui/screens/profile/ProfileScreen.kt`（456 行）：在默认折叠的「开发者与联调设置」中新增「连接真实后端 / 使用本地演示数据」开关、可编辑「服务器地址（Base URL）」输入框以及一键填 `https://mindnook.cn/api/` / 局域网 IP 按钮，实时调用 `repository.updateRuntimeConfig(...)` 持久生效。

### 2. 静态 5 条红线门禁扫描结果
- 单文件 ≤ 600 行：**通过**（超限 0 个）
- 业务 UI 无硬编码黑白：**通过**（0 处）
- UI / MainActivity 未直连网络：**通过**（0 处）
- 未越界修改 `data/network/`、`model/` 与 `MindNook-src`：**通过**
- 4 态齐全：**通过**


---

## 十一、窗口 B 第七轮精修：全局锁定 OPPO Sans 字体 + ColorOS 质感细节精修

> 最后更新：2026-12-19 · 负责会话：**窗口 B（界面交互专场）**  
> 严格边界：仅修改 `ui/`（及将 `res/font/` 下含非法短横线的字体文件名规范为 Android 合法资源名 `opposans_regular.ttf` / `opposans_medium.ttf`），未触碰 `data/`、`model/` 与 `MindNook-src`。

### 1. 本次改动清单
- **全局锁定 OPPO Sans 字体**：
  - `res/font/`：将 `opposans-regular.ttf` / `opposans-medium.ttf` 规范命名为 `opposans_regular.ttf` / `opposans_medium.ttf`（避免 AAPT2 因短横线报错）。
  - `ui/theme/Type.kt`（153 行）：构建 `MindNookFontFamily` 并绑定到全部 15 个 `MaterialTheme.typography` 文本槽位与 `EditorialBodyStyle`，保持大标题 `24.sp/32.sp`、区块小标题 `17.sp/24.sp`、正文 `15.sp/25.sp`、次要标签 `12.5.sp` 与 `tnum` 等宽数字。
- **ColorOS 三层文字灰阶与轻盈按压手感**：
  - `ui/theme/Color.kt`（145 行）：细化三层灰阶——日间主标题 `#1A1D21`、正文 `#2C313A`（`textBody`）、辅助说明 `#86909C`（夜间对应 `#F3F5F8` / `#D5DAE3` / `#8E95A3`）。
  - `ui/components/MasteryComponents.kt`（253 行）：新增 `Modifier.pressScaleClickable`（按下轻缩至 `0.97f`，松手 `Spring.DampingRatioNoBouncy` 弹簧回弹）。
  - `QaHomeScreen.kt`、`CoursesScreen.kt`、`MaterialsScreen.kt`、`LessonScreen.kt`、`LessonTutorSheet.kt`、`QaChatScreen.kt`、`RichLearningText.kt`：核心可点击卡片接入 `pressScaleClickable`，统一 `22.dp–24.dp` 无边框大圆角、`18.dp–20.dp` 充沛内边距与 `16.dp–20.dp` 模块间距，正文统一切换为 `colors.textBody`。

### 2. 静态红线门禁结果
- 单文件 ≤ 600 行：**通过**（0 个超限）
- 业务 UI 无硬编码黑白：**通过**（0 处）
- UI / MainActivity 未直连网络：**通过**（0 处）
- 未越界修改 `data/`、`model/` 与 `MindNook-src`：**通过**


---

## 十二、窗口 B 第八轮专项升级：全局字体根治 + 首页轻模块 + 深度连贯课堂 + 通关评估 + 自由画像 + 社区搜索

> 最后更新：2026-12-19 · 负责会话：**窗口 B（界面交互专场）**  
> 严格边界：仅修改 Android 端 `ui/` 与 `MainActivity.kt`（本地偏好存储），未改动 `data/network/`、`model/` 与 `backend/`。

### 1. 本次新建与改动文件清单
- **全局 OPPO Sans 字体根治与本地学习偏好持久化**：
  - `ui/theme/Type.kt`（163 行）：统一定义 `OppoSansFontFamily` 绑定 `R.font.opposans_regular` / `R.font.opposans_medium`，覆盖全部 15 个 Typography 槽位与 `EditorialBodyStyle`；正文护眼排版精修为 `15.5.sp` / 行高 `27.sp` / 字间距 `0.3.sp`。
  - `ui/theme/Theme.kt`（124 行）：在 `MaterialTheme` 内部通过 `ProvideTextStyle(MindNookTypography.bodyLarge.copy(...))` 强制覆写 `LocalTextStyle`，根治未显式传 `style` 的文本回退手机系统花体的问题。
  - `ui/state/LocalLearningPrefs.kt`（133 行，新建）& `MainActivity.kt`（375 行）：基于 `SharedPreferences` + `StateFlow` 持久化保存最近学习章节、已学完章节、默认课程讲解要求、自定义画像标签及个性化补充说明，并自动组装个人偏好上下文注入问答与随堂提问。
- **首页（问答 Tab）去空旷**：
  - `ui/screens/qa/QaHomeScreen.kt`（315 行）& `ui/navigation/MindNookNav.kt`（259 行）：两张主卡下方新增单行紧凑白卡「继续学习卡」（直达上次章节）与「快捷起步」3 个可点击提问胶囊（点击直接带入问题进入问答页）。
- **课程讲解页深度与连贯体验升级**：
  - `ui/screens/lesson/LessonCatalogData.kt`（483 行，新建）：扩充英语（语法/单词/作文）、高数（极限与连续/洛必达法则/中值定理）、C++（指针/面向对象/STL）全 9 章独立深度讲义（含核心直觉、规则边界、≥2 道逐行拆解例题、高频踩坑与不剧透随堂自测）及前后章节链。
  - `ui/screens/lesson/LessonRequirementSheet.kt`（252 行，新建）：开讲前「这节课你想怎么听？」底部弹窗（快捷偏好 + 自由输入）、跨会话记忆确认卡片 `LessonRequirementReuseBanner`（`继续沿用` / `重新修改`）与 `WorkedExampleCard`。
  - `ui/screens/lesson/LessonScreen.kt`（536 行）& `LessonTutorSheet.kt`（195 行）：接入顶栏「讲解要求」入口、顶部记忆询问/定制条、完成自测标记「已学完 ✓」、底部「← 上一章 / 下一章：xxx →」连贯导航栏，随堂提问自动携带个人画像与讲解要求上下文。
- **课程列表页「目标通关评估卡」**：
  - `ui/screens/courses/GoalAssessmentCard.kt`（212 行，新建）& `CoursesScreen.kt`（370 行）：严格基于已学章节、错题归档与六档掌握度动态展示英语（CET-6 等各阶段）/ 高数 / C++ 的目标通关评估与分项能力状态，绝不虚构百分比；已完成章节显示「已学完 ✓」。
- **「我的学习画像」自由修改升级**：
  - `ui/screens/qa/LearnerPortraitSheet.kt`（401 行，新建）& `QaDrawers.kt`（224 行）& `QaChatScreen.kt`（512 行）：近期学习目标 / 偏好讲解风格 / 当前薄弱点均支持 `+ 自定义` 新增与点 `×` 删除；新增「我的个性化补充说明」多行自由输入框与「默认课程讲解要求」直接编辑/清空；问答发消息自动注入个人画像上下文。
- **资料页搜索筛选与等高对齐**：
  - `ui/screens/materials/MaterialsScreen.kt`（556 行）：资料社区顶部新增 ColorOS 胶囊搜索框（支持按标题/学科/知识点/作者实时过滤与一键清空 `×`）+ 学科筛选胶囊 + 友好空态；修复「我的资料」两按钮不等高问题，统一单行「上传 PDF」与「拍照入库」`46.dp` 等高对齐。

### 2. 编译与门禁验证结果
- **Gradle 编译检查**：`.\gradlew.bat compileDebugKotlin` **BUILD SUCCESSFUL**（Exit Code 0，0 编译错误）。
- **静态红线门禁**：单文件 ≤ 600 行（0 个超限）、业务 UI 硬编码黑白 0 处、UI 未直连网络 0 处、未改动 `backend/` 与 `data/network/`。


---

## 十三、窗口 B 交接总览（新会话速查 · 2026-12-21）

### 1. 当前线上架构与已完成页面（4 Tab + OPPO ColorOS 水生视觉）
- **底部 4 Tab 极简架构**（`ui/navigation/MindNookNav.kt`）：`问答` / `课程` / `资料` / `我的`（透明指示器，水生蓝 `#1677FF` 选中态，弹簧阻尼切换动效）。
- **Tab 1 · 问答（`ui/screens/qa/`）**：
  - `QaHomeScreen.kt`：极简问候 +「拍照答疑 / 课程学习」24.dp 双白卡（带 `0.97f` 按压回弹）+「继续学习卡」（直达上次章节）+「快捷起步」3 个提问胶囊。
  - `QaChatScreen.kt` & `QaDrawers.kt` & `LearnerPortraitSheet.kt`：左上角 `☰` 左右双栏「错题归档」侧边栏（左 32% 浅灰竖向学科栏，右 68%「薄弱收录（不会）」与「考前提醒（粗心）」）；右上角 `👤` 自由编辑「我的学习画像」（支持 `+ 自定义` / `×` 删除目标、风格、薄弱点 + 多行个性化补充说明 + 默认讲解要求编辑）；电子书式 Markdown/LaTeX 渲染 + 归因修正标签 + 底部胶囊输入栏（`/` 技能 + 语音话筒 + 拍照相机）。
- **Tab 2 · 课程与授课（`ui/screens/courses/` & `ui/screens/lesson/`）**：
  - `CoursesScreen.kt` & `GoalAssessmentCard.kt`：学科胶囊（`大学英语 / 高等数学 / C++ / +`）、英语阶段折叠（`英语 · 当前阶段：CET-6 ▾`）、基于六档掌握度与已学章节的「目标通关评估卡」（绝不虚构百分比）、章节列表（带「已学完 ✓」状态）。
  - `LessonScreen.kt`、`LessonCatalogData.kt`、`LessonRequirementSheet.kt`、`LessonTutorSheet.kt`：英语/高数/C++ 共 9 章独立深度讲义（核心目标 → 底层逻辑 → 公式边界 → ≥2 道逐行拆解例题含独立分行选项 → 踩坑清单 → 不剧透随堂自测）、顶栏「讲解要求」与跨会话记忆确认条（`继续沿用` / `重新修改`）、底部「← 上一章 / 下一章 →」连贯导航与「有疑问？随时问老师」半屏答疑抽屉。
- **Tab 3 · 资料（`ui/screens/materials/MaterialsScreen.kt`）**：
  - 「我的资料 | 资料社区」两段切换；「上传 PDF」与「拍照入库」等高对齐并走真上传；「资料社区」支持 ColorOS 胶囊实时搜索、学科筛选与空态清空。
- **Tab 4 · 我的（`ui/screens/profile/ProfileScreen.kt`）**：
  - 账号登录/退出、我的学习画像入口、个人大模型脱敏配置、日夜主题切换；底部默认折叠的「开发者与联调设置」（支持可视化改服务器地址、`https://mindnook.cn/api/` / 局域网 IP 一键快填及真后端/本地演示切换）。
- **真机硬件四件套与富文本组件**：
  - `MainActivity.kt`、`ui/components/HardwareSheets.kt`、`res/xml/file_paths.xml`、`AndroidManifest.xml`：`FileProvider` 相机拍题 + 相册选图（`ImageCompressor` 压缩至 `≤1MB` 后走 `previewOcr`）、`OpenDocument` 真文件上传（`uploadDocument`）、微信/WPS `ACTION_SEND` 系统分享底部 Sheet、`RecognizerIntent` 原生语音识别（无服务不闪退）。
  - `ui/components/RichLearningText.kt`：原生 Markdown（标题/加粗/列表/引用/等宽代码块）+ 常见 LaTeX 数学公式美化与独立公式块。
  - `ui/state/LocalLearningPrefs.kt`：`SharedPreferences` + `StateFlow` 持久化最近学习章节、已学完章节、默认讲解要求与自由画像，自动注入问答/随堂提问上下文。

### 2. 全局字体绑定状态
- **已完全锁定 OPPO Sans，无漏绑**：
  - `app/src/main/res/font/opposans_regular.ttf` 与 `opposans_medium.ttf`（已规范下划线命名，AAPT2 编译通过）。
  - `ui/theme/Type.kt` 将 `OppoSansFontFamily` 绑定到全部 15 个 `MaterialTheme.typography` 槽位与 `EditorialBodyStyle`（护眼正文 `15.5.sp` / 行高 `27.sp` / 字间距 `0.3.sp` / 等宽数字 `tnum`）。
  - `ui/theme/Theme.kt` 通过 `ProvideTextStyle(MindNookTypography.bodyLarge.copy(...))` 强制覆写 `LocalTextStyle`，杜绝未显式传 `style` 的文本回退手机系统花体。

### 3. 本会话涉及的 `ui/`、`res/` 及入口文件清单
- **入口与清单**：`MainActivity.kt`、`AndroidManifest.xml`、`res/xml/file_paths.xml`、`res/values/themes.xml`、`res/values/colors.xml`、`res/values-night/colors.xml`、`res/font/opposans_regular.ttf`、`res/font/opposans_medium.ttf`
- **主题与状态**：`ui/theme/Color.kt`、`ui/theme/Type.kt`、`ui/theme/Theme.kt`、`ui/state/LocalLearningPrefs.kt`
- **通用组件**：`ui/components/DataStateView.kt`、`ui/components/MasteryComponents.kt`、`ui/components/DrillCardView.kt`、`ui/components/CitationQuoteSheet.kt`、`ui/components/HardwareSheets.kt`、`ui/components/RichLearningText.kt`
- **导航与业务页**：`ui/navigation/MindNookNav.kt`、`ui/screens/qa/QaHomeScreen.kt`、`ui/screens/qa/QaChatScreen.kt`、`ui/screens/qa/QaDrawers.kt`、`ui/screens/qa/LearnerPortraitSheet.kt`、`ui/screens/courses/CoursesScreen.kt`、`ui/screens/courses/CoursesViewModel.kt`、`ui/screens/courses/GoalAssessmentCard.kt`、`ui/screens/lesson/LessonScreen.kt`、`ui/screens/lesson/LessonCatalogData.kt`、`ui/screens/lesson/LessonRequirementSheet.kt`、`ui/screens/lesson/LessonTutorSheet.kt`、`ui/screens/materials/MaterialsScreen.kt`、`ui/screens/profile/ProfileScreen.kt`、`ui/screens/onboarding/OnboardingScreen.kt`、`ui/screens/chat/ChatViewModel.kt`、`ui/screens/chat/ChatDrawers.kt`

### 4. 已知小问题与新会话接手建议
1. **1 处无害弃用警告**：`ui/components/DataStateView.kt:119` 中 `Icons.Outlined.MenuBook` 提示 deprecated，新会话可顺手替换为 `Icons.AutoMirrored.Outlined.MenuBook`。
2. **早期版本遗留页面待清理**：首版 3 Tab 时期建立的 `ui/screens/home/*`、`ui/screens/report/*`、`ui/screens/chat/ChatScreen.kt`、`ui/screens/courses/PracticeDrillScreen.kt`、`ui/screens/lesson/LessonComponents.kt`、`ui/screens/tasks/TasksSheet.kt` 当前未被 4 Tab 主路由引用（保留在仓库中不影响编译），确认不再复用后可在新会话统一清理瘦身。
3. **真后端联调接入点**：当前默认 `useRealBackend = false` 开箱可用；新会话联调真实后端时，重点验证：①「我的」页账号真实登录弹窗（目前仅演示一键退出/重登）；② 真实后端动态课程章节接口替换 `LessonCatalogData` 本地 9 章讲义；③ 真机测试微信/WPS 分享、相机拍题 OCR 与 SSE 流式回复渲染。
4. **当前编译与门禁基线**：`.\gradlew.bat compileDebugKotlin` **BUILD SUCCESSFUL**（Exit Code 0），全项目单文件严格 `≤ 600` 行，业务 UI 零硬编码黑白、零直连网络。


---

## 十四、窗口 B 第九轮升级：大文件瘦身 + 按学科隔离的全局学习空间（4 Tab 自动联动）

> 最后更新：2026-12-21 · 负责会话：**窗口 B（界面交互专场）**  
> 严格边界：仅修改 Android 端 `ui/` 与 `MainActivity.kt`，未触碰 `model/`、`data/network/`、`backend/` 及桌面端代码。

### 1. 本次清理、新建与修改文件清单（含行数）
- **历史冗余清理（全项目 0 引用确认后删除）**：
  - 删除旧版 3 Tab 遗留文件 9 个（`ui/screens/home/*`、`ui/screens/report/*`、`ui/screens/tasks/TasksSheet.kt`、`ui/screens/chat/ChatScreen.kt`、`ui/screens/courses/PracticeDrillScreen.kt`、`ui/screens/lesson/LessonComponents.kt`），并修复 `ui/components/DataStateView.kt`（261 行）中 `Icons.AutoMirrored.Outlined.MenuBook` 弃用警告。
- **全局学科学习空间状态与公共组件**：
  - `ui/state/LocalLearningPrefs.kt`（302 行，修改）：新增可持久化 `SubjectSpace`（默认包含 `高等数学`、`大学英语`、`C++`，支持 `+ 新建学科空间`、持久化当前激活空间、按学科隔离的目标/薄弱点及上传文档归属映射）。
  - `ui/components/SubjectSpaceSwitcher.kt`（304 行，新建）：ColorOS 极简圆角胶囊切换器 + `28.dp` 底部空间切换与新建弹窗。
- **大文件拆分与 4 Tab 联动**：
  - `ui/screens/lesson/LessonSectionCards.kt`（261 行，新建）& `ui/screens/lesson/LessonScreen.kt`（336 行，修改）& `ui/screens/lesson/LessonCatalogData.kt`（484 行，修改）：拆分课堂区块，自定义空白学科返回空章节。
  - `ui/screens/materials/MyMaterialsTab.kt`（309 行，新建）、`ui/screens/materials/MaterialsCommunityTab.kt`（319 行，新建）& `ui/screens/materials/MaterialsScreen.kt`（173 行，修改）：「我的资料」默认按当前学科过滤（右上角留「全部学科」兜底开关），「资料社区」自动置顶当前学科资料并与搜索框协同。
  - `ui/screens/qa/QaChatComponents.kt`（288 行，新建）、`ui/screens/qa/QaChatScreen.kt`（306 行，修改）、`ui/screens/qa/QaHomeScreen.kt`（411 行，修改）& `ui/screens/qa/QaDrawers.kt`（276 行，修改）：接入顶部 `SubjectSpaceSwitcher`、本学科资料数轻提示、动态学科上下文注入与错题归档自动定位。
  - `ui/screens/courses/CoursesScreen.kt`（348 行，修改）：删除顶部重复学科药丸排，统一由 `SubjectSpaceSwitcher` 切换；空白自定义空间展示友好空态引导。
  - `ui/screens/profile/ProfileDevSettingsCard.kt`（194 行，新建）、`ui/screens/profile/ProfileScreen.kt`（314 行，修改）& `ui/screens/qa/LearnerPortraitSheet.kt`（469 行，修改）：「我的学习画像」清晰区分「当前学科专属（目标与薄弱点）」与「通用讲解偏好」，随当前空间自动切换；账号、大模型与外观保持全局共享。
  - `ui/navigation/MindNookNav.kt`（262 行，修改）& `MainActivity.kt`（377 行，修改）：同步路由传参，文档上传自动绑定当前学科空间。

### 2. 编译与门禁检查结果
- **Gradle 编译**：`.\gradlew.bat assembleDebug` **BUILD SUCCESSFUL**（0 报错，0 Kotlin 编译警告）。
- **静态红线**：全项目活跃 UI 文件均 `≤ 600` 行（最长为讲义静态数据 `LessonCatalogData.kt` 484 行，业务组件全部 `≤ 469` 行）；零硬编码黑白、零直连 OkHttp、全局 OPPO Sans 字体保持完整。


---

## 十五、窗口 B 第十轮重构：NotebookLM 风格「笔记本工作台」核心架构落地

> 最后更新：2026-12-21 · 负责会话：**窗口 B（界面交互专场）**  
> 严格边界：仅修改 Android 端 `ui/` 与 `MainActivity.kt`，未触碰 `model/`、`data/network/`、`backend/` 及桌面端代码。

### 1. 本次新建、修改与清理文件清单（含行数）
- **笔记本数据与持久化层**：
  - `ui/state/NotebookModels.kt`（185 行，新建）：定义默认 3 本笔记本（《高等数学 · 期末冲刺》《大学英语 · CET-6》《C++ 程序设计》）、可勾选 `NotebookSourceItem`（含页码与原文摘录）及 `NotebookNoteItem`。
  - `ui/state/LocalLearningPrefs.kt`（368 行，修改）：持久化笔记本列表、来源列表及勾选态、保存的笔记、已学完章节及分笔记本学习画像。
- **一级 3 Tab 导航与首页 / 发现页**：
  - `ui/navigation/MindNookNav.kt`（264 行，重构）：一级精简为 3 个底部 Tab（`笔记本` / `发现` / `我的`）；二级全屏 `NotebookWorkspace`（隐藏底部 3 Tab）及 `Lesson` 返回联动。
  - `ui/screens/notebook/NotebookShelfScreen.kt`（407 行，新建）：主首页「我的笔记本」+ 右上角 `+ 新建` 底部弹窗 + 紧凑「快捷拍照答疑」卡 + 大圆角纯白笔记本卡片列表（真实 6 档掌握度胶囊 + `来源 · 课程 · 笔记` 摘要）。
  - `ui/screens/discover/DiscoverScreen.kt`（381 行，新建）：搜索与学科筛选 + 点击「收入笔记本」弹出「收入哪本笔记本？」选择框，直接加入目标笔记本来源。
- **二级全屏「单本笔记本工作台」**：
  - `ui/screens/notebook/NotebookWorkspaceScreen.kt`（222 行，新建）：全屏顶栏（`← 返回` + 笔记本名 + `👤 画像`）+ 极简 3 段式切换栏（`来源` ｜ `对话` ｜ `笔记与课程`）。
  - `ui/screens/notebook/NotebookSourcesTab.kt`（265 行，新建）：等高双按钮（`上传 PDF` / `拍照入库`）+ `已勾选 X/Y 份作为 AI 参考范围` + `全选/取消全选` + 每项左侧 Checkbox。
  - `ui/screens/notebook/NotebookChatTab.kt`（398 行，新建）：顶部「仅基于已勾选的 X 份来源回答」轻状态条（点击跳转「来源」）+ 可点击 `[1]` `[2]` 引用胶囊弹 `CitationQuoteSheet` + 每条 AI 回复下方「存入笔记」按钮 + 胶囊输入栏与不剧透刷题卡。
  - `ui/screens/notebook/NotebookNotesCoursesTab.kt`（384 行，新建）：顶部「目标通关评估卡」+ 精讲课程列表（直达 `LessonScreen`）+ 我的笔记（查看/删除）+ 错题与考前提醒（点击带入对话重学）。
  - `ui/components/CitationQuoteSheet.kt`（111 行，微调）：统一为 ColorOS `28.dp` 大圆角无边框弹窗风格。
  - `MainActivity.kt`（384 行，修改）：上传 PDF/文件后自动写入当前激活笔记本的「来源」列表。
- **旧顶层导航清理**：
  - 安全删除已无活跃引用的旧 4 Tab 顶层文件 8 个（`QaHomeScreen.kt`、`QaChatScreen.kt`、`QaDrawers.kt`、`CoursesScreen.kt`、`CoursesViewModel.kt`、`MaterialsScreen.kt`、`MyMaterialsTab.kt`、`MaterialsCommunityTab.kt` 及空目录 `ui/screens/materials/`）。

### 2. 编译与门禁检查结果
- **Gradle 编译**：`.\gradlew.bat assembleDebug` **BUILD SUCCESSFUL**（0 报错，0 Kotlin 编译警告）。
- **静态红线**：全项目活跃 UI 文件均 `≤ 600` 行（最长 `LessonCatalogData.kt` 484 行，所有新建笔记本页面 `≤ 407` 行）；零硬编码黑白、零直连 OkHttp、全局 OPPO Sans 字体完整生效。


---

## 十六、窗口 B 第十一轮精修：品牌回归 + 1 步切章 + 断点续读 + ColorOS 旗舰视觉拔高

> 最后更新：2026-12-21 · 负责会话：**窗口 B（界面交互专场）**  
> 严格边界：仅修改 Android 端 `ui/`，未触碰 `model/`、`data/`、`backend/` 及桌面端代码。

### 1. 本次新建与修改文件清单（含行数）
- **ColorOS 旗舰色板与排版对比度**：
  - `ui/theme/Color.kt`（167 行）& `ui/theme/Type.kt`（163 行）：背景切换为清透浅灰 `#F4F6F9`、柔光描边 `#E9EDF2`、主标题深墨黑 `#111827`、柔和辅助灰 `#6B7280`；新增学科克制主题色映射 `subjectAccent(...)`（高数蓝 `#1677FF` / 英语青翠绿 `#10B981` / C++ 靛蓝紫 `#6366F1`）；拉开卡片标题 `16.5.sp` 与正文 `15.sp/25.sp` 梯度。
- **章节与阅读滚动进度双持久化**：
  - `ui/state/NotebookModels.kt`（193 行）& `ui/state/LocalLearningPrefs.kt`（436 行）：新增 `ChapterReadProgress`，持久化每本笔记本的 `lastChapterId` 及每章的 `scrollIndex / scrollOffset / progressFraction`。
- **任意位置 1 步切章与自动断点续读**：
  - `ui/components/ChapterPickerBottomSheet.kt`（198 行，新建）：通用章节目录底栏，展示已学完与「上次学到」标记，支持可选底部「直达本节讲义」主按钮。
  - `ui/screens/lesson/LessonScreen.kt`（456 行）：顶栏章节名升级为可点击 `第一章 ▾` 1 步切换；进入章节自动滚动恢复上次阅读位置并弹 2 秒浮层轻提示（`已回到上次阅读位置` + 可点 `回顶部`），停止滚动自动保存进度。
- **书架首页品牌与工作台 3 子视图精修**：
  - `ui/screens/notebook/NotebookShelfScreen.kt`（476 行）：恢复左上角 `MindNook` 品牌主标题 + `AI 个人学习笔记本` 副标题；笔记本封面卡配备学科专属色图标徽章、`1.dp` 柔光描边、极细 `4.dp` 圆角进度条与「上次学到」续接提示。
  - `ui/screens/notebook/NotebookWorkspaceScreen.kt`（227 行）、`NotebookChatTab.kt`（472 行）、`NotebookNotesCoursesTab.kt`（355 行）& `NotebookNotesAndMistakesViews.kt`（352 行，新建）：第 3 页签定名为 `学习` 并拆为独立 3 格胶囊子切换（`课程` ｜ `笔记` ｜ `错题本`，笔记支持精读弹窗、一键复制与删除）；「对话」页签顶栏增加 `当前章节 ▾` 胶囊与「直达本节讲义」。
  - `ui/screens/courses/GoalAssessmentCard.kt`（214 行）& `ui/screens/notebook/NotebookSourcesTab.kt`（268 行）：统一补齐 `1.dp` 柔光描边质感。

### 2. 编译与门禁检查结果
- **Gradle 编译**：`.\gradlew.bat assembleDebug` **BUILD SUCCESSFUL**（0 报错，0 Kotlin 编译警告）。
- **静态红线**：全项目活跃 UI 文件均 `≤ 600` 行（最长 `LessonCatalogData.kt` 484 行）；零硬编码黑白、零直连 OkHttp、全局 OPPO Sans 字体完整生效。


---

## 十七、窗口 B 第十二轮升级：单本笔记本「学习工坊闭环」（闪卡翻转 + 不剧透自测 + 错题一键重学）

> 最后更新：2026-12-27 · 负责会话：**窗口 B（界面交互专场）**  
> 严格边界：仅修改 Android 端 `ui/`，未触碰 `model/`、`data/`、`backend/` 及桌面端代码。

### 1. 本次新建与修改文件清单（含行数）
- **状态与持久化扩展**：
  - `ui/state/NotebookModels.kt`（215 行）& `ui/state/LocalLearningPrefs.kt`（509 行）：新增并持久化 `NotebookFlashcardItem`（每张闪卡掌握状态）与 `CustomWeakMistakeItem`（自测答错一键收入错题本）。
- **学习工坊生成器与交互组件**：
  - `ui/screens/notebook/StudioContentGenerator.kt`（292 行，新建）：按当前笔记本学科与已勾选来源生成 5 张高频考点闪卡（带来源标注）与 3 道针对性随堂自测题。
  - `ui/screens/notebook/FlashcardDeckSheet.kt`（358 行，新建）：交互式 3D 翻转「考点闪卡」背诵大底栏，正面考点提问 + 来源标注，点击翻转背面核心结论与口诀，底部 `还没熟（稍后再看）` / `已掌握 ✓` 实时持久化更新掌握进度，支持仅重刷未掌握。
  - `ui/screens/notebook/StudioSelfQuizSheet.kt`（282 行，新建）：3 题随堂自测交互底栏，严格默认折叠答案与解析绝不剧透，作答后才揭晓，答错支持「一键收入错题本」。
- **工作台闭环接入与大文件拆分**：
  - `ui/screens/notebook/NotebookNotesAndMistakesViews.kt`（463 行）：「笔记」子视图顶部新增「基于已选 X 份来源生成」轻工坊栏（`生成考前闪卡` / `生成随堂自测`，未勾选来源时温和弹窗并一键跳转「来源」页）+「考点闪卡」入口卡（含掌握进度条）。
  - `ui/screens/notebook/NotebookMistakesSubView.kt`（179 行，新建拆出）：「错题本」子视图合并展示自测收入错题、薄弱收录与考前提醒，每条卡片配备「重学 / 巩固」与「变式巩固」按钮，点击自动带上下文切至「对话」页发出一轮精讲/变式题。
  - `ui/screens/notebook/NotebookNotesCoursesTab.kt`（366 行）、`NotebookWorkspaceScreen.kt`（235 行）& `NotebookChatTab.kt`（473 行）：透传已勾选来源、闪卡、自定义错题与 `promptTriggerId`，确保同题连续重学也能稳定触发自动发消息，重学总结同样支持一键「存入笔记」。

### 2. 编译与门禁检查结果
- **Gradle 编译**：`.\gradlew.bat assembleDebug` **BUILD SUCCESSFUL**（0 报错，0 Kotlin 编译警告）。
- **深浅色语义色与红线扫描**：业务 UI **0 处硬编码颜色**（全部使用 `MindNookTheme.colors` 语义色，深浅色切换对比度清晰）、0 处系统默认字体回退、0 处直连 OkHttp；全项目活跃 UI 文件均 `≤ 600` 行（最长 `LocalLearningPrefs.kt` 509 行）。


---

## 十八、窗口 B 第十三轮升级：真后端联调 UI 补全 + 连通性自检 + 全量单元测试门禁

> 最后更新：2026-12-27 · 负责会话：**窗口 B（界面交互专场）**  
> 严格边界：仅修改 Android 端 `ui/` 与 `MindNookRepository.kt`（最小补齐 1 个连通性探测方法），未触碰 `backend/`、桌面端及原有接口协议。

### 1. 本次新建与修改文件清单（含行数）
- **数据层最小补齐**：
  - `data/repository/MindNookRepository.kt`（453 行）：新增 `testServerConnection(overrideBaseUrl)`，用于一键轻量探测 `GET auth/status` 连通性与登录态，不破坏任何原有签名与单元测试。
- **「我的」页真后端登录与连通性自检**：
  - `ui/screens/profile/ProfileLoginSheet.kt`（202 行，新建）：ColorOS `28.dp` 大圆角登录底栏，完整展示加载态、成功态与清晰中文错误提示，登录态由 `PersistentCookieJar` 自动持久化。
  - `ui/screens/profile/ProfileScreen.kt`（392 行）：支持「登录账号 / 切换账号 / 退出登录（自动清 Cookie）」；真后端未登录 (401) 或弱网时保留页面可操作性，绝不卡死。
  - `ui/screens/profile/ProfileDevSettingsCard.kt`（284 行）：新增「测试服务器连接」按钮，实时区分 `连接成功（含账号）` / `连接成功（未登录）` / `未登录 (401)` / `服务异常` / `无法连接或超时`；已复核 `app/src/debug/res/xml/network_security_config.xml` 与 `debug/AndroidManifest.xml` 均已放行局域网 HTTP 调试。
- **笔记本工作台真后端适配与降级**：
  - `ui/screens/notebook/NotebookWorkspaceScreen.kt`（340 行）：`useRealBackend = true` 时自动同步服务器文档与课程，请求失败/断网时展示带「重试连接」和「临时切回本地演示」的友好降级卡片，绝不闪退；`useRealBackend = false` 保持 100% 丝滑本地演示体验。

### 2. 全量门禁执行结果
- **单元测试（`testDebugUnitTest`）**：**17/17 全部 PASS**（`ApiErrorParserTest` 3、`AppConfigAndCacheTest` 3、`MindNookRepositoryTest` 3、`PersistentCookieJarTest` 1、`SseResumeClientTest` 3、`UploadAndCompressorTest` 4，0 失败 0 报错）。
- **编译打包（`assembleDebug`）**：**BUILD SUCCESSFUL**（0 报错、0 Kotlin 编译警告）。
- **静态 Lint（`lintDebug`）**：本机仅安装 Android Studio 自带 JBR `25.0.4.1`，AGP 内置 `lintAnalyzeDebug` 在解析 JDK 版本号 `25.0.4.1` 时抛出工具链异常（非业务代码报错），后续在 Android Studio 切换 Gradle JDK 至 17/21 即可通过。
- **600 行与红线核查**：全项目所有活跃 `.kt` 文件均 `≤ 600` 行（最大 `LocalLearningPrefs.kt` 509 行），业务 UI 0 硬编码颜色、0 直连 OkHttp、OPPO Sans 全局绑定完整。


---

## 十九、v1.0.0 最终收官交付与 APK 导出记录

> 最后更新：2026-12-27 · 版本：**v1.0.0** · 状态：**可分发安装包已导出**

### 1. 本次收官改动清单
- **应用门面与图标**：
  - `app/build.gradle.kts`：`versionName` 升级为 `"1.0.0"`。
  - `app/src/main/res/values/strings.xml`（新建）：`app_name = MindNook`。
  - `app/src/main/res/drawable/ic_launcher_background.xml`、`ic_launcher_foreground.xml`、`app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`、`ic_launcher_round.xml`（新建）：ColorOS 清透蓝渐变圆底 + 简约纯白展开书页与书签 Adaptive Icon。
  - `app/src/main/AndroidManifest.xml`：绑定 `@string/app_name`、`@mipmap/ic_launcher`、`@mipmap/ic_launcher_round`。
- **安全与稳定性复核**：
  - 全局扫描 0 处硬编码 API Key / Bearer Token / 私密凭据；默认 `useRealBackend = false` 开箱即用，支持一键切真后端与断网降级回退；全项目所有活跃 `.kt` 文件均 `≤ 600` 行（最大 `LocalLearningPrefs.kt` 509 行）。

### 2. 最终门禁与 APK 产物
- **全量构建（`.\gradlew.bat clean testDebugUnitTest assembleDebug`）**：**BUILD SUCCESSFUL**（0 报错、0 Kotlin 编译警告）。
- **单元测试**：**17/17 PASS**（0 failures, 0 errors, 0 skipped）。
- **Lint（`lintDebug`）**：因本机仅装 Android Studio 自带 JBR `25.0.4.1`，AGP Lint 解析器存在 JDK 25 版本号兼容异常（非业务代码报错）；在 Android Studio 切换 Gradle JDK 为 17/21 即可跑通。
- **可分发 APK**：`C:\Users\xuzixuan\.gemini\antigravity\scratch\MindNook-Android\release-apk\MindNook-v1.0.0.apk`（**30.15 MB** / 31,610,355 字节）。


---

## 二十、最终交接总览（供新会话无缝接手 · 2026-12-27）

> 本次交接覆盖第 4 轮收官后的全部旗舰精修、极简减法与对话隔离修复；未触碰 `backend/` 与桌面端代码。

### 1. 当前核心架构与最新落地模块
- **一级 3 Tab + 全屏工作台（`ui/navigation/MindNookNav.kt`）**：
  - 底部 3 Tab：`笔记本`（`NotebookShelfScreen.kt`） / `发现`（`DiscoverScreen.kt`） / `我的`（`ProfileScreen.kt`），全站统一 `Icons.Rounded.*` 图标、ColorOS 浅灰底 `#F4F6F9` + `22dp` 柔光描边白卡 + 全局 OPPO Sans 字体。
  - **首页书架瘦身（`NotebookShelfScreen.kt`，425 行）**：左上角 `MindNook` 品牌头 + 右上角 `+ 新建`；右下角清透蓝圆形相机 FAB 直达独立拍题页；每张笔记本卡片精简为 3 层（学科图标 + `17sp` 标题 + 一行副标题 + `4dp` 进度条），仅最近打开那本带顶部冰蓝微渐变与 `最近` 轻标注。
  - **单本笔记本工作台（`NotebookWorkspaceScreen.kt`）**：全屏 3 段页签 `来源` ｜ `对话` ｜ `学习`（均带 `AnimatedContent` 淡入微移过渡）；`学习` 页签拆分为 `课程` ｜ `笔记` ｜ `错题本` 3 个独立子视图，集成「基于已选来源生成」工坊栏、3D 翻转 `FlashcardDeckSheet.kt`、不剧透 3 题 `StudioSelfQuizSheet.kt`、顶栏 1 步切章 `ChapterPickerBottomSheet.kt` 及 `LessonScreen.kt` 滚动位置断点续读。
- **独立纯净 AI 拍题答疑页（`ui/screens/qa/StandalonePhotoQaScreen.kt`，471 行）**：
  - 极简顶栏（`← 返回` / `AI 拍题答疑` / `新对话`），无任何笔记本来源或章节元素；不强制归类进任何笔记本，每条 AI 回复下方仅提供可选 `收入笔记本 ▾` 按钮；已优化 `MockMindNookDataSource.kt` 去除机械复读开头。
- **极简净化后的「我的」页（`ui/screens/profile/ProfileScreen.kt`）**：
  - 移除主界面大模型配置卡片与外露联调面板，仅保留 **账号卡片（含真后端登录底栏 `ProfileLoginSheet.kt`）** + **常用设置卡（学习画像、日夜主题）** + **底部 `MindNook v1.0.0`**；连续点击版本号 **5 次** 弹出隐藏的开发者与联调设置底栏（含真后端开关、Base URL 编辑与 `测试服务器连接`）。
- **对话按 `notebookId` 物理隔离 & 真后端流式链路（`ChatViewModel.kt` & `NotebookChatTab.kt`）**：
  - `ChatViewModel` 改为 `messagesByNotebook: StateFlow<Map<String, List<ChatMessage>>>`，不同笔记本彻底隔离不串台；无历史时展示各学科专属空对话欢迎态与 2 个快捷提问胶囊；已去除输入框上方重复提示并增大底部内边距防裁切。
  - `useRealBackend = true` 时，「单本笔记本对话」与「独立 AI 拍题答疑页」均先解析真实后端可用 `sessionId` 再走 `repository.streamChatMessage(...)` 真实 SSE 流式问答，并传递当前学科上下文与已勾选来源 `documentIds`。
- **动效与微反馈体系（`ui/components/MotionModifiers.kt` & `MindNookFeedback.kt`）**：
  - `Modifier.bounceClick`（`0.97f` 弹性按压回弹）、`FloatingCapsuleToast`（顶部悬浮胶囊轻提示替代底部黑条）、`MindNookShimmerCard`（柔和骨架屏）、`CompletionCheckBadge`（闪卡/自测完成态弹性对勾仪式）、`MindNookBrandSplashOverlay`（`MainActivity.kt` 0.7 秒冷启动品牌过渡）。

### 2. 当前编译、单测与 APK 基线
- **编译与单测**：`.\gradlew.bat testDebugUnitTest assembleDebug` **BUILD SUCCESSFUL**（0 报错、0 Kotlin 编译警告；6 个测试类 **17/17 全部 PASS**）。
- **Lint 说明**：本机仅安装 Android Studio 自带 JBR `25.0.4.1`，AGP 内置 `lintAnalyzeDebug` 解析 JDK 25 版本号存在工具链兼容异常（非业务代码问题），切至 JDK 17/21 即可通过。
- **最新可分发 APK**：`C:\Users\xuzixuan\.gemini\antigravity\scratch\MindNook-Android\release-apk\MindNook-v1.0.0.apk`（**30.21 MB**，已同步最新修复）。

### 3. 新会话接手注意事项（600 行红线预警）
- 全项目目前 **0 个文件超过 600 行**，但以下文件已较接近红线，新会话若需继续往里加功能请**先拆分子组件**：
  1. `ui/screens/notebook/NotebookChatTab.kt`：**583 行**（距 600 行仅剩 17 行，优先拆出 `NotebookEmptyChatWelcome` / `NotebookAssistantReply`）
  2. `ui/state/LocalLearningPrefs.kt`：**509 行**
  3. `ui/screens/notebook/NotebookNotesAndMistakesViews.kt`：**487 行**
  4. `ui/screens/lesson/LessonCatalogData.kt`：**484 行**
  5. `ui/screens/qa/StandalonePhotoQaScreen.kt`：**471 行**


---

## 二十一、聚合式个人中心「我的」页重构交付（2026-12-27）

> 负责会话：窗口 B（界面交互专场） · 严格边界：仅修改 `ui/theme/Color.kt`、`ui/navigation/MindNookNav.kt` 及 `ui/screens/profile/*`，未触碰 `model/`、`data/`、`backend/` 及桌面端代码。

### 1. 本次新建与修改文件清单（含行数）
- `ui/theme/Color.kt`（206 行，修改）：新增日夜间 `reportBanner*` 语义色（深靛蓝/星夜蓝报告横幅梯度与亮色 CTA 配色），保证业务 UI 零硬编码黑白。
- `ui/screens/profile/ProfileComponents.kt`（554 行，新建）：实现 4 大视觉模块——顶部冰蓝轻氛围档案头（含右上角「主题 / 设置」10sp 快捷图标）、核心聚合卡「我的学习」（4 列彩色圆角入口 + 4 列真实数字 + 底部错题胶囊提醒条）、星夜蓝「MindNook 学期学习报告」横幅卡、「更多服务」2×4 工具网格。
- `ui/screens/profile/StudyReportSheet.kt`（367 行，新建）：「MindNook 学期学习报告」底栏，严格基于 6 档掌握度离散阶梯（绝不编造虚假百分比）、已学章节数、资料来源与待复盘错题数动态生成各科报告，支持点击直达对应笔记本巩固。
- `ui/screens/profile/ProfileAggregateSheets.kt`（572 行，新建）：承载「全部错题与考前提醒」「我的笔记」「导入资料目标笔记本选择」「意见反馈」「设置与关于（连点版本号 5 次呼出隐藏联调设置）」等真实交互底栏。
- `ui/screens/profile/ProfileScreen.kt`（505 行，重写）：串联 `LocalLearningPrefs`、错题归档、闪卡汇总（无闪卡时自动从当前笔记本勾选来源生成起步卡组）、缓存清理、真后端登录及全部跳转回调。
- `ui/navigation/MindNookNav.kt`（308 行，修改）：向 `ProfileScreen` 接通 `hardware`、`onOpenNotebook`、`onOpenPhotoQa`、`onOpenDiscover`、`onShowToast` 完整回调链路。

### 2. 编译、单测、红线与 APK 门禁结果
- **编译与单测**：`.\gradlew.bat testDebugUnitTest assembleDebug` **BUILD SUCCESSFUL**（0 报错、0 Kotlin 警告，单元测试全绿）。
- **静态红线**：全项目活跃 `.kt` 文件 **0 个超过 600 行**，业务 UI **0 处硬编码黑白**、**0 处直连 OkHttp**，全局 OPPO Sans 字体与深浅色主题完整适配。
- **最新 APK**：`release-apk/MindNook-v1.0.0.apk` 已同步更新。
