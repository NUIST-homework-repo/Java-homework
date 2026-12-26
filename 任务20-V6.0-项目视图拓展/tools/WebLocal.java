import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.CodeSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 任务20 Web 视图（Servlet + JSP）本地启动工具：编译打包并在隔离的 Tomcat 9 实例中启动。
 * 支持直接在 IntelliJ IDEA 中运行，也支持通过命令行传入 --port 和 --work-dir。
 */
public class WebLocal {
    private static final String TASK_DIR_NAME = "任务20-V6.0-项目视图拓展";
    private static final boolean IS_WINDOWS =
            System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");

    private WebLocal() {
    }

    public static void main(String[] args) {
        int port = parseIntOrDefault(System.getProperty("web.port"), 8080);
        Path customWorkDir = null;
        for (String arg : args) {
            if (arg.startsWith("--port=")) {
                port = parseIntOrDefault(arg.substring("--port=".length()), -1);
                if (port <= 0 || port > 65535) {
                    System.err.println("无效端口：" + arg);
                    System.exit(1);
                    return;
                }
            } else if (arg.startsWith("--work-dir=")) {
                customWorkDir = Paths.get(arg.substring("--work-dir=".length())).toAbsolutePath().normalize();
            } else if ("--help".equals(arg) || "-h".equals(arg)) {
                System.out.println("用法：java -Dfile.encoding=UTF-8 tools/WebLocal.java [--port=8080] [--work-dir=路径]");
                return;
            } else {
                System.err.println("未知参数：" + arg);
                System.exit(1);
                return;
            }
        }

        Path taskDir = resolveTaskDir();
        Path workDir = customWorkDir != null ? customWorkDir : taskDir;
        Path tomcatHome = resolveTomcatHome();
        if (tomcatHome == null) {
            System.err.println("未找到 Tomcat 9。请安装 tomcat@9 或设置 TOMCAT_HOME / CATALINA_HOME 环境变量。");
            System.exit(1);
            return;
        }

        Path servletJar = tomcatHome.resolve("lib").resolve("servlet-api.jar");
        Path jspJar = tomcatHome.resolve("lib").resolve("jsp-api.jar");
        if (!Files.isRegularFile(servletJar) || !Files.isRegularFile(jspJar)) {
            System.err.println("Tomcat 目录缺少 servlet-api.jar 或 jsp-api.jar：" + tomcatHome);
            System.exit(1);
            return;
        }

        Path webappDir = customWorkDir != null
                ? workDir.resolve("webapp-build")
                : taskDir.resolve("out").resolve("webapp");
        Path catalinaBase = customWorkDir != null
                ? workDir.resolve("tomcat-base")
                : taskDir.resolve("data").resolve("tomcat-base");

        try {
            buildWebapp(taskDir, webappDir, servletJar, jspJar);
            int shutdownPort = port < 65000 ? port + 1 : port - 1;
            prepareCatalinaBase(tomcatHome, catalinaBase, webappDir, port, shutdownPort);
            runTomcat(tomcatHome, catalinaBase, workDir, port);
        } catch (Exception e) {
            System.err.println("Web 视图启动失败：" + e.getMessage());
            System.exit(1);
        }
    }

    /** 编译核心源码与 web-src，并组装标准 exploded WAR 目录结构。 */
    private static void buildWebapp(Path taskDir, Path webappDir, Path servletJar, Path jspJar)
            throws IOException, InterruptedException {
        Path webInf = webappDir.resolve("WEB-INF");
        Path classesDir = webInf.resolve("classes");
        Path libDir = webInf.resolve("lib");
        deleteRecursively(webappDir);
        Files.createDirectories(classesDir);
        Files.createDirectories(libDir);

        copyDirectory(taskDir.resolve("webapp"), webappDir);

        // 复制应用运行依赖（如 MySQL Connector/J），跳过容器已提供的 Servlet/JSP API。
        Path projectLib = taskDir.resolve("lib");
        if (Files.isDirectory(projectLib)) {
            try (java.util.stream.Stream<Path> stream = Files.list(projectLib)) {
                List<Path> jars = new ArrayList<>();
                stream.filter(p -> {
                    String name = p.getFileName().toString().toLowerCase(Locale.ROOT);
                    return name.endsWith(".jar")
                            && !name.startsWith("servlet-api")
                            && !name.startsWith("jsp-api")
                            && !name.startsWith("el-api");
                }).forEach(jars::add);
                for (Path jar : jars) {
                    Files.copy(jar, libDir.resolve(jar.getFileName()), StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }

        List<Path> sources = new ArrayList<>();
        collectJavaFiles(taskDir.resolve("src"), sources);
        collectJavaFiles(taskDir.resolve("web-src"), sources);
        Path argFile = webappDir.resolve("sources.txt");
        List<String> sourceLines = new ArrayList<>();
        for (Path src : sources) {
            sourceLines.add(quoteArgPath(src.toAbsolutePath().toString()));
        }
        Files.write(argFile, sourceLines, StandardCharsets.UTF_8);

        String javac = resolveJdkTool("javac");
        String classpath = servletJar.toAbsolutePath() + File.pathSeparator + jspJar.toAbsolutePath();
        List<String> cmd = new ArrayList<>();
        cmd.add(javac);
        if (!isJava8()) {
            cmd.add("--release");
            cmd.add("8");
        }
        cmd.add("-encoding");
        cmd.add("UTF-8");
        cmd.add("-Xlint:all");
        cmd.add("-cp");
        cmd.add(classpath);
        cmd.add("-d");
        cmd.add(classesDir.toAbsolutePath().toString());
        cmd.add("@" + argFile.toAbsolutePath());

        System.out.println("正在编译任务20源码与 Web 视图（" + sources.size() + " 个 Java 文件）...");
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.inheritIO();
        int exit = pb.start().waitFor();
        Files.deleteIfExists(argFile);
        if (exit != 0) {
            throw new IllegalStateException("javac 编译失败，退出码：" + exit);
        }
    }

    /** 准备独立的 CATALINA_BASE，避免污染全局 Tomcat 配置并绑定本地回环地址。 */
    private static void prepareCatalinaBase(Path tomcatHome, Path catalinaBase, Path webappDir,
                                            int port, int shutdownPort) throws IOException {
        Path confDir = catalinaBase.resolve("conf");
        Files.createDirectories(confDir);
        Files.createDirectories(catalinaBase.resolve("logs"));
        Files.createDirectories(catalinaBase.resolve("temp"));
        Files.createDirectories(catalinaBase.resolve("webapps"));
        Files.createDirectories(catalinaBase.resolve("work"));

        String[] configs = {"web.xml", "logging.properties", "catalina.properties", "context.xml"};
        for (String name : configs) {
            Path src = tomcatHome.resolve("conf").resolve(name);
            if (Files.isRegularFile(src)) {
                Files.copy(src, confDir.resolve(name), StandardCopyOption.REPLACE_EXISTING);
            }
        }

        String docBase = xmlEscape(webappDir.toAbsolutePath().toString());
        String serverXml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<Server port=\"" + shutdownPort + "\" address=\"127.0.0.1\" shutdown=\"SHUTDOWN\">\n"
                + "  <Listener className=\"org.apache.catalina.startup.VersionLoggerListener\" />\n"
                + "  <Listener className=\"org.apache.catalina.core.JreMemoryLeakPreventionListener\" />\n"
                + "  <Listener className=\"org.apache.catalina.mbeans.GlobalResourcesLifecycleListener\" />\n"
                + "  <Listener className=\"org.apache.catalina.core.ThreadLocalLeakPreventionListener\" />\n"
                + "  <Service name=\"Catalina\">\n"
                + "    <Connector port=\"" + port + "\" address=\"127.0.0.1\" protocol=\"HTTP/1.1\"\n"
                + "               connectionTimeout=\"20000\" URIEncoding=\"UTF-8\" />\n"
                + "    <Engine name=\"Catalina\" defaultHost=\"localhost\">\n"
                + "      <Host name=\"localhost\" appBase=\"webapps\" unpackWARs=\"false\" autoDeploy=\"false\">\n"
                + "        <Context path=\"\" docBase=\"" + docBase + "\" reloadable=\"false\" />\n"
                + "      </Host>\n"
                + "    </Engine>\n"
                + "  </Service>\n"
                + "</Server>\n";
        Files.write(confDir.resolve("server.xml"), serverXml.getBytes(StandardCharsets.UTF_8));
    }

    /** 前台启动 Tomcat 9，并注册关闭钩子以优雅触发 contextDestroyed 收尾后台任务。 */
    private static void runTomcat(Path tomcatHome, Path catalinaBase, Path workDir, int port)
            throws IOException, InterruptedException {
        Path catalina = tomcatHome.resolve("bin").resolve(IS_WINDOWS ? "catalina.bat" : "catalina.sh");
        List<String> cmd = new ArrayList<>();
        cmd.add(catalina.toAbsolutePath().toString());
        cmd.add("run");

        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.directory(workDir.toFile());
        configureTomcatEnv(pb.environment(), tomcatHome, catalinaBase);
        // Tomcat 默认把普通 INFO 日志输出到 stderr；合并到 stdout，避免 IDEA 将正常启动日志标红。
        pb.redirectErrorStream(true);

        System.out.println("=== 任务20 Web 视图启动中（Tomcat 9）===");
        System.out.println("访问地址：http://127.0.0.1:" + port + "/");
        System.out.println("数据工作目录：" + workDir.toAbsolutePath());
        System.out.println("按 Ctrl+C 或在 IDEA 中点击 Stop 停止服务。");

        Process proc = pb.start();
        Thread outputForwarder = new Thread(() -> forwardToStdout(proc), "web-tomcat-stdout");
        outputForwarder.setDaemon(true);
        outputForwarder.start();
        Thread shutdownHook = new Thread(() -> stopTomcat(catalina, tomcatHome, catalinaBase, workDir, proc),
                "web-tomcat-shutdown");
        Runtime.getRuntime().addShutdownHook(shutdownHook);
        int exit = proc.waitFor();
        outputForwarder.join(2000L);
        try {
            Runtime.getRuntime().removeShutdownHook(shutdownHook);
        } catch (IllegalStateException ignored) {
            // JVM 已在关闭流程中。
        }
        if (exit != 0) {
            System.err.println("Tomcat 已退出，退出码：" + exit);
            System.exit(exit);
        }
    }

    /** 将合并后的 Tomcat 输出原样转发并刷新到标准输出。 */
    private static void forwardToStdout(Process proc) {
        byte[] buffer = new byte[4096];
        try (java.io.InputStream in = proc.getInputStream()) {
            int len;
            while ((len = in.read(buffer)) != -1) {
                System.out.write(buffer, 0, len);
                System.out.flush();
            }
        } catch (IOException ignored) {
            // 进程退出时管道关闭属于正常现象。
        }
    }

    private static void stopTomcat(Path catalina, Path tomcatHome, Path catalinaBase, Path workDir, Process proc) {
        if (!proc.isAlive()) {
            return;
        }
        try {
            ProcessBuilder stopPb = new ProcessBuilder(catalina.toAbsolutePath().toString(), "stop", "10");
            stopPb.directory(workDir.toFile());
            configureTomcatEnv(stopPb.environment(), tomcatHome, catalinaBase);
            stopPb.start().waitFor();
        } catch (IOException | InterruptedException ignored) {
            if (proc.isAlive()) {
                proc.destroy();
            }
        }
    }

    private static void configureTomcatEnv(Map<String, String> env, Path tomcatHome, Path catalinaBase) {
        env.put("CATALINA_HOME", tomcatHome.toAbsolutePath().toString());
        env.put("CATALINA_BASE", catalinaBase.toAbsolutePath().toString());
        env.put("JAVA_HOME", resolveJavaHome());
        env.put("CATALINA_OPTS", "-Dfile.encoding=UTF-8");
    }

    private static Path resolveTomcatHome() {
        List<String> candidates = new ArrayList<>();
        addIfNotEmpty(candidates, System.getProperty("tomcat.home"));
        addIfNotEmpty(candidates, System.getenv("TOMCAT_HOME"));
        addIfNotEmpty(candidates, System.getenv("CATALINA_HOME"));
        candidates.add("/opt/homebrew/opt/tomcat@9/libexec");
        candidates.add("/usr/local/opt/tomcat@9/libexec");
        for (String candidate : candidates) {
            Path path = Paths.get(candidate).toAbsolutePath().normalize();
            if (Files.isRegularFile(path.resolve("lib").resolve("servlet-api.jar"))) {
                return path;
            }
        }
        return null;
    }

    private static Path resolveTaskDir() {
        Path cwd = Paths.get("").toAbsolutePath().normalize();
        if (isTaskDir(cwd)) {
            return cwd;
        }
        try {
            CodeSource source = WebLocal.class.getProtectionDomain().getCodeSource();
            if (source != null && source.getLocation() != null) {
                Path current = Paths.get(source.getLocation().toURI()).toAbsolutePath().normalize();
                while (current != null) {
                    if (isTaskDir(current)) {
                        return current;
                    }
                    current = current.getParent();
                }
            }
        } catch (URISyntaxException | SecurityException | IllegalArgumentException ignored) {
            // 定位失败继续回退到子目录检查。
        }
        Path child = cwd.resolve(TASK_DIR_NAME);
        if (isTaskDir(child)) {
            return child;
        }
        return cwd;
    }

    private static boolean isTaskDir(Path dir) {
        return Files.isDirectory(dir.resolve("web-src"))
                && Files.isDirectory(dir.resolve("webapp"))
                && Files.isDirectory(dir.resolve("src"));
    }

    private static String resolveJavaHome() {
        Path home = Paths.get(System.getProperty("java.home")).toAbsolutePath().normalize();
        if (Files.isRegularFile(home.resolve("bin").resolve(IS_WINDOWS ? "javac.exe" : "javac"))) {
            return home.toString();
        }
        Path parent = home.getParent();
        if (parent != null && Files.isRegularFile(parent.resolve("bin").resolve(IS_WINDOWS ? "javac.exe" : "javac"))) {
            return parent.toString();
        }
        return home.toString();
    }

    private static String resolveJdkTool(String name) {
        String fileName = IS_WINDOWS ? name + ".exe" : name;
        Path candidate = Paths.get(resolveJavaHome()).resolve("bin").resolve(fileName);
        return Files.isExecutable(candidate) ? candidate.toString() : name;
    }

    private static boolean isJava8() {
        String version = System.getProperty("java.version", "");
        return version.startsWith("1.8.");
    }

    private static void collectJavaFiles(Path root, List<Path> target) throws IOException {
        if (!Files.isDirectory(root)) {
            return;
        }
        Files.walkFileTree(root, new SimpleFileVisitor<Path>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                if (file.toString().endsWith(".java")) {
                    target.add(file);
                }
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private static void copyDirectory(Path source, Path destination) throws IOException {
        Files.walkFileTree(source, new SimpleFileVisitor<Path>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                Path target = destination.resolve(source.relativize(dir));
                Files.createDirectories(target);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                Path target = destination.resolve(source.relativize(file));
                Files.copy(file, target, StandardCopyOption.REPLACE_EXISTING);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private static void deleteRecursively(Path target) throws IOException {
        if (!Files.exists(target)) {
            return;
        }
        Files.walkFileTree(target, new SimpleFileVisitor<Path>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                Files.delete(file);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult postVisitDirectory(Path dir, IOException exc) throws IOException {
                Files.delete(dir);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private static String quoteArgPath(String path) {
        String escaped = path.replace("\\", "\\\\").replace("\"", "\\\"");
        return "\"" + escaped + "\"";
    }

    private static String xmlEscape(String value) {
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    private static void addIfNotEmpty(List<String> list, String value) {
        if (value != null && !value.trim().isEmpty()) {
            list.add(value.trim());
        }
    }

    private static int parseIntOrDefault(String text, int fallback) {
        if (text == null || text.trim().isEmpty()) {
            return fallback;
        }
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
