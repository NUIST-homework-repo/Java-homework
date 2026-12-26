package com.campus.reservation.common.util;
import com.campus.reservation.common.util.DbStore.Table;
import com.campus.reservation.dao.RowCodec;
import com.campus.reservation.utils.FileUtil;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
/** 离线双向迁移：按主键合并，冲突拒绝且保留双方备份，不静默覆盖目标新记录。 */
public final class StorageMigration {
    private StorageMigration() { }
    /** 将固定业务表映射到当前任务的兼容文本文件。 */
    public static String filename(Table table) {
        return table==Table.USER?"user.txt":table==Table.RESOURCE?"resource.txt":"reserve.txt";
    }
    /** 调用前必须关闭业务程序；默认目标为当前任务，不接受跨任务运行路径。 */
    public static Path migrate(boolean toDatabase) throws IOException {
        Path parent=Paths.get("data","storage-migration"); Files.createDirectories(parent);
        Path backup=Files.createTempDirectory(parent,"backup-");
        // 任何解析或合并前先保全原文件，损坏数据也不会丢失。
        for(Table table:Table.values()) {
            Path file=Paths.get(filename(table));
            if(Files.exists(file)) { Files.copy(file,backup.resolve(filename(table)+".original")); }
        }
        Path logs=Paths.get("operation_log.txt");
        if(Files.isRegularFile(logs)) { Files.copy(logs,backup.resolve("operation_log.txt.original")); }
        Map<Table,List<String[]>> database=DbStore.readAll();
        for(Table table:Table.values()) { write(backup.resolve(filename(table)+".database"),database.get(table)); }
        Map<Table,List<String[]>> files=new LinkedHashMap<>();
        for(Table table:Table.values()) { files.put(table,readStrict(Paths.get(filename(table)),table)); }
        Map<Table,List<String[]>> result=new LinkedHashMap<>();
        try {
            for(Table table:Table.values()) {
                result.put(table, merge(table, toDatabase?database.get(table):files.get(table), toDatabase?files.get(table):database.get(table)));
            }
            validateLinks(result);
        } catch(IOException e) {
            Files.write(backup.resolve("result.txt"),Arrays.asList("REFUSED: 主键/关联冲突，双方原值保留；没有修改目标。"),StandardCharsets.UTF_8); throw e;
        }
        if(toDatabase) { DbStore.writeAll(result); }
        else {
            // 三份暂存文件全部写好后再替换；失败时恢复原件及原来不存在的状态。
            for(Table table:Table.values()) { write(backup.resolve(filename(table)+".candidate"),result.get(table)); }
            List<Table> replaced=new ArrayList<>();
            try {
                for(Table table:Table.values()) {
                    FileUtil.replaceFile(backup.resolve(filename(table)+".candidate"),Paths.get(filename(table)));
                    replaced.add(table);
                }
            } catch(IOException e) {
                for(Table table:replaced) {
                    Path original=backup.resolve(filename(table)+".original"), target=Paths.get(filename(table));
                    try {
                        if(Files.exists(original)) { Files.copy(original,target,StandardCopyOption.REPLACE_EXISTING); }
                        else { Files.deleteIfExists(target); }
                    } catch(IOException rollback) { e.addSuppressed(rollback); }
                }
                throw new IOException("文件迁移失败，请先核对备份再重试，未确认多文件回退成功。",e);
            }
        }
        List<String> summary=new ArrayList<>(); summary.add(toDatabase?"PASS file-to-db":"PASS db-to-file");
        for(Table table:Table.values()) { summary.add(table.name()+"="+result.get(table).size()); }
        Files.write(backup.resolve("result.txt"),summary,StandardCharsets.UTF_8); return backup;
    }
    /** 缺失源文件表示没有可导入的记录，不表示删除目标；冲突不选择先后版本。 */
    public static List<String[]> readStrict(Path file,Table table) throws IOException {
        List<String[]> result=new ArrayList<>(); if(!Files.exists(file)) { return result; }
        int number=0;
        for(String line:Files.readAllLines(file,StandardCharsets.UTF_8)) {
            line=FileUtil.stripBom(line,++number); if(!line.isEmpty()) { result.add(RowCodec.parse(table,line,number)); }
        }
        return merge(table,Collections.emptyList(),result);
    }
    /** 按主键幂等合并并校验字段；同键不同值拒绝覆盖。 */
    public static List<String[]> merge(Table table,List<String[]> target,List<String[]> source) throws IOException {
        Map<String,String[]> rows=new LinkedHashMap<>();
        List<String[]> combined=new ArrayList<>(target); combined.addAll(source);
        for(String[] raw:combined) {
            String[] row=RowCodec.parse(table,RowCodec.line(raw),1);
            String[] previous=rows.get(row[0]);
            if(previous!=null && !Arrays.equals(previous,row)) { throw new IOException("迁移存在主键字段冲突，请核对data/storage-migration双方备份；未覆盖目标。"); }
            rows.put(row[0],row);
        }
        return new ArrayList<>(rows.values());
    }
    /** 保留非PASS历史资源ID；通过预约必须能关联用户及资源，不创建虚假记录。 */
    /** 校验账号及有效预约的资源关联，历史终态资源允许已删除。 */
    public static void validateLinks(Map<Table,List<String[]>> rows) throws IOException {
        Set<String> users=new HashSet<>(), resources=new HashSet<>();
        for(String[] row:rows.get(Table.USER)) { users.add(row[0]); }
        for(String[] row:rows.get(Table.RESOURCE)) { resources.add(row[0]); }
        for(String[] row:rows.get(Table.RESERVE)) {
            if(!users.contains(row[2]) || (row[6].equals("PASS")&&!resources.contains(row[1]))) {
                throw new IOException("预约关联缺失，迁移未写入；请核对备份，不虚构账号或资源。");
            }
        }
    }
    /** 以兼容的UTF-8转义文本写出备份或迁移候选数据。 */
    private static void write(Path file,List<String[]> rows) throws IOException {
        List<String> lines=new ArrayList<>(); for(String[] row:rows) { lines.add(RowCodec.line(row)); }
        Files.write(file,lines,StandardCharsets.UTF_8);
    }
}
