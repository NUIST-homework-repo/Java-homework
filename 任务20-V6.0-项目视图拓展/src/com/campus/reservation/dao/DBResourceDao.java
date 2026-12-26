package com.campus.reservation.dao;

import com.campus.reservation.entity.CampusResource;

import com.campus.reservation.common.util.BusinessLock;
import java.util.stream.Collectors;
import java.io.IOException;
import com.campus.reservation.common.util.DbStore;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** CampusResource 数据访问：持有内存集合并维护 resource.txt，不判断角色和业务状态。 */
public final class DBResourceDao implements ResourceDao {
    private static final DBResourceDao INSTANCE;
    private static final IOException INITIALIZATION_ERROR;

    // 饿汉初始化只读取一次；保留错误供入口报告具体数据库。
    static {
        DBResourceDao instance = null;
        IOException error = null;
        try {
            instance = new DBResourceDao();
        } catch (IOException e) {
            error = e;
        }
        INSTANCE = instance;
        INITIALIZATION_ERROR = error;
    }
    // 集合同时充当固定监视器；保存时更新内容，不能替换锁对象。
    private final List<CampusResource> items = new ArrayList<>();

    /** 启动时加载当前配置的数据库，损坏记录交由入口报告。 */
    private DBResourceDao() throws IOException {
        synchronized (items) { items.addAll(readRecords()); }
    }

    /** 获取唯一实例；加载失败时保留原始 IO 错误。 */
    public static DBResourceDao getInstance() throws IOException {
        if (INITIALIZATION_ERROR != null) {
            throw INITIALIZATION_ERROR;
        }
        return INSTANCE;
    }

    /** 按业务锁→集合锁顺序复制实体，调用方的增删和 setter 均不影响 DAO 缓存。 */
    public List<CampusResource> findAll() {
        synchronized (BusinessLock.MONITOR) {
            synchronized (items) {
                return items.stream().map(DBResourceDao::copy).collect(Collectors.toList());
            }
        }
    }

    /** 按主键检索；不存在使用 Optional 表达，业务层决定失败消息。 */
    public Optional<CampusResource> findById(String key) {
        synchronized (BusinessLock.MONITOR) {
            synchronized (items) {
                return items.stream().filter(Objects::nonNull)
                        .filter(item -> Objects.equals(key, item.getId())).findFirst().map(DBResourceDao::copy);
            }
        }
    }

    /** 插入前检查主键，落盘成功后才更新集合内容。 */
    public void insert(CampusResource item) throws IOException {
        synchronized (BusinessLock.MONITOR) {
            synchronized (items) {
                if (findById(item.getId()).isPresent()) {
                    throw new IOException("数据主键已存在。");
                }
                List<CampusResource> updated = findAll();
                updated.add(item);
                saveAll(updated);
            }
        }
    }

    /** 按主键替换一条记录，不在原实体上修改字段。 */
    public void update(CampusResource item) throws IOException {
        synchronized (BusinessLock.MONITOR) {
            synchronized (items) {
                CampusResource existing = findById(item.getId())
                        .orElseThrow(() -> new IOException("待更新记录不存在。"));
                List<CampusResource> updated = findAll();
                for (int i = 0; i < updated.size(); i++) {
                    if (Objects.equals(updated.get(i).getId(), existing.getId())) { updated.set(i, item); break; }
                }
                saveAll(updated);
            }
        }
    }

    /** 按主键删除，预约关联和权限由业务层预先校验。 */
    public void delete(String key) throws IOException {
        synchronized (BusinessLock.MONITOR) {
            synchronized (items) {
                CampusResource existing = findById(key)
                        .orElseThrow(() -> new IOException("待删除记录不存在。"));
                List<CampusResource> updated = findAll();
                updated.removeIf(row -> Objects.equals(row.getId(), existing.getId()));
                saveAll(updated);
            }
        }
    }

    /** 按统一锁顺序保存候选集合；提交数据库事务成功才更新固定集合，支持联动失败补偿。 */
    public void saveAll(List<CampusResource> updated) throws IOException {
        synchronized (BusinessLock.MONITOR) {
            synchronized (items) {
                List<CampusResource> snapshot = updated.stream().map(DBResourceDao::copy).collect(Collectors.toList());
                writeRecords(snapshot);
                items.clear();
                items.addAll(snapshot);
            }
        }
    }

    /** 读取资源表并严格解析字段，异常交由启动边界提示。 */
    private static List<CampusResource> readRecords() throws IOException {
        List<CampusResource> result=new ArrayList<>(); int index=0;
        for(String[] row:DbStore.read(DbStore.Table.RESOURCE)) {
            String line=java.util.Arrays.stream(row).map(com.campus.reservation.utils.FileUtil::escape).collect(Collectors.joining("\t"));
            result.add(RowCodec.parseResource(line,++index));
        }
        return result;
    }

    /** 事务保存候选资源列表，失败不修改缓存。 */
    private static void writeRecords(List<CampusResource> resources) throws IOException {
        List<String[]> rows=new ArrayList<>();
        for(CampusResource r:resources) { rows.add(RowCodec.encode(r)); }
        DbStore.write(DbStore.Table.RESOURCE, rows);
    }

    /** 所有字段均为不可变值类型，构造副本可隔离实体的 setter。 */
    private static CampusResource copy(CampusResource r) {
        return new CampusResource(r.getId(), r.getName(), r.getType(), r.getStatus(), r.getLocation());
    }

}
