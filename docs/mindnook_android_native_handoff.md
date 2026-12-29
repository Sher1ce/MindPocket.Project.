# MindNook 原生安卓端移交开发包（Native Android Handoff）

> **致移动端开发同学 & 你的 Coding Agent**：  
> 本文档整合了 MindNook 的**产品定位与未来开发路线图**、**项目级 `AGENTS.md` 核心规范**、**视觉色板与交互规范**，以及**FastAPI 后端真实 API / SSE 契约**。请每次开工前先将本文档提供给你的 AI 助手阅读，确保双端（Windows `.exe` 桌面端 + 原生 Android 端）产品理念、视觉语言与接口契约完全一致。

---

## 一、产品定位与核心路线（R1 → R4 摘要）

### 1. 一句话定位
**MindNook 是面向大学生的 AI 私人导师**：根据课程资料与真实学习证据，决定今天学什么、怎么教，持续验证是否真正学会，并随着学生的进步不断修正判断。

### 2. 核心设计哲学
- **唯一闭环**：`30 秒建档 → 传课程资料 → 诊断起点 → 今日计划 → 针对性讲解 → 独立练习与错因归因 → 更新六档掌握度 → 延迟复测 → 调整下一步`。
- **一切工具皆为教学服务，自动化优先**：小问题快问/拍题快进快出，系统学习走建课闭环；解析、分类、归因、排期尽量在后台静默自动完成，关键方向与画像偏差保留人的一键调节权。
- **核心护城河（智慧库）**：不是普通记忆摘要，而是四类对象分治（事实证据 / 认知假设 / 当前状态 / 用户偏好）的**自管理、自迭代学习引擎**（拒绝虚假掌握，支持 AI 发现自己判错并主动验证修正）。
- **双轨学科体系**：内置精装通识学科（`高等数学`、`英语` 内含 `CET-4 / CET-6 / 考研 / 雅思 / 托福` 轨道、`程序设计`）+ 自定义专业课支持模块化排版。

### 3. 四阶段迭代节奏（本地闭关开发，验收后统一上线）
| 阶段 | 主题 | 移动端需要配合的重点 |
| :--- | :--- | :--- |
| **R1** | AI 松绑、`/` 统一技能、会话批量管理 | 对接统一 `/` 技能（`skill / skill_args`）、极简单行输入栏、会话多选批量删/归档与 5 秒撤销 |
| **R2** | 4 步冷启动建档 + 个性化新首页 | 落地 4 步点选建档、3 主 Tab 导航（`今天学什么 / 我的课程 / 学习报告`）、对接 `GET /api/home` 与 `TodayIntent` |
| **R3** | 智慧库自管理/自迭代 + 全环节接入 | 展示认知演化时间线、判断依据证据抽屉、画像手动调节阀（难度/目标/划掉过时薄弱点） |
| **R4** | 动态 RAG、PDF 高亮与真机验收 | 会话中途改绑资料与来源剔除、PDF 原文页高亮、系统分享/拍题/复习推送全链路真机验收 |

---

## 二、团队分工与 AI 协同铁律（源自 `AGENTS.md`）

### 1. 角色与物理隔离（消灭 Git 冲突）
- **总负责人（统筹 + 后端 + Windows `.exe` 桌面端）**：负责 `backend/`、桌面端 UI、数据模型、接口契约拍板与 `main` 分支合并。
- **移动端主力（你）**：负责独立原生 Android 工程（推荐 **Kotlin + Jetpack Compose + Material 3 + OkHttp/Retrofit**），**彻底放弃旧 Capacitor WebView 套壳**，直接消费 FastAPI REST + SSE 接口。
- **协作红线**：
  - 原生安卓工程独立存放，**不要擅自修改 `backend/` 或桌面端 `frontend/` 代码**；
  - 若需要新接口、新字段或发现接口 Bug，在群内或 GitHub Issue 提出，由总负责人统一更新后端与契约；后端未就绪前，请先按本文档第四节的预期契约用本地 Mock 数据并行开发 UI。

### 2. 项目级核心铁律（任何客户端与 AI 均须遵守）
1. **答案不剧透**：讲解、检查点、考试进行中**绝不提前展示答案、解析或评分锚点**，必须由用户显式触发揭晓。
2. **证据说话**：六档掌握度（`没接触过 → 见过 → 能跟做 → 能独立做 → 熟练稳定 → 能讲明白`）仅由后端真实独立作答/跨日复测推进；**前端/移动端绝不可用自评分数虚构掌握度百分比**。
3. **不编造、可溯源**：引用 `[1]` 必须对应后端返回的真实 `document_id / page / chunk_id / quote`；接口失败或空数据时明确区分「未建档 / 无资料 / 网络错误」，绝不把报错伪装成“今天没有任务”。
4. **隐私与仓库安全**：严禁把任何 API Key、`.env`、本地数据库、签名 keystore 密钥提交进 Git。
5. **代码克制与可维护**：单文件尽量控制在 **600 行以内**（超过应拆分 ViewModel / Component / Repository）；**未验证不宣称完成**（每次交付需附真机/模拟器可复现截图或测试日志）。

---

## 三、统一视觉规范（书院纸墨 × 矿物色阶）

请直接在 Jetpack Compose `ColorScheme` 中映射以下双主题 Token，**禁止硬编码黑/白或刺眼亮色**，普通列表优先采用 **`1dp` 细分割线去卡片墙**，仅焦点卡与输入框使用纯白/抬升表面与轻边框：

| 语义角色 | Paper（日间纸墨） | Night（夜间暖炭） | 使用场景 |
| :--- | :--- | :--- | :--- |
| **主画布（Canvas）** | `#FAF9F6` | `#141413` | 页面背景 |
| **导航栏 / 轨道（Rail）** | `#F1EFE9` | `#10100F` | 底部栏 / 抽屉 / 次级背景 |
| **辅助面板（Subtle）** | `#F7F5F0` | `#121211` | 画像摘要、辅助信息区 |
| **焦点卡 / 输入框（Card）** | `#FFFFFF` | `#1C1B19` | 主建议卡、审批卡、输入框 |
| **细分割线（Border）** | `#E5E1D8` | `#2A2926` | 列表分割线、卡片 1dp 描边 |
| **正文 / 次要文字** | `#1F1E1B` / `#6B665E` | `#ECEAE4` / `#9E9A90` | 主标题、正文、说明文字 |
| **松烟黛青（Primary）** | `#1E4E68`（浅底 `#E5E9EC`） | `#68A8C8`（浅底 `#1E2C34`） | 唯一主按钮、激活态 Tab、进度条、引用角标 |
| **朱砂印泥（Alert/Focus）** | `#B84A39`（浅底 `#F9EAE7`） | `#E07A68`（浅底 `#2F1D1A`） | 待审批焦点、薄弱点/错题标红、冲突提示 |
| **竹石青（Growth/Pass）** | `#2F6B57`（浅底 `#EAF2EE`） | `#64B596`（浅底 `#1B2B25`） | 掌握度跃迁（如「能独立做」）、复测通过 |
| **秋香琥珀（In-Progress）** | `#A67228`（浅底 `#F7F0E2`） | `#D9A654`（浅底 `#2E261A`） | 备考倒计时、「能跟做」状态、学科区分 |

- **排版与动效纪律**：数字/页码/倒计时统一等宽数字（`fontFeatureSettings = "tnum"`）；不做花哨满屏入场动画，把动效集中在**掌握度跃迁推进（`能跟做 [琥珀] → 能独立做 [竹石青]`）**、分段器滑动指示与按钮按压反馈（`150–220ms`）。
- **移动端主导航**：底部 3 主 Tab——**`今天学什么`** / **`我的课程`** / **`学习报告`**；顶栏或快捷入口提供 **`自由对话`**、**`拍题`** 与 **`后台任务`** 徽章。

---

## 四、后端真实接口与 SSE 契约速查（前缀 `/api`）

> 生产基准地址：`https://mindnook.cn/api`（本地联调时改为局域网 IP，如 `http://192.168.x.x:8000/api`）。

### 1. 认证与账号（注意原生 CookieJar）
- `GET /api/auth/status`：检查登录态与当前用户信息
- `POST /api/auth/login` / `POST /api/auth/register` / `POST /api/auth/logout`
- `POST /api/auth/avatar` / `PATCH /api/auth/profile`
- **原生端重要提示**：当前后端会话认证基于 `HttpOnly Cookie`。OkHttp 请务必配置持久化 `CookieJar`（如基于 `SharedPreferences` / `DataStore`）；后续 R1/R2 可按需在后端补充 `Authorization: Bearer <token>` 支持。

### 2. 个人模型配置与实时探测（无站点共享 Key，全员个人 Key）
- `GET /api/system/my-llm-config` / `PUT /api/system/my-llm-config` / `DELETE /api/system/my-llm-config`
- `GET /api/system/available-models`：后端代用当前用户 Key 探测 `{base_url}/models`，返回 `{ models, current_model, base_url, source }`（绝不在客户端明文暴露已存 Key）。

### 3. 对话、SSE 流式与 Agent Harness
- 会话 CRUD：`GET/POST /api/chat/sessions`、`GET /api/chat/sessions/{id}/messages`、`PATCH/DELETE /api/chat/sessions/{id}`
- **流式对话（OkHttp EventSource）**：`POST /api/chat/sessions/{id}/messages/stream`
  - 事件类型：`stage`、`delta`、`citations`、`meta`、`wisdom`、`drills`、`actions`、`confirmation_required`、`done`、`error`
  - **断线续流**：记录服务端下发的 `turn_id` 与 `seq`，弱网断连后调 `GET /api/agent/turns/{turn_id}/stream?after={seq}` 补拉去重。
- **受控写操作与任务中心**：
  - `GET /api/workflows` / `GET /api/workflows/{workflow_id}`（统一聚合 AgentRun、建课、文档/OCR 后台任务）
  - `POST /api/agent/runs/{run_id}/confirm`（批准/取消）、`POST /api/agent/runs/{run_id}/revise`（微调参数重生成预览）、`POST /api/agent/runs/{run_id}/undo` / `retry`
- **Artifact 版本化**：`POST /api/artifacts`、`POST/GET /api/artifacts/{id}/revisions`（保存带 `base_revision_id`，冲突返回 `409`）。

### 4. 资料、OCR 补偿、原文定位与智慧库
- 资料上传与队列：`GET /api/documents`、`POST /api/documents/upload`、`GET /api/documents/parse-queue`
- **OCR 页级进度与按页补扫**：文档返回含 `ocr_status / indexed_pages / total_pages / pending_pages`，补扫调 `POST /api/documents/{doc_id}/ocr/retry`（支持 `{ "pages": [12, 13] }`）。
- **原文高亮定位**：`GET /api/documents/{document_id}/context?page=&chunk_id=&quote=`，返回相邻段落与高亮区间。
- **智慧库与证据链**：`GET /api/memories`、`GET /api/memories/{memory_id}/evidence`、`PATCH/DELETE /api/memories/{memory_id}`、`GET /api/memories/portrait`。

### 5. R1–R3 即将新增的接口预告（移动端可先用 Mock 并行开发）
- `POST /api/onboarding`（4 步冷启动建档）、`GET /api/home`（只读秒开首页聚合）、`PUT/DELETE /api/learning/today-intent`（今日聚焦学科与时间预算）；
- `PATCH /api/chat/sessions/{id}/scope`（会话中途动态改绑/排除资料，含 `scope_mode: off/pinned/auto/library`）；
- `POST /api/profile/adjustments` & `revoke`（用户手动调节画像难度/目标/划掉过时薄弱点）；
- 聊天请求体新增结构化 `skill` 与 `skill_args`（统一 `/` 技能协议）。

---

## 五、原生安卓专属能力清单（首版优先落地）

1. **系统分享接收（`ACTION_SEND`）**：在 `AndroidManifest.xml` 接收其他 App（微信/WPS/浏览器）分享的 `text/plain`、`image/*`、`application/pdf`，拉起轻弹窗引导「直接向 AI 提问」或「一键入库资料」。
2. **原生相机拍题**：调用系统相机/CameraX 拍题并支持简单裁切压缩后直连对话识图。
3. **原生状态栏与沉浸体验**：随 Paper / Night 主题切换实时同步 `WindowInsetsControllerCompat` 状态栏与导航栏底色/图标深浅，绝不出现白条穿帮。
4. **稳定流式与后台通知**：使用 OkHttp `EventSource` 实现后台切回不中断流（配合 `turn_id + seq` 续流），结合 WorkManager 在本地提醒到期延迟复测。
