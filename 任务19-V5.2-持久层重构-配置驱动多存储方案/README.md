# 任务19 V5.2 持久层重构：配置驱动多存储方案

状态：**用户验收通过，源码已提交（`820d923`）**。用户明确“任务19验收了，现在做任务20”。原生 VPP 缺口和 IDEA 启动未核验记录保留，原验收记录不变。

**服务分包：自测通过，用户验收通过。** 按用户要求，仅任务 19、20 将四个接口保留在 [service](src/com/campus/reservation/service/)，四个实现类和包内共享校验类 `BusinessRules` 移入 [service/Impl](src/com/campus/reservation/service/Impl/)。相对 `57c1579`，应用源码仅调整路径、包声明和导入。新日志使用新类路径，历史日志不改写。

隔离复测（macOS、Zulu JDK 17.0.18、文件模式）：`sh run.sh` 输入 `0` 正常退出；`python3 tests/verify-storage.py` 通过 40 项；`python3 tests/run-tests.py --baseline` 通过，含日志 97 项、返回导航 274 项及与任务 18 的 15 组控制台对照（MVC 专项共 200 项）。正式数据文件校验值未变。本次未复测 MySQL 或 IDEA 启动。

## 1. 需求、基线与变化原因

用户于2026-12-13明确“任务18已经验收，做任务19”，随后回复“做”，确认包含MySQL/JDBC加分版。基线为任务18已验收源码提交 **c503571**；原文依据为[项目任务列表](../项目任务列表.docx)、[评分标准](../评分标准.docx)，歧义与用户追加口径见[需求核对](../docs/需求核对.md)。

任务18的具体文件DAO与存储介质耦合，不能只改配置切换数据库。本次在其代码上增量抽取DAO契约，将原逻辑移至File实现，添加DB实现、配置与工厂，不重写业务：

- 原验收时，7个Entity文件、9个Service文件与任务18逐字节一致；保留Service / ServiceImpl命名、MVC、预约状态机、权限、back、异步日志/统计及退出收尾。
- 三个业务DAO接口为UserDao、ResourceDao、ReserveRecordDao；各有File和DB两个单例实现。查询返回实体副本，集合引用固定，锁顺序仍为业务锁→集合锁，持久化成功后才发布新集合内容。
- DaoFactory在每个JVM启动时选择整套提供者；内置file/db，保留JDK ServiceLoader扩展点。Service仅依赖接口，不按数据库分支改写业务。
- ConfigUtil读取UTF-8配置，允许本机覆盖。配置缺失、损坏或storageType非法时回退file；**已选择db后的驱动、连接或SQL失败不会悄悄切换为另一套文件账号**。
- OperationLogDao继续使用任务18已验收的异步文件追加；业务数据库不替代操作日志文件。

设计原则：接口隔离存储细节、业务依赖抽象、单一职责；沿用单例与简单工厂，结合JDK SPI提供扩展入口。并发能力仍限定于同一JVM，不宣称多进程同步或数据库分布式并发安全。

## 2. 原文要求与验收映射

| 要求/性质 | 实现位置 | 实际验证与结果 |
| --- | --- | --- |
| 三个DAO接口与CRUD（必做） | src/com/campus/reservation/dao/*Dao.java | 编译、契约测试及Entity/Service对照通过 |
| 原文件行为兼容（必做） | FileUserDao、FileResourceDao、FileReserveRecordDao、RowCodec | 全套文件回归、重启、任务18对照通过 |
| 配置驱动工厂与降级（必做） | application.properties、ConfigUtil、DaoFactory、StorageProvider | 缺失/非法/损坏配置与无混存专项通过 |
| 文件容错、数据保护（必做） | FileRecovery、文件DAO | 部分坏行恢复、备份、冲突拒绝、管理员损坏保护、非法UTF-8原件保留通过 |
| Entity与Service不变（必做） | entity/、service/ | 原验收时 16 个文件逐字节一致；分包后仅按预期路径、包名和导入调整对照，业务代码一致 |
| JDBC MySQL与双存储切换（用户已选加分） | DB*Dao、DbStore、sql/schema.sql | MySQL8.0.44真实数据库、重启与故障注入通过 |
| 双向迁移（用户数据保护约定） | StorageMigration、view/MigrationMain | 幂等、冲突、目标新增保留、关联校验及多表回滚通过 |
| DAO/工厂/配置UML（加分要求） | docs/uml/下5组图源、SVG、PNG | 已渲染并核对；**原生VPP及指定VP16.2重开验证未完成** |
| 独立运行与交付记录（仓库约定） | run.sh、run.ps1、tests/、本README | Mac命令行与独立目录通过；Windows/JDK8运行时未执行，IDEA按钮待用户验证 |

文件继续使用UTF-8转义文本，不把原文“序列化”擅自限定为Java对象序列化。预约兼容8/10列旧数据；缺少历史审核时间时保留未知值，不虚构时间。

## 3. 目录与独立数据

- src/：原生Java源码，无Spring、Maven或Gradle；保留 MVC，服务接口与实现分包。
- application.properties：可提交的演示配置，默认file。
- application-local.properties：Git忽略的本机覆盖；真实凭据不在样例、源码或本README中。
- lib/：MySQL Connector/J运行驱动；本机已配置8.0.33，JAR不纳入Git，说明见[lib/README.md](lib/README.md)。file模式不需要该依赖。
- sql/schema.sql：三张业务表的结构。主键按二进制比较，保留大小写；时间以ISO文本保留纳秒精度，row_order保留列表顺序。
- user.txt、resource.txt、reserve.txt：任务19自己的文件业务数据；operation_log.txt为两种模式共用的本任务日志。均被Git忽略，不引用任务18路径。
- data/：隔离测试、迁移备份、恢复原件及本机MySQL数据，全部忽略。
- tests/、samples/：可复现测试与演示值；测试不使用真实账号覆盖正式数据。
- [docs/uml/README.md](docs/uml/README.md)：五张图的可编辑图源、预览与VPP待办。

文件为空或缺失时按空集合加载，并沿用原有首次初始化行为。部分损坏先完整备份至data/recovery，再仅恢复可验证记录；出现主键字段冲突、全部损坏或合法管理员丢失等不安全情况时拒绝自动修复。非法UTF-8读取失败保留原件并报错，不声称所有损坏都能自动修好。

## 4. 编译与运行

实际环境：macOS Apple Silicon、Zulu **JDK17.0.18**；测试使用 --release 8 -encoding UTF-8 -Xlint:all。已检查Java8目标兼容，但**未在JDK8运行时执行**。Windows脚本保留但本轮未运行。

在当前任务目录执行：

~~~sh
# 本机已存在的JDK；其他电脑改为自己的JDK安装路径。
export JAVA_HOME='/Users/felix-sun/Documents/Codex/.devtools/micromamba-root/envs/dev/lib/jvm'
export PATH="$JAVA_HOME/bin:$PATH"
sh run.sh
~~~

出现“校园资源预约系统 V5.2”，输入0正常退出。file模式默认读取已迁入的任务19独立数据，使用原有账号登录；这里只说明步骤，不输出密码。启动提示只出现一次，任意输入页面支持小写back；输入\back保留字面文本。

本机IDEA已配置模块和启动项 **任务19 - V5.2**（本机IDE文件被忽略），界面可见。**本轮未成功完成IDEA按钮启动验证**：自动化操作会话中断；请在IDEA选择该项点击运行，确认V5.2、登录/查询及0退出。命令行通过不能代替此项GUI验证，详情在data/idea-config-20261213/verification.txt。

### MySQL模式

本轮复用电脑已有MySQL8.0.44二进制，为任务19建立独立实例；未改动其他项目数据库。仅监听127.0.0.1:33319，正式库campus_task19，隔离测试库campus_task19_test；本机覆盖文件已配置真实凭据。

~~~sh
# JDK 11+ 可直接单文件运行（也兼容 JDK 8 编译后通过 java -cp out/tools MysqlLocal status|start|stop 运行）
java -Dfile.encoding=UTF-8 tools/MysqlLocal.java status
java -Dfile.encoding=UTF-8 tools/MysqlLocal.java start    # 已运行时不会重复启动
~~~

在 IDEA 中可直接运行 `tools/MysqlLocal.java` 或选择运行项 **任务19 - MySQL管理**（无参数启动后进入 `status` / `start` / `stop` 交互菜单）。将application.properties中的 **storageType=file** 改为 **storageType=db**，重启程序即可；不需要修改Entity/Service或重新编译。正常结束后可执行 `java -Dfile.encoding=UTF-8 tools/MysqlLocal.java stop`（或在交互菜单选 `3`）停止本任务实例，工具先核对数据目录，避免停止其他实例。

其他电脑需自行准备MySQL数据库、授权账号与Connector/J，在本机覆盖文件填写db.driver、db.url、db.user、db.password；示例配置中的DEMO_CHANGE_ME仅为演示值。DAO会创建缺少的固定业务表，不负责创建数据库。切换介质不会自动同步两套存储之后产生的编辑；需要同步时执行下述离线迁移。

### 离线双向迁移

**先退出所有使用该数据的业务程序**。run.sh编译后，在本任务目录运行：

~~~sh
"$JAVA_HOME/bin/java" -Dfile.encoding=UTF-8 -cp 'out:lib/*' com.campus.reservation.view.MigrationMain file-to-db
"$JAVA_HOME/bin/java" -Dfile.encoding=UTF-8 -cp 'out:lib/*' com.campus.reservation.view.MigrationMain db-to-file
~~~

迁移不依赖当前storageType选项，但需要有效的数据库配置。双方备份写入data/storage-migration/backup-*；按主键合并、相同记录去重、保留目标新增，同键不同字段拒绝覆盖，缺少源文件不表示删除目标。冲突时查看本机备份并人工核对，不强行选择某一方。日志仅备份，不被业务迁移覆盖。数据库写入使用多表事务；文件导出先暂存再替换，失败尝试恢复原件，**不保证多文件断电原子性**。

普通预约/审核业务仍沿用既有Service的跨DAO保存与补偿，**不是跨表原子事务**。每次单表保存使用事务；提交结果不确定或回滚失败会阻止当前JVM继续连接，需人工核对后重启。连接/读写有超时，异常信息脱敏，不输出SQL凭据。

## 5. 任务18真实数据迁移

来源：任务18 c503571对应的当前本机业务文件；目标迁移前不存在这些正式文件。源与目标先备份至 **data/migration-task18-20261213/**，命令、哈希和结果见其中manifest.json。

| 数据 | 源数量 | 任务19文件 | 任务19正式数据库 |
| --- | ---: | ---: | ---: |
| 账号 | 1 | 1 | 1 |
| 资源 | 1 | 1 | 1 |
| 预约 | 0 | 0 | 0 |
| 操作日志 | 2 | 2 | 仍使用独立文件，不导入业务表 |

先在隔离副本验证file与db加载、登录、查询、统计和两次新JVM重启，再写入正式目标；数据库重复导入验证无重复。四个正式目标文件与源文件逐字节一致，测试生成的额外日志未带入。无字段冲突、无未迁移业务记录；源源码和正式数据未改。真实预约为空，非空预约关联与状态保留只在隔离演示测试验证，不宣称真实迁移过非空预约。

## 6. 实际自测（2026-12-13）

~~~sh
python3 tests/run-tests.py --baseline
python3 tests/run-db-tests.py --config data/mysql-local/test.properties
python3 tests/verify-storage.py --db-config data/mysql-local/test.properties
~~~

普通独立交付执行python3 tests/run-tests.py即可；--baseline只在保留任务18的仓库中使用，用于阶段对照，不是应用运行依赖。数据库测试强制限定campus_task19_test，不能指向正式库；测试包含删除隔离表、触发器故障注入与重启，只用于该专用测试库。

| 测试 | 已执行结果 |
| --- | --- |
| 文件与真实MySQL业务回归 | 两种模式均通过：原业务103、状态机108、MVC26、统计72、日志97、反射64+9项 |
| DAO/配置契约 | 文件单例15项，数据库契约22项；含大小写主键、Unicode、SQL参数、纳秒时间、重复键回滚和无混存 |
| 并发与退出 | 两种模式均通过并发65项（20用户、41预约），新JVM重载41预约；异步22项、83条日志重启、饱和11项、交互13项、集合锁136项 |
| 文件模式CLI与导航 | CLI30项/7会话、统计53项/11会话、日志45项/8会话；任务18对照200项/15组成对会话；back274项/47会话/27取消点 |
| 配置/文件恢复/双向迁移 | 98项通过，包含离线DB、错误密码/无泄漏、无静默回退、恢复保护、幂等、冲突、SQL回滚和缺失源保留目标 |
| 独立目录验证 | 仅复制源码、脚本、测试、样例及演示配置；不依赖IDE、本机凭据、驱动或其他任务，file启动和完整默认回归通过 |
| 实际迁移验证 | file/db隔离登录、查询、统计、重启与正式导入幂等通过，源哈希未变 |

原始详细记录均在本任务被忽略的data/下：
- implementation-20261213/file-suite-final.log与self-test-c97fac72433e49bba0ce584c748a02a2/result.json。
- back-test-dcfee04911b74aa3854dee58f2437a1c/result.json。
- implementation-20261213/db-suite-final.log与db-test-f6019b208c77473e8da4bd0174f46678/result.json。
- storage-test-0b9c291f59aa4574a7e0f9e683a73b01/result.json。
- standalone-20261213/startup.log、full-test.log及其中的result.json。
- 收尾注释/导入整理后再次执行相同三套测试，均通过：implementation-20261213/*-suite-review.log，详细结果为self-test-5d28d7cfe4eb4d9aaccacba952fff599、db-test-3129c90e54ff4fe5a66ba43cd1d3230c、storage-test-a96b8aa77b734c56a80fba218cbe4c84下的result.json。
- 正式目录file启动/0退出和隔离工作目录db启动/0退出通过；同一套应用classes只改配置即可读到两种介质的1账号、1资源、0预约。记录为implementation-20261213/formal-file-startup.log、formal-db-startup.log、same-classes-storage-switch.json。
- 最终保护检查见implementation-20261213/final-check.json：94项任务18保护文件中仅预期README记录变化；16个Entity/Service不变，正式文件与源一致，凭据与数据均被忽略，暂存区为空。

测试中的预期故障会产生非零退出码，由用例核对预期后判定通过；不能仅按日志中是否出现“失败”判断结果。JDK8运行时、Windows脚本、多JVM并发写、断电恢复均未验证。

## 7. 用户复测与剩余交付

1. 默认file运行，使用原有账号登录并查看已迁资源；输入back返回，0退出，再运行确认数据保留。
2. 启动本任务MySQL，改storageType=db后运行；确认相同的迁入账号/资源可用，预约、审核、取消及统计仍遵守原规则。请使用自己的测试记录，测试结束不自动删除业务数据。
3. 管理员9–12提交异步统计后按回车刷新；13/14查询日志。切换存储后日志仍在本任务文件中。
4. 正常退出后可体验双向迁移；有同键不同值时应拒绝覆盖并保留双方备份。文件损坏、SQL故障等破坏性情形请运行隔离测试，不直接破坏正式数据。
5. 在IDEA选择任务19 - V5.2点击运行，确认启动、登录/查询与正常退出。
6. **待补齐原生VPP**：当前Mac没有Visual Paradigm，用户指定的Windows VP16.2路径不可用。已交PlantUML、SVG、PNG，但未伪造或复制历史VPP冒充新图；仍需在指定环境创建/保存任务19 .vpp，再重新打开检查图形、成员与关系。未补齐前不标为全部完成。

没有新增独立Word/PDF正式报告要求；本README记录真实过程，供任务20后续报告使用，本轮不提前编写或实施任务20。

[返回任务索引](../README.md)
