# 任务19持久层UML

以任务19最终源码为依据；任务10/13历史图不改动。

| 图 | 可编辑图源 | 预览 |
| --- | --- | --- |
| architecture | [PlantUML](architecture.puml) | [SVG](architecture.svg) · [PNG](architecture.png) |
| user-dao | [PlantUML](user-dao.puml) | [SVG](user-dao.svg) · [PNG](user-dao.png) |
| resource-dao | [PlantUML](resource-dao.puml) | [SVG](resource-dao.svg) · [PNG](resource-dao.png) |
| reserverecord-dao | [PlantUML](reserverecord-dao.puml) | [SVG](reserverecord-dao.svg) · [PNG](reserverecord-dao.png) |
| storage-tools | [PlantUML](storage-tools.puml) | [SVG](storage-tools.svg) · [PNG](storage-tools.png) |

- architecture：既有MVC边界、Service到DAO的关系、DaoFactory、配置、提供者和文件/数据库实现；继承的业务层仅展示边界，不重复展开其全部成员。
- 三张dao细图：接口CRUD、具体单例、核心缓存字段、读写方法、实体副本、业务锁及存储工具关系。实心菱形表示DAO持有内部实体副本，每个items集合可为空。
- storage-tools：文件恢复、行编解码、JDBC访问与离线迁移依赖，区分单表事务、迁移多表事务和普通Service保存/补偿边界。

与任务18相比，原具体DAO变为接口，文件实现更名为File*Dao；新增DB*Dao、StorageProvider、ConfigUtil、DbStore及迁移/恢复工具。Entity与Service源码保持一致，操作日志仍写入独立文件。

## 渲染与核对

使用PlantUML 1.2024.8、JDK17.0.18和Smetana确定性布局，无生成式图片。工具JAR位于被Git忽略的data/implementation-20261213/plantuml.jar；在本任务目录执行：

~~~sh
"$JAVA_HOME/bin/java" -jar data/implementation-20261213/plantuml.jar -charset UTF-8 -tsvg docs/uml/*.puml
"$JAVA_HOME/bin/java" -jar data/implementation-20261213/plantuml.jar -charset UTF-8 -tpng docs/uml/*.puml
~~~

2026-12-13已渲染5张图，按源码核对成员、依赖与实现关系，并打开PNG检查文字、连线方向及遮挡；DAO细图已去掉互相覆盖的重复多重性标签。整体图较宽，可打开SVG缩放查看。

## 原生VPP：未完成

仓库要求同时交付Visual Paradigm原生.vpp，并在指定Windows VP16.2中保存后重新打开验证。当前Mac没有Visual Paradigm，指定Windows路径不可访问，尚未生成任务19原生工程、尚未执行VP16.2重开检查。PlantUML/SVG/PNG不能替代该项；不将其他阶段VPP复制改名冒充任务19成果。

需在指定环境根据这5张图与实际源码建立任务19工程、保存.vpp并重开逐项核对，完成后再更新任务README状态。当前只能确认图源与预览交付，不能宣称UML全部材料完成。
