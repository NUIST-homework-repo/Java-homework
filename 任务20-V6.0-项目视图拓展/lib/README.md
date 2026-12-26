# JDBC运行依赖

应用使用JDK JDBC API，不引入第三方框架。文件模式无需额外JAR；MySQL模式需要官方MySQL Connector/J。
本轮验证8.0.33（Java 8兼容），将 `mysql-connector-j-8.0.33.jar` 放入本目录；二进制被Git忽略。
官方说明：https://dev.mysql.com/doc/connector-j/en/
下载：https://repo.maven.apache.org/maven2/com/mysql/mysql-connector-j/8.0.33/mysql-connector-j-8.0.33.jar
驱动采用GPLv2及Universal FOSS Exception，分发时遵循原许可证；不是项目自身源码的许可证。
