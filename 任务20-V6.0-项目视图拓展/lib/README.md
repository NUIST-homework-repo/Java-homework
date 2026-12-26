# JDBC运行依赖

应用使用JDK JDBC API，不引入第三方框架。文件模式无需额外JAR；MySQL模式需要官方MySQL Connector/J。
本轮验证8.0.33（Java 8兼容），将 `mysql-connector-j-8.0.33.jar` 放入本目录；二进制被Git忽略。
官方说明：https://dev.mysql.com/doc/connector-j/en/
下载：https://repo.maven.apache.org/maven2/com/mysql/mysql-connector-j/8.0.33/mysql-connector-j-8.0.33.jar
驱动采用GPLv2及Universal FOSS Exception，分发时遵循原许可证；不是项目自身源码的许可证。

# Web 视图（Servlet + JSP）运行依赖

任务 20 方案 B 网页视图基于标准 Servlet 4.0 + JSP（`javax.servlet.*`），不把 Tomcat JAR 复制到 `lib/` 或纳入 Git。
本机已安装 Homebrew `tomcat@9`（keg-only，位于 `/opt/homebrew/opt/tomcat@9/libexec`），由 `tools/WebLocal.java` 在编译与启动时自动引用其中的 `servlet-api.jar` 与 `jsp-api.jar`。
其他环境请安装 Tomcat 9，并确保可通过 `TOMCAT_HOME` 或 `CATALINA_HOME` 定位。控制台模式不依赖 Tomcat。
