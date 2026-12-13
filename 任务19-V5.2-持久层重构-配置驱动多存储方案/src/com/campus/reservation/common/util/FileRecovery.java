package com.campus.reservation.common.util;
import com.campus.reservation.utils.FileUtil;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
/** 文件容错：先完整备份，再保留可验证记录；主键冲突不擅自选择一方。 */
public final class FileRecovery {
    private FileRecovery() { }
    /** 单行解析契约，解析失败由恢复流程保留原始数据。 */
    @FunctionalInterface public interface Parser<T> {
        /** 将带行号的文本校验并转换为实体。 */
        T parse(String line, int number) throws IOException;
    }
    /** 合法记录写出契约，复用文件DAO的安全替换方式。 */
    @FunctionalInterface public interface Writer<T> {
        /** 完整写出已经核验的候选集合。 */
        void write(List<T> rows) throws IOException;
    }
    /** 空文件/缺失文件按空集合加载；全部损坏或冲突时保留原件并拒绝不安全恢复。 */
    public static <T> List<T> read(Path file, Parser<T> parser, Function<T,String> key, Writer<T> writer) throws IOException {
        return read(file, parser, key, writer, values -> true);
    }
    /** 调用方可拒绝危险的部分恢复，例如损坏管理员记录不能触发默认账号重建。 */
    public static <T> List<T> read(Path file, Parser<T> parser, Function<T,String> key, Writer<T> writer,
            java.util.function.Predicate<List<T>> repairAllowed) throws IOException {
        FileUtil.ensureFile(file);
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        Map<String,T> good = new LinkedHashMap<>(); Map<String,String> originals = new LinkedHashMap<>();
        int rejected = 0; boolean conflict = false;
        for (int i=0; i<lines.size(); i++) {
            String line = FileUtil.stripBom(lines.get(i), i+1);
            if (line.isEmpty()) { continue; }
            try {
                T value = parser.parse(line, i+1); String id = key.apply(value);
                if (good.containsKey(id)) {
                    rejected++; if (!line.equals(originals.get(id))) { conflict=true; }
                } else { good.put(id, value); originals.put(id, line); }
            } catch (IOException | IllegalArgumentException e) { rejected++; }
        }
        if (rejected>0) {
            Path directory = Paths.get("data", "recovery"); Files.createDirectories(directory);
            Path backup = Files.createTempDirectory(directory, "backup-").resolve(file.getFileName());
            Files.copy(file, backup, StandardCopyOption.COPY_ATTRIBUTES);
            if (conflict || good.isEmpty() || !repairAllowed.test(new ArrayList<>(good.values()))) {
                StorageNotice.add(file.getFileName()+" 存在冲突或没有可安全恢复的记录；原件已备份到data/recovery，未清空文件。");
                throw new IOException("文件需人工恢复："+file.getFileName());
            }
            writer.write(new ArrayList<>(good.values()));
            StorageNotice.add(file.getFileName()+" 已恢复有效记录；损坏/重复行保存在data/recovery完整备份中，请核对。");
        }
        return new ArrayList<>(good.values());
    }
}
