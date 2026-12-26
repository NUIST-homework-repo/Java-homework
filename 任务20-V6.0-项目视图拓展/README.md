# 任务20 · 校园资源预约系统

**控制台迁移已通过用户验收。** 按用户最新要求，仅迁移已验收的[任务19 V5.2](../任务19-V5.2-持久层重构-配置驱动多存储方案/README.md)（`820d923`），不新增功能或视图。实践报告、录屏等结题材料暂缓，未标为结题完成。

## 编译与运行

在本任务目录执行 `sh run.sh`，或在本机 IDEA 选择 **任务20 - 控制台**。入口为 `com.campus.reservation.SystemMain`，工作目录为任务20。只启动一个进程。看到 V5.2 首页属于预期：输入 `1` 用原账号登录，查看资源和预约，输入小写 `back` 返回，首页输入 `0` 退出。

管理本任务独立 MySQL 实例（端口 `33320`）可在 IDEA 选择 **任务20 - MySQL管理**（或直接运行 `tools/MysqlLocal.java`，无参数进入 `status` / `start` / `stop` 交互菜单），或在任务 20 目录执行：

```sh
java -Dfile.encoding=UTF-8 tools/MysqlLocal.java status
java -Dfile.encoding=UTF-8 tools/MysqlLocal.java start
java -Dfile.encoding=UTF-8 tools/MysqlLocal.java stop
```

## 迁移与验收记录

- 除本说明外，任务19版本管理下的 127 个项目文件逐字节相同，包括 68 个应用 Java 源文件、测试、脚本、配置示例和[原版 UML](docs/uml/README.md)。保留原编号与标题，不把历史记录当作本次验收。
- 默认文件模式。任务19的 1 个账号、1 个资源、0 条预约、2 条日志已包含在本目录中，无冲突、无重复导入或未迁移项。保留任务20此后的新增记录，现有 `user.txt`、`resource.txt`、`reserve.txt`、`operation_log.txt` 分别为 2、2、1、15 条。复核前备份在 Git 忽略的 `data/console-migration/source/` 和 `target/`，原迁移备份保留在 `data/migration/`。
- 本机独立 MySQL 实例及 `application-local.properties` 不变，正式库为 `campus_task20`（端口 33320），与文件模式不自动同步。本轮未重跑数据库专项。原样复制的数据库测试脚本限定任务19测试库，不要为运行这些测试而连接任务19的数据库。
- macOS、Zulu JDK 17.0.18。执行 `sh run.sh` 并输入 `0` 正常退出。`python3 tests/run-tests.py` 通过，含状态机 108 项、并发 65 项、集合锁 136 项、返回导航 274 项。测试脚本保留原任务编号，实际在本目录独立编译运行。`python3 tests/verify-storage.py` 通过 40 项。
- 当前文件数据的隔离副本连续两次运行 `TestLauncher MigrationLogTest`，登录、查询、预约关联、统计和重启通过，副本日志 15→17→19，正式文件未改。记录在 `data/console-migration/`。本轮未在 JDK 8 运行时、Windows 或 IDEA 图形界面复测。
