#!/bin/sh
# 使用本机 Tomcat 9 启动任务20 Web 视图（Servlet + JSP），不修改核心业务代码。
set -eu
cd "$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)"
JAVA="${JAVA_HOME:+$JAVA_HOME/bin/}java"
JAVAC="${JAVA_HOME:+$JAVA_HOME/bin/}javac"
mkdir -p out/tools
"$JAVAC" -encoding UTF-8 -Xlint:all -d out/tools tools/WebLocal.java
exec "$JAVA" -Dfile.encoding=UTF-8 -cp out/tools WebLocal "$@"
