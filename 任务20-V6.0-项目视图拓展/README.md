# 任务20 · 校园资源预约系统

状态：**Web 视图拓展（Servlet + JSP）用户验收通过**。原控制台迁移已通过用户验收，原 Web 迭代按用户要求新增方案 B（标准 Servlet + JSP）简朴网页视图，覆盖现有控制台全部功能，且**核心 `src/` 68 个文件零改动**。实践报告、录屏等结题材料仍暂缓。

**服务分包：自测通过，用户验收通过。** 按用户要求，仅任务 19、20 将四个接口保留在 [service](src/com/campus/reservation/service/)，四个实现类和包内共享校验类 `BusinessRules` 移入 [service/Impl](src/com/campus/reservation/service/Impl/)。相对 `57c1579`，应用源码仅调整路径、包声明和导入。新日志使用新类路径，历史日志不改写。

隔离复测（macOS、Zulu JDK 17.0.18、文件模式）：`sh run.sh` 输入 `0` 正常退出；`python3 tests/verify-storage.py` 通过 40 项；`python3 tests/run-tests.py --baseline` 通过，含日志 97 项、返回导航 274 项及与任务 19 的 15 组控制台对照（MVC 专项共 168 项），两任务 `src/` 的 68 个文件逐字节相同。通过 `sh run-web.sh` 在独立工作目录启动 Tomcat 9，学生和管理员登录、资源列表、管理端预约与日志页、新日志类路径检查通过。正式数据文件校验值未变。本次未复测 MySQL 或 IDEA 启动。

## 编译与运行

### 1. 控制台视图

在本任务目录执行 `sh run.sh`，或在本机 IDEA 选择 **任务20 - 控制台**。入口为 `com.campus.reservation.SystemMain`，工作目录为任务20。只启动一个进程。看到 V5.2 首页属于预期：输入 `1` 用原账号登录，查看资源和预约，输入小写 `back` 返回，首页输入 `0` 退出。

### 2. Web 视图（Servlet + JSP，Tomcat 9）

- 全部 Web 代码独立放在 `web-src/`、`webapp/`、`tools/WebLocal.java` 与 `run-web.sh`，控制台无需 Servlet 依赖即可原样运行。
- 本机已安装 Homebrew `tomcat@9`（keg-only，位于 `/opt/homebrew/opt/tomcat@9/libexec`），不修改全局后台服务。其他环境需安装 Tomcat 9 或设置 `TOMCAT_HOME` / `CATALINA_HOME`。
- **IDEA 中**：选择运行项 **任务20 - Web视图(Tomcat9)** 点击运行（若 8080 端口被占用，可在 VM 参数增加 `-Dweb.port=8090`），然后访问 `http://127.0.0.1:8080/`（或对应端口）。
- **命令行（任务 20 目录下）**：

```sh
sh run-web.sh --port=8090
```

- 视图严格遵守 `WebView -> Controller -> Service -> DAO`：底层表单与隐藏域仍传递 `resourceId` / `recordId`，页面展示资源名称（位置），下拉框与行内按钮直接选择，无需手输 UUID；已删除资源的历史预约明确标注 `已删除资源（ID: ...）`。
- 覆盖功能：登录/注册/退出、学生资源查询/下拉预约/我的预约/取消预约、管理员资源增删改查（含同名区分）/全部预约/待审核预约/多条件筛选/通过与驳回（含原因）、4 项异步统计报表（资源统计/热门 TOP N/用户统计/全局状态汇总）、操作日志全部查询与按用户名筛选、存储模式与 `StorageNotice` 提示展示。
- 停止 Web 服务：在终端按 `Ctrl+C` 或在 IDEA 点击 Stop，会优雅触发 `contextDestroyed` 调用 `ThreadPoolUtil.shutdown()` 收尾异步日志。

### 3. 本机独立 MySQL 管理

管理本任务独立 MySQL 实例（端口 `33320`）可在 IDEA 选择 **任务20 - MySQL管理**（或直接运行 `tools/MysqlLocal.java`，无参数进入 `status` / `start` / `stop` 交互菜单），或在任务 20 目录执行：

```sh
java -Dfile.encoding=UTF-8 tools/MysqlLocal.java status
java -Dfile.encoding=UTF-8 tools/MysqlLocal.java start
java -Dfile.encoding=UTF-8 tools/MysqlLocal.java stop
```

## Web 视图自测记录（2026-12-26）

- 环境：macOS Apple Silicon、Zulu JDK 17.0.18、Apache Tomcat 9.0.125。
- 核心零改动：`git diff --stat "任务20-V6.0-项目视图拓展/src"` 输出为空。
- 编译检查：`javac --release 8 -encoding UTF-8 -Xlint:all` 编译 `src/` + `web-src/`（带 Tomcat `servlet-api.jar` / `jsp-api.jar`）及 `tools/WebLocal.java`，均 0 错误、0 警告。
- 控制台回归：`sh run.sh`（输入 `0` 正常退出）与 `python3 tests/run-tests.py` 全量通过（含 Regression 103、StateMachine 108、MVC 26、Statistics 72、OperationLog 97、Concurrency 65、CollectionMonitor 136、verify-back 274 项）。记录：`data/self-test-5214aa5dc01f4ad6ba31ec3e2d4854ba`。
- 隔离目录真实 Tomcat 9 HTTP 全流程测试（端口 `28080`，目录 `data/web-e2e-test-6e0888a3`）：14 项全部通过（静态资源、未登录跳转、注册、管理员新增 2 个同名资源并用 ID 精确区分/搜索/修改、角色越权拦截、学生下拉预约、审核通过后禁删资源、驳回并删除资源、管理员筛选、已占用资源保留真实名称、已删资源明确标注及驳回原因、取消预约、4 项异步统计报表、操作日志查询与密码脱敏、退出登录及优雅关闭落盘 13 条日志）。
- 正式目录只读启动验证（端口 `28200`）：`GET /login` 返回 HTTP 200 且显示 `文件 (file)`，停机前后 `user.txt`、`resource.txt`、`reserve.txt`、`operation_log.txt` 的 SHA-256 哈希完全一致。
- IDEA 日志显示修复：`tools/WebLocal.java` 将 Tomcat 的 `stderr` 合并转发至 `stdout`（避免普通 `INFO` 日志在 IDEA 中标红），经 `javac --release 8 -Xlint:all` 0 警告编译与分离重定向验证（`stdout` 含 `信息 [main]` 与 `服务器启动`，`stderr` 为空）。
- 用户反馈（2026-12-26）：已在 IDEA 启动核验并明确确认“没问题了”，验收通过。
- 未验证项：**JDK 8 运行时**、**Windows 脚本/路径**及 **MySQL 模式下 Web 端全流程**（仅核对与文件模式共用同一 `DaoFactory`/控制器装配）；本机 8080/18080 端口在自测时被其他进程占用，实际自测使用 `28080`/`28200`。

## 迁移与验收记录

- 控制台初次迁移时，除本说明外，任务19版本管理下的 127 个项目文件逐字节相同，包括 68 个应用 Java 源文件、测试、脚本、配置示例和[原版 UML](docs/uml/README.md)。保留原编号与标题，不把历史记录当作本次验收。
- 默认文件模式。任务19的 1 个账号、1 个资源、0 条预约、2 条日志已包含在本目录中，无冲突、无重复导入或未迁移项。保留任务20此后的新增记录，现有 `user.txt`、`resource.txt`、`reserve.txt`、`operation_log.txt` 分别为 2、2、1、15 条。复核前备份在 Git 忽略的 `data/console-migration/source/` 和 `target/`，原迁移备份保留在 `data/migration/`。
- 本机独立 MySQL 实例及 `application-local.properties` 不变，正式库为 `campus_task20`（端口 33320），与文件模式不自动同步。本轮未重跑数据库专项。原样复制的数据库测试脚本限定任务19测试库，不要为运行这些测试而连接任务19的数据库。
- macOS、Zulu JDK 17.0.18。执行 `sh run.sh` 并输入 `0` 正常退出。`python3 tests/run-tests.py` 通过，含状态机 108 项、并发 65 项、集合锁 136 项、返回导航 274 项。当时的测试脚本保留原任务编号，实际在本目录独立编译运行。`python3 tests/verify-storage.py` 通过 40 项。
- 当前文件数据的隔离副本连续两次运行 `TestLauncher MigrationLogTest`，登录、查询、预约关联、统计和重启通过，副本日志 15→17→19，正式文件未改。记录在 `data/console-migration/`。本轮未在 JDK 8 运行时、Windows 或 IDEA 图形界面复测。
