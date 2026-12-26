package com.campus.reservation.dao;

import com.campus.reservation.entity.User;

import com.campus.reservation.common.util.BusinessLock;
import java.util.stream.Collectors;
import java.io.IOException;
import com.campus.reservation.common.util.DbStore;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** User 数据库访问：持有内存集合并同步MySQL用户表，不判断角色和业务状态。 */
public final class DBUserDao implements UserDao {
    private static final DBUserDao INSTANCE;
    private static final IOException INITIALIZATION_ERROR;

    // 饿汉初始化只读取一次；保留错误供入口报告具体数据库。
    static {
        DBUserDao instance = null;
        IOException error = null;
        try {
            instance = new DBUserDao();
        } catch (IOException e) {
            error = e;
        }
        INSTANCE = instance;
        INITIALIZATION_ERROR = error;
    }
    // 集合同时充当固定监视器；保存时更新内容，不能替换锁对象。
    private final List<User> items = new ArrayList<>();

    /** 启动时加载当前配置的数据库，损坏记录交由入口报告。 */
    private DBUserDao() throws IOException {
        synchronized (items) { items.addAll(readRecords()); }
    }

    /** 获取唯一实例；加载失败时保留原始 IO 错误。 */
    public static DBUserDao getInstance() throws IOException {
        if (INITIALIZATION_ERROR != null) {
            throw INITIALIZATION_ERROR;
        }
        return INSTANCE;
    }

    /** 按业务锁→集合锁顺序复制实体，调用方的增删和 setter 均不影响 DAO 缓存。 */
    public List<User> findAll() {
        synchronized (BusinessLock.MONITOR) {
            synchronized (items) {
                return items.stream().map(DBUserDao::copy).collect(Collectors.toList());
            }
        }
    }

    /** 按主键检索；不存在使用 Optional 表达，业务层决定失败消息。 */
    public Optional<User> findByUsername(String key) {
        synchronized (BusinessLock.MONITOR) {
            synchronized (items) {
                return items.stream().filter(Objects::nonNull)
                        .filter(item -> Objects.equals(key, item.getUsername())).findFirst().map(DBUserDao::copy);
            }
        }
    }

    /** 插入前检查主键，落盘成功后才更新集合内容。 */
    public void insert(User item) throws IOException {
        synchronized (BusinessLock.MONITOR) {
            synchronized (items) {
                if (findByUsername(item.getUsername()).isPresent()) {
                    throw new IOException("数据主键已存在。");
                }
                List<User> updated = findAll();
                updated.add(item);
                saveAll(updated);
            }
        }
    }

    /** 按主键替换一条记录，不在原实体上修改字段。 */
    public void update(User item) throws IOException {
        synchronized (BusinessLock.MONITOR) {
            synchronized (items) {
                User existing = findByUsername(item.getUsername())
                        .orElseThrow(() -> new IOException("待更新记录不存在。"));
                List<User> updated = findAll();
                for (int i = 0; i < updated.size(); i++) {
                    if (Objects.equals(updated.get(i).getUsername(), existing.getUsername())) { updated.set(i, item); break; }
                }
                saveAll(updated);
            }
        }
    }

    /** 按主键删除，预约关联和权限由业务层预先校验。 */
    public void delete(String key) throws IOException {
        synchronized (BusinessLock.MONITOR) {
            synchronized (items) {
                User existing = findByUsername(key)
                        .orElseThrow(() -> new IOException("待删除记录不存在。"));
                List<User> updated = findAll();
                updated.removeIf(row -> Objects.equals(row.getUsername(), existing.getUsername()));
                saveAll(updated);
            }
        }
    }

    /** 按统一锁顺序保存候选集合；提交数据库事务成功才更新固定集合，支持联动失败补偿。 */
    public void saveAll(List<User> updated) throws IOException {
        synchronized (BusinessLock.MONITOR) {
            synchronized (items) {
                List<User> snapshot = updated.stream().map(DBUserDao::copy).collect(Collectors.toList());
                writeRecords(snapshot);
                items.clear();
                items.addAll(snapshot);
            }
        }
    }

    /** 首次创建空数据库，并将全部合法记录还原为用户集合。 */
    private static List<User> readRecords() throws IOException {
        List<User> result=new ArrayList<>(); int index=0;
        for(String[] row:DbStore.read(DbStore.Table.USER)) {
            String line=java.util.Arrays.stream(row).map(com.campus.reservation.utils.FileUtil::escape).collect(Collectors.joining("\t"));
            result.add(RowCodec.parseUser(line,++index));
        }
        return result;
    }

    /** 事务保存完整用户候选集合，提交后才发布缓存。 */
    private static void writeRecords(List<User> users) throws IOException {
        List<String[]> rows=new ArrayList<>();
        for(User r:users) { rows.add(RowCodec.encode(r)); }
        DbStore.write(DbStore.Table.USER, rows);
    }

    /** 所有字段均为不可变值类型，构造副本可隔离实体的 setter。 */
    private static User copy(User r) {
        return new User(r.getUsername(), r.getPassword(), r.getRole(), r.getRegisterTime());
    }

}
