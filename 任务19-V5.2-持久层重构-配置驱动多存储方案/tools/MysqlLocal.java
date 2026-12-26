import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.CodeSource;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Scanner;

/**
 * 任务19独立 MySQL 实例管理工具（纯 JDK 8，无第三方依赖）。
 * 支持命令行参数（start|stop|status）及无参数交互菜单，便于直接在 IDEA 中运行。
 * 仅操作本任务 data/mysql-local 下已配置的实例，不安装软件、不操作其他数据库。
 */
public class MysqlLocal {
    private static final String TASK_DIR_NAME = "任务19-V5.2-持久层重构-配置驱动多存储方案";
    private static final String UNCONFIGURED_MSG =
            "本机实例尚未配置。可自行安装MySQL并按README配置，不会自动创建或覆盖数据库。";
    private static final String USAGE_MSG = "用法：java tools/MysqlLocal.java start|stop|status";
    private static final boolean IS_WINDOWS =
            System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");

    private final Path baseDir;
    private final Path instanceFile;
    private final Path initializedFile;
    private final Path rootCnfFile;
    private final Path dbDir;
    private final Path pidFile;
    private final Path errorLogFile;
    private final Path serverLogFile;

    private MysqlLocal(Path taskDir) {
        this.baseDir = taskDir.resolve("data").resolve("mysql-local");
        this.instanceFile = baseDir.resolve("instance.json");
        this.initializedFile = baseDir.resolve("initialized");
        this.rootCnfFile = baseDir.resolve("root.cnf");
        this.dbDir = baseDir.resolve("db");
        this.pidFile = baseDir.resolve("server.pid");
        this.errorLogFile = baseDir.resolve("error.log");
        this.serverLogFile = baseDir.resolve("server.log");
    }

    /** 入口：带参数按子命令执行，无参数进入控制台交互菜单（适配 IDEA 直接运行）。 */
    public static void main(String[] args) {
        MysqlLocal tool = new MysqlLocal(resolveTaskDir());
        if (args.length > 0) {
            if (args.length != 1 || !isValidAction(args[0])) {
                System.err.println(USAGE_MSG);
                System.exit(1);
                return;
            }
            try {
                tool.execute(args[0]);
            } catch (ToolException e) {
                System.err.println(e.getMessage());
                System.exit(1);
            }
            return;
        }

        try {
            tool.ensureConfigured();
        } catch (ToolException e) {
            System.err.println(e.getMessage());
            System.exit(1);
            return;
        }
        tool.runInteractive();
    }

    private static boolean isValidAction(String action) {
        return "start".equals(action) || "stop".equals(action) || "status".equals(action);
    }

    /** 按优先级定位任务19根目录，兼容 IDEA 默认工作目录、运行配置和命令行多种启动方式。 */
    private static Path resolveTaskDir() {
        Path cwd = Paths.get("").toAbsolutePath().normalize();
        if (isTaskDir(cwd)) {
            return cwd;
        }
        Path codeDir = findCodeSourceTaskDir();
        if (codeDir != null) {
            return codeDir;
        }
        Path child = cwd.resolve(TASK_DIR_NAME);
        if (Files.isRegularFile(child.resolve("tools").resolve("MysqlLocal.java"))) {
            return child;
        }
        return cwd;
    }

    /** 从类文件/JAR 位置向上查找任务19目录，适配 out/idea/production 与 out/ 输出结构。 */
    private static Path findCodeSourceTaskDir() {
        try {
            CodeSource source = MysqlLocal.class.getProtectionDomain().getCodeSource();
            if (source == null) {
                return null;
            }
            URL location = source.getLocation();
            if (location == null) {
                return null;
            }
            Path current = Paths.get(location.toURI()).toAbsolutePath().normalize();
            while (current != null) {
                if (isTaskDir(current)) {
                    return current;
                }
                current = current.getParent();
            }
        } catch (URISyntaxException | SecurityException | IllegalArgumentException ignored) {
            // 定位失败时回退到后续策略。
        }
        return null;
    }

    private static boolean isTaskDir(Path dir) {
        if (Files.isRegularFile(dir.resolve("data").resolve("mysql-local").resolve("instance.json"))) {
            return true;
        }
        return Files.isRegularFile(dir.resolve("tools").resolve("MysqlLocal.java"))
                && Files.isRegularFile(dir.resolve("application.properties"));
    }

    /** 交互菜单：每次操作前刷新并显示实例状态，单次操作失败仅提示后返回菜单。 */
    private void runInteractive() {
        try (Scanner scanner = new Scanner(System.in, StandardCharsets.UTF_8.name())) {
            while (true) {
                System.out.println();
                System.out.println("=== 任务19 独立 MySQL 实例管理 ===");
                try {
                    InstanceConfig config = loadConfig();
                    System.out.println("当前状态：" + (owned(config) ? "运行中" : "未运行"));
                } catch (ToolException e) {
                    System.out.println("当前状态：无法读取（" + e.getMessage() + "）");
                }
                System.out.println("1. 查看状态 (status)");
                System.out.println("2. 启动实例 (start)");
                System.out.println("3. 停止实例 (stop)");
                System.out.println("0. 退出 (exit)");
                System.out.print("请选择：");
                if (!scanner.hasNextLine()) {
                    System.out.println("输入已结束，程序退出。");
                    return;
                }
                String choice = scanner.nextLine().trim().toLowerCase(Locale.ROOT);
                if ("0".equals(choice) || "exit".equals(choice) || "quit".equals(choice)) {
                    System.out.println("已退出。");
                    return;
                }
                String action;
                if ("1".equals(choice) || "status".equals(choice)) {
                    action = "status";
                } else if ("2".equals(choice) || "start".equals(choice)) {
                    action = "start";
                } else if ("3".equals(choice) || "stop".equals(choice)) {
                    action = "stop";
                } else {
                    System.err.println("无效选项，请输入 1、2、3 或 0。");
                    continue;
                }
                try {
                    execute(action);
                } catch (ToolException e) {
                    System.err.println(e.getMessage());
                }
            }
        }
    }

    private void execute(String action) {
        InstanceConfig config = loadConfig();
        if ("status".equals(action)) {
            System.out.println("任务19 MySQL：" + (owned(config) ? "运行中" : "未运行"));
        } else if ("stop".equals(action)) {
            stop(config);
        } else if ("start".equals(action)) {
            start(config);
        }
    }

    private void ensureConfigured() {
        if (!Files.isRegularFile(instanceFile) || !Files.isRegularFile(initializedFile)) {
            throw new ToolException(UNCONFIGURED_MSG);
        }
    }

    private InstanceConfig loadConfig() {
        ensureConfigured();
        String json;
        try {
            json = new String(Files.readAllBytes(instanceFile), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new ToolException("读取实例配置失败：" + instanceFile);
        }
        Map<String, Object> raw = JsonCodec.parseObject(json);
        String basedir = requireString(raw, "basedir");
        String socket = requireString(raw, "socket");
        String port = requirePort(raw, "port");
        Path binDir = Paths.get(basedir).resolve("bin");
        return new InstanceConfig(raw, basedir, binDir, socket, port);
    }

    private static String requireString(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (!(value instanceof String) || ((String) value).trim().isEmpty()) {
            throw new ToolException("instance.json 缺少有效字段：" + key);
        }
        return (String) value;
    }

    private static String requirePort(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (value instanceof Number) {
            return String.valueOf(((Number) value).longValue());
        }
        if (value instanceof String && !((String) value).trim().isEmpty()) {
            return ((String) value).trim();
        }
        throw new ToolException("instance.json 缺少有效字段：" + key);
    }

    /** 校验当前端口/套接字对应的 MySQL 数据目录是否属于本任务，避免误操作其他实例。 */
    private boolean owned(InstanceConfig config) {
        List<String> command = new ArrayList<>();
        command.add(resolveBinary(config.binDir, "mysql").toString());
        command.add("--defaults-extra-file=" + rootCnfFile.toString());
        command.add("--batch");
        command.add("--skip-column-names");
        command.add("-e");
        command.add("SELECT @@datadir");

        ProcessBuilder pb = new ProcessBuilder(command);
        pb.redirectError(nullFile());
        Process proc;
        try {
            proc = pb.start();
            String output = readAllUtf8(proc.getInputStream()).trim();
            int exitCode = proc.waitFor();
            if (exitCode != 0 || output.isEmpty()) {
                return false;
            }
            return canonicalPath(Paths.get(output)).equals(canonicalPath(dbDir));
        } catch (IOException e) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private void stop(InstanceConfig config) {
        if (!owned(config)) {
            throw new ToolException("未找到本任务运行中的实例，未停止任何服务。");
        }
        List<String> command = new ArrayList<>();
        command.add(resolveBinary(config.binDir, "mysqladmin").toString());
        command.add("--defaults-extra-file=" + rootCnfFile.toString());
        command.add("shutdown");

        ProcessBuilder pb = new ProcessBuilder(command);
        pb.redirectOutput(nullFile());
        try {
            int exitCode = pb.start().waitFor();
            if (exitCode != 0) {
                throw new ToolException("停止任务19独立MySQL实例失败，退出码：" + exitCode);
            }
        } catch (IOException e) {
            throw new ToolException("停止任务19独立MySQL实例失败：" + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ToolException("停止操作被中断。");
        }
        System.out.println("已停止任务19独立MySQL实例。");
    }

    private void start(InstanceConfig config) {
        if (owned(config)) {
            System.out.println("任务19实例已经运行。");
            return;
        }
        List<String> command = new ArrayList<>();
        // 非 Windows 环境通过 nohup 忽略 SIGHUP，避免 IDEA 结束本工具后误杀后台 mysqld。
        if (!IS_WINDOWS) {
            Path nohup = Paths.get("/usr/bin/nohup");
            if (Files.isExecutable(nohup)) {
                command.add(nohup.toString());
            }
        }
        command.add(resolveBinary(config.binDir, "mysqld").toString());
        command.add("--no-defaults");
        command.add("--basedir=" + config.basedir);
        command.add("--datadir=" + dbDir.toString());
        command.add("--socket=" + config.socket);
        command.add("--port=" + config.port);
        command.add("--bind-address=127.0.0.1");
        command.add("--mysqlx=0");
        command.add("--skip-log-bin");
        command.add("--pid-file=" + pidFile.toString());
        command.add("--log-error=" + errorLogFile.toString());

        ProcessBuilder pb = new ProcessBuilder(command);
        pb.redirectInput(nullFile());
        File logFile = serverLogFile.toFile();
        pb.redirectOutput(ProcessBuilder.Redirect.appendTo(logFile));
        pb.redirectError(ProcessBuilder.Redirect.appendTo(logFile));

        Process proc;
        try {
            proc = pb.start();
        } catch (IOException e) {
            throw new ToolException("启动失败，见data/mysql-local/error.log；未操作其他实例。");
        }

        for (int i = 0; i < 120; i++) {
            if (owned(config)) {
                Long pid = readServerPid();
                if (pid != null) {
                    config.raw.put("pid", pid);
                    saveConfig(config.raw);
                }
                System.out.println("任务19独立MySQL已启动。");
                return;
            }
            if (!proc.isAlive()) {
                throw new ToolException("启动失败，见data/mysql-local/error.log；未操作其他实例。");
            }
            try {
                Thread.sleep(250L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new ToolException("启动等待被中断。");
            }
        }
        throw new ToolException("启动超时，请检查本任务日志。");
    }

    /** 读取 mysqld 写入的 PID 文件，JDK 8 无 Process.pid()，故通过 server.pid 同步。 */
    private Long readServerPid() {
        for (int attempt = 0; attempt < 5; attempt++) {
            try {
                if (Files.isRegularFile(pidFile)) {
                    String text = new String(Files.readAllBytes(pidFile), StandardCharsets.UTF_8).trim();
                    if (!text.isEmpty()) {
                        return Long.valueOf(text);
                    }
                }
            } catch (IOException | NumberFormatException ignored) {
                // PID 文件可能仍在落盘，短暂重试后若仍不可读则保持原值。
            }
            try {
                Thread.sleep(100L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return null;
            }
        }
        return null;
    }

    private void saveConfig(Map<String, Object> raw) {
        String formatted = JsonCodec.formatObject(raw);
        try {
            Files.write(instanceFile, formatted.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new ToolException("实例已启动，但写回 instance.json 失败：" + e.getMessage());
        }
    }

    private static Path resolveBinary(Path binDir, String name) {
        if (IS_WINDOWS) {
            Path exe = binDir.resolve(name + ".exe");
            if (Files.exists(exe)) {
                return exe;
            }
        }
        return binDir.resolve(name);
    }

    private static File nullFile() {
        return new File(IS_WINDOWS ? "NUL" : "/dev/null");
    }

    private static Path canonicalPath(Path path) {
        try {
            return path.toRealPath();
        } catch (IOException e) {
            return path.toAbsolutePath().normalize();
        }
    }

    private static String readAllUtf8(InputStream in) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] chunk = new byte[4096];
        int len;
        while ((len = in.read(chunk)) != -1) {
            buffer.write(chunk, 0, len);
        }
        return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
    }

    private static final class InstanceConfig {
        final Map<String, Object> raw;
        final String basedir;
        final Path binDir;
        final String socket;
        final String port;

        InstanceConfig(Map<String, Object> raw, String basedir, Path binDir, String socket, String port) {
            this.raw = raw;
            this.basedir = basedir;
            this.binDir = binDir;
            this.socket = socket;
            this.port = port;
        }
    }

    private static final class ToolException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        ToolException(String message) {
            super(message);
        }
    }

    /** 轻量扁平 JSON 对象编解码器：保留键顺序并支持标准转义，避免引入第三方 JSON 库。 */
    private static final class JsonCodec {
        private final String input;
        private int pos;

        private JsonCodec(String input) {
            this.input = input;
        }

        static Map<String, Object> parseObject(String json) {
            JsonCodec parser = new JsonCodec(json);
            parser.skipWhitespace();
            parser.expect('{');
            Map<String, Object> map = new LinkedHashMap<>();
            parser.skipWhitespace();
            if (parser.peek() == '}') {
                parser.pos++;
                parser.skipWhitespace();
                parser.ensureEnd();
                return map;
            }
            while (true) {
                parser.skipWhitespace();
                String key = parser.parseString();
                parser.skipWhitespace();
                parser.expect(':');
                parser.skipWhitespace();
                Object value = parser.parseValue();
                map.put(key, value);
                parser.skipWhitespace();
                char ch = parser.peek();
                if (ch == ',') {
                    parser.pos++;
                } else if (ch == '}') {
                    parser.pos++;
                    break;
                } else {
                    throw new ToolException("instance.json 格式错误，期望 ',' 或 '}'，位置：" + parser.pos);
                }
            }
            parser.skipWhitespace();
            parser.ensureEnd();
            return map;
        }

        static String formatObject(Map<String, Object> map) {
            StringBuilder sb = new StringBuilder();
            sb.append("{\n");
            int index = 0;
            int size = map.size();
            for (Map.Entry<String, Object> entry : map.entrySet()) {
                sb.append("  ");
                appendEscapedString(sb, entry.getKey());
                sb.append(": ");
                appendValue(sb, entry.getValue());
                if (++index < size) {
                    sb.append(',');
                }
                sb.append('\n');
            }
            sb.append('}');
            return sb.toString();
        }

        private static void appendValue(StringBuilder sb, Object value) {
            if (value == null) {
                sb.append("null");
            } else if (value instanceof String) {
                appendEscapedString(sb, (String) value);
            } else if (value instanceof Number || value instanceof Boolean) {
                sb.append(value.toString());
            } else {
                appendEscapedString(sb, value.toString());
            }
        }

        private static void appendEscapedString(StringBuilder sb, String value) {
            sb.append('"');
            for (int i = 0; i < value.length(); i++) {
                char c = value.charAt(i);
                switch (c) {
                    case '"': sb.append("\\\""); break;
                    case '\\': sb.append("\\\\"); break;
                    case '\b': sb.append("\\b"); break;
                    case '\f': sb.append("\\f"); break;
                    case '\n': sb.append("\\n"); break;
                    case '\r': sb.append("\\r"); break;
                    case '\t': sb.append("\\t"); break;
                    default:
                        if (c < 0x20) {
                            sb.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                        } else {
                            sb.append(c);
                        }
                }
            }
            sb.append('"');
        }

        private Object parseValue() {
            char ch = peek();
            if (ch == '"') {
                return parseString();
            }
            if (ch == 't' && input.startsWith("true", pos)) {
                pos += 4;
                return Boolean.TRUE;
            }
            if (ch == 'f' && input.startsWith("false", pos)) {
                pos += 5;
                return Boolean.FALSE;
            }
            if (ch == 'n' && input.startsWith("null", pos)) {
                pos += 4;
                return null;
            }
            if (ch == '-' || (ch >= '0' && ch <= '9')) {
                return parseNumber();
            }
            throw new ToolException("instance.json 包含不支持的值类型，位置：" + pos);
        }

        private String parseString() {
            expect('"');
            StringBuilder sb = new StringBuilder();
            while (pos < input.length()) {
                char ch = input.charAt(pos++);
                if (ch == '"') {
                    return sb.toString();
                }
                if (ch == '\\') {
                    if (pos >= input.length()) {
                        throw new ToolException("instance.json 字符串转义未结束。");
                    }
                    char esc = input.charAt(pos++);
                    switch (esc) {
                        case '"': sb.append('"'); break;
                        case '\\': sb.append('\\'); break;
                        case '/': sb.append('/'); break;
                        case 'b': sb.append('\b'); break;
                        case 'f': sb.append('\f'); break;
                        case 'n': sb.append('\n'); break;
                        case 'r': sb.append('\r'); break;
                        case 't': sb.append('\t'); break;
                        case 'u':
                            if (pos + 4 > input.length()) {
                                throw new ToolException("instance.json Unicode 转义长度不足。");
                            }
                            String hex = input.substring(pos, pos + 4);
                            pos += 4;
                            try {
                                sb.append((char) Integer.parseInt(hex, 16));
                            } catch (NumberFormatException e) {
                                throw new ToolException("instance.json Unicode 转义非法：\\u" + hex);
                            }
                            break;
                        default:
                            throw new ToolException("instance.json 非法转义字符：\\" + esc);
                    }
                } else {
                    sb.append(ch);
                }
            }
            throw new ToolException("instance.json 字符串未闭合。");
        }

        private Number parseNumber() {
            int start = pos;
            if (peek() == '-') {
                pos++;
            }
            if (pos >= input.length() || !isDigit(input.charAt(pos))) {
                throw new ToolException("instance.json 数字格式错误，位置：" + start);
            }
            while (pos < input.length() && isDigit(input.charAt(pos))) {
                pos++;
            }
            boolean isFloat = false;
            if (pos < input.length() && input.charAt(pos) == '.') {
                isFloat = true;
                pos++;
                while (pos < input.length() && isDigit(input.charAt(pos))) {
                    pos++;
                }
            }
            if (pos < input.length() && (input.charAt(pos) == 'e' || input.charAt(pos) == 'E')) {
                isFloat = true;
                pos++;
                if (pos < input.length() && (input.charAt(pos) == '+' || input.charAt(pos) == '-')) {
                    pos++;
                }
                while (pos < input.length() && isDigit(input.charAt(pos))) {
                    pos++;
                }
            }
            String token = input.substring(start, pos);
            try {
                return isFloat ? (Number) Double.valueOf(token) : Long.valueOf(token);
            } catch (NumberFormatException e) {
                throw new ToolException("instance.json 数字超出范围：" + token);
            }
        }

        private void skipWhitespace() {
            while (pos < input.length()) {
                char c = input.charAt(pos);
                if (c == ' ' || c == '\t' || c == '\n' || c == '\r') {
                    pos++;
                } else {
                    break;
                }
            }
        }

        private char peek() {
            if (pos >= input.length()) {
                throw new ToolException("instance.json 意外结束。");
            }
            return input.charAt(pos);
        }

        private void expect(char expected) {
            char actual = peek();
            if (actual != expected) {
                throw new ToolException("instance.json 格式错误，期望 '" + expected + "'，实际 '" + actual + "'。");
            }
            pos++;
        }

        private void ensureEnd() {
            if (pos != input.length()) {
                throw new ToolException("instance.json 末尾存在多余内容，位置：" + pos);
            }
        }

        private static boolean isDigit(char c) {
            return c >= '0' && c <= '9';
        }
    }
}
