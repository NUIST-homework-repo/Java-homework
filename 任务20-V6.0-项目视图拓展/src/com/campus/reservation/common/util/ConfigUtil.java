package com.campus.reservation.common.util;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;
/** 每个JVM只读取一次配置；修改后重启生效，不需要重新编译。 */
public final class ConfigUtil {
    private static final Properties CONFIG = load();
    private ConfigUtil() { }
    /** 演示配置可提交，本机覆盖文件由Git忽略；读取失败整体安全回退。 */
    private static Properties load() {
        Properties values = new Properties();
        Path base = Paths.get("application.properties");
        try {
            if (!Files.isRegularFile(base)) {
                StorageNotice.add("配置文件缺失，已使用本任务的文件存储。");
                values.setProperty("storageType", "file"); return values;
            }
            read(base, values);
            Path local = Paths.get("application-local.properties");
            if (Files.exists(local)) { read(local, values); }
        } catch (IOException | IllegalArgumentException e) {
            values.clear();
            StorageNotice.add("配置文件无法读取，已使用本任务的文件存储；请检查配置文件。");
        }
        String type = values.getProperty("storageType", "file").trim();
        values.setProperty("storageType", type); return values;
    }
    /** 使用UTF-8读取，不把属性值或异常内容输出到提示。 */
    private static void read(Path file, Properties values) throws IOException {
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) { values.load(reader); }
    }
    /** 返回启动时规范化的配置值，合法性由DAO工厂判断。 */
    public static String storageType() { return CONFIG.getProperty("storageType"); }
    /** 获取数据库属性；密码保留前后空格，不能trim破坏凭据。 */
    public static String get(String key, String fallback) { return CONFIG.getProperty(key, fallback); }
}
