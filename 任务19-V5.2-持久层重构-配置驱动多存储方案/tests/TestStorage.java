import com.campus.reservation.common.util.ConfigUtil;
import com.campus.reservation.common.util.DbStore;
import com.campus.reservation.common.util.DbStore.Table;
import com.campus.reservation.dao.RowCodec;
import java.sql.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
/** 测试专用：同一业务断言在文件和真实MySQL运行，故障注入只允许隔离测试库。 */
public final class TestStorage {
    private TestStorage() { }
    public static boolean db() { return "db".equals(ConfigUtil.storageType()); }
    public static Table table(String file) { return file.equals("user.txt")?Table.USER:file.equals("resource.txt")?Table.RESOURCE:Table.RESERVE; }
    public static String tableName(String file) { return file.equals("user.txt")?"campus_users":file.equals("resource.txt")?"campus_resources":"campus_reservations"; }
    /** 文件返回原始字节，数据库返回有序完整字段快照，绝不打印账号密码。 */
    public static byte[] snapshot(Path path) throws Exception {
        if(!db() || path.getFileName().toString().equals("operation_log.txt")) { return Files.readAllBytes(path); }
        List<String> rows=lines(path,StandardCharsets.UTF_8);
        return String.join("\n",rows).getBytes(StandardCharsets.UTF_8);
    }
    public static List<String> lines(Path path,java.nio.charset.Charset charset) throws Exception {
        if(!db() || path.getFileName().toString().equals("operation_log.txt")) { return Files.readAllLines(path,charset); }
        List<String> result=new ArrayList<>();
        for(String[] row:DbStore.read(table(path.toString()))) { result.add(RowCodec.line(row)); } return result;
    }
    /** 禁止对正式数据库进行故障注入或清空；配置来自测试运行器的隔离副本。 */
    public static Connection connection() throws Exception {
        String url=ConfigUtil.get("db.url","");
        if(!url.contains("/campus_task19_test?")) { throw new IllegalStateException("测试只允许campus_task19_test数据库"); }
        Class.forName(ConfigUtil.get("db.driver","com.mysql.cj.jdbc.Driver"));
        return DriverManager.getConnection(url,ConfigUtil.get("db.user",""),ConfigUtil.get("db.password",""));
    }
    public static void sql(String sql) throws Exception { try(Connection c=connection();Statement s=c.createStatement()) { s.execute(sql); } }
    public static void block(String file) throws Exception {
        if(db()) {
            sql("CREATE TRIGGER task19_fail_"+tableName(file)+" BEFORE DELETE ON "+tableName(file)+" FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='test only'");
            // 空表的DELETE不会触发，插入触发器保证任何写入均被拒绝。
            sql("CREATE TRIGGER task19_insert_"+tableName(file)+" BEFORE INSERT ON "+tableName(file)+" FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='test only'");
        } else {
            Path path=Paths.get(file); Files.move(path,Paths.get(file+".test-backup")); Files.createDirectory(path); Files.write(path.resolve("blocker"),new byte[]{1});
        }
    }
    public static void unblock(String file) throws Exception {
        if(db()) { sql("DROP TRIGGER IF EXISTS task19_fail_"+tableName(file)); sql("DROP TRIGGER IF EXISTS task19_insert_"+tableName(file)); }
        else { Path path=Paths.get(file); Files.delete(path.resolve("blocker")); Files.delete(path); Files.move(Paths.get(file+".test-backup"),path); }
    }
    public static void main(String[] args) throws Exception {
        if(args.length==1 && args[0].equals("reset")) {
            DbStore.initialize();
            for(String f:Arrays.asList("reserve.txt","resource.txt","user.txt")) {
                sql("DROP TRIGGER IF EXISTS task19_fail_"+tableName(f)); sql("DROP TRIGGER IF EXISTS task19_insert_"+tableName(f)); sql("DELETE FROM "+tableName(f));
            }
            System.out.println("PASS isolated database reset");
        }
    }
}
