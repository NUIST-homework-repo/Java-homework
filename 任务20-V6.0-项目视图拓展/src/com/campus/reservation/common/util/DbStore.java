package com.campus.reservation.common.util;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
/** 原生JDBC访问：固定表名、预编译参数、短连接、事务保存，不保存连接凭据到日志。 */
public final class DbStore {
    /** 列全部为非空文本；时间用ISO文本保留LocalDateTime纳秒及未知审核时间。 */
    public enum Table {
        USER("campus_users", new String[]{"username","password","role","register_time"}),
        RESOURCE("campus_resources",new String[]{"resource_id","name","type","status","location"}),
        RESERVE("campus_reservations",new String[]{"record_id","resource_id","applicant","apply_time","start_time","end_time","status","remark","reject_reason","audit_time"});
        final String name; final String[] columns;
        /** 固定表名和列名，避免把外部输入拼入SQL结构。 */
        Table(String name,String[] columns) { this.name=name; this.columns=columns; }
        /** 返回业务字段数，不包含用于保序的row_order。 */
        public int width() { return columns.length; }
    }
    private static boolean initialized;
    private static boolean uncertain;
    private DbStore() { }
    /** 使用本机覆盖配置；限定MySQL URL，连接与网络读写均设置有界等待。 */
    private static Connection connect() throws SQLException, IOException {
        if (uncertain) { throw new IOException("数据库事务状态未知，请停止操作并检查数据库后重启。"); }
        String driver=ConfigUtil.get("db.driver","com.mysql.cj.jdbc.Driver");
        String url=ConfigUtil.get("db.url","");
        if (!url.startsWith("jdbc:mysql://")) { throw new IOException("数据库URL无效，请检查本机配置。"); }
        try { Class.forName(driver); } catch (ClassNotFoundException | LinkageError e) { throw new IOException("缺少MySQL JDBC驱动，请检查lib目录。"); }
        Properties properties=new Properties();
        properties.setProperty("user",ConfigUtil.get("db.user","")); properties.setProperty("password",ConfigUtil.get("db.password",""));
        properties.setProperty("connectTimeout","3000"); properties.setProperty("socketTimeout","5000");
        properties.setProperty("characterEncoding","UTF-8");
        return DriverManager.getConnection(url,properties);
    }
    /** 只创建当前数据库中的固定业务表，不创建/删除数据库；现有表不重建。 */
    public static synchronized void initialize() throws IOException {
        if (initialized) { return; }
        try (Connection c=connect(); Statement s=c.createStatement()) {
            for (Table table:Table.values()) {
                StringBuilder sql=new StringBuilder("CREATE TABLE IF NOT EXISTS "+table.name+" (");
                for (int i=0;i<table.columns.length;i++) {
                    if(i>0) { sql.append(','); }
                    sql.append(table.columns[i]).append(i==0?" VARBINARY(1024) PRIMARY KEY":" LONGTEXT NOT NULL");
                }
                sql.append(", row_order INT NOT NULL) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin");
                s.executeUpdate(sql.toString());
            }
            initialized=true;
        } catch(SQLException e) { throw failure("数据库初始化失败，请检查连接、权限和表结构；未切换为文件存储。"); }
    }
    /** 顺序读取快照；同一事务同时读取三表，供迁移备份使用。 */
    public static Map<Table,List<String[]>> readAll() throws IOException {
        initialize();
        try(Connection c=connect()) {
            c.setAutoCommit(false); Map<Table,List<String[]>> result=new LinkedHashMap<>();
            for(Table table:Table.values()) { result.put(table,read(c,table)); }
            c.commit(); return result;
        } catch(SQLException e) { throw failure("数据库读取失败，请检查连接和权限后重试。"); }
    }
    /** 按保存顺序读取单表，连接用毕即关闭。 */
    public static List<String[]> read(Table table) throws IOException {
        initialize();
        try(Connection c=connect()) { return read(c,table); }
        catch(SQLException e) { throw failure("数据库读取失败，请检查连接和权限后重试。"); }
    }
    /** 复用给定连接读取，供单表查询和三表一致快照共用。 */
    private static List<String[]> read(Connection c,Table table) throws SQLException {
        List<String[]> rows=new ArrayList<>();
        try(PreparedStatement s=c.prepareStatement("SELECT "+String.join(",",table.columns)+" FROM "+table.name+" ORDER BY row_order" );ResultSet rs=s.executeQuery()) {
            while(rs.next()) { String[] row=new String[table.width()]; for(int i=0;i<row.length;i++) { row[i]=rs.getString(i+1); } rows.add(row); }
        }
        return rows;
    }
    /** 单表候选集合成功提交后，调用方才更新内存。 */
    public static void write(Table table,List<String[]> rows) throws IOException {
        Map<Table,List<String[]>> values=new LinkedHashMap<>(); values.put(table,rows); writeAll(values);
    }
    /** 迁移多表同一事务提交；回滚失败时封锁后续连接，不能假装已恢复。 */
    public static void writeAll(Map<Table,List<String[]>> tables) throws IOException {
        initialize();
        try(Connection c=connect()) {
            c.setAutoCommit(false);
            try {
                for(Map.Entry<Table,List<String[]>> entry:tables.entrySet()) {
                    Table table=entry.getKey();
                    try(Statement s=c.createStatement()) { s.executeUpdate("DELETE FROM "+table.name); }
                    String sql="INSERT INTO "+table.name+" ("+String.join(",",table.columns)+",row_order) VALUES ("+String.join(",",java.util.Collections.nCopies(table.width()+1,"?"))+")";
                    try(PreparedStatement s=c.prepareStatement(sql)) {
                        int order=0;
                        for(String[] row:entry.getValue()) {
                            if(row.length!=table.width()) { throw new SQLException("invalid width"); }
                            for(int i=0;i<row.length;i++) { s.setString(i+1,row[i]); }
                            s.setInt(row.length+1,order++); s.addBatch();
                        }
                        s.executeBatch();
                    }
                }
                try { c.commit(); }
                catch (SQLException e) { uncertain=true; throw e; }
            } catch(SQLException | RuntimeException e) {
                try { c.rollback(); } catch(SQLException rollback) { uncertain=true; }
                throw failure(uncertain?"数据库回滚失败，请停止操作并人工核对数据。":"数据库保存失败，当前事务已回滚；请检查连接、权限和字段后重试。");
            }
        } catch(SQLException e) { throw failure("数据库连接或事务确认失败，请核对数据库后重试；未降级写入文件。"); }
    }
    /** 不传播可能含URL/SQL/账号的底层异常；视图显示同一脱敏提示。 */
    private static IOException failure(String message) { StorageNotice.add(message); return new IOException(message); }
}
