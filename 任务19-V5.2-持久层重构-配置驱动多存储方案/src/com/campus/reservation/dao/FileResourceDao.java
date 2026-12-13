package com.campus.reservation.dao;

import com.campus.reservation.entity.CampusResource;
import static com.campus.reservation.utils.FileUtil.*;

import com.campus.reservation.common.util.BusinessLock;
import java.util.stream.Collectors;
import java.io.BufferedWriter;
import java.io.IOException;
import com.campus.reservation.common.util.FileRecovery;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** CampusResource 数据访问：持有内存集合并维护 resource.txt，不判断角色和业务状态。 */
public final class FileResourceDao implements ResourceDao {
    private static final Path RESOURCE_FILE = Paths.get("resource.txt");
    private static final FileResourceDao INSTANCE;
    private static final IOException INITIALIZATION_ERROR;

    // 饿汉初始化只读取一次；保留错误供入口报告具体文件。
    static {
        FileResourceDao instance = null;
        IOException error = null;
        try {
            instance = new FileResourceDao();
        } catch (IOException e) {
            error = e;
        }
        INSTANCE = instance;
        INITIALIZATION_ERROR = error;
    }
    // 集合同时充当固定监视器；保存时更新内容，不能替换锁对象。
    private final List<CampusResource> items = new ArrayList<>();

    /** 启动时加载当前任务的文件，损坏记录交由入口报告。 */
    private FileResourceDao() throws IOException {
        synchronized (items) { items.addAll(readRecords()); }
    }

    /** 获取唯一实例；加载失败时保留原始 IO 错误。 */
    public static FileResourceDao getInstance() throws IOException {
        if (INITIALIZATION_ERROR != null) {
            throw INITIALIZATION_ERROR;
        }
        return INSTANCE;
    }

    /** 按业务锁→集合锁顺序复制实体，调用方的增删和 setter 均不影响 DAO 缓存。 */
    public List<CampusResource> findAll() {
        synchronized (BusinessLock.MONITOR) {
            synchronized (items) {
                return items.stream().map(FileResourceDao::copy).collect(Collectors.toList());
            }
        }
    }

    /** 按主键检索；不存在使用 Optional 表达，业务层决定失败消息。 */
    public Optional<CampusResource> findById(String key) {
        synchronized (BusinessLock.MONITOR) {
            synchronized (items) {
                return items.stream().filter(Objects::nonNull)
                        .filter(item -> Objects.equals(key, item.getId())).findFirst().map(FileResourceDao::copy);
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

    /** 按统一锁顺序保存候选集合；写盘成功才更新固定集合，支持联动失败补偿。 */
    public void saveAll(List<CampusResource> updated) throws IOException {
        synchronized (BusinessLock.MONITOR) {
            synchronized (items) {
                List<CampusResource> snapshot = updated.stream().map(FileResourceDao::copy).collect(Collectors.toList());
                writeRecords(snapshot);
                items.clear();
                items.addAll(snapshot);
            }
        }
    }

    /** 读取资源文件；可恢复行先备份再保留，主键冲突拒绝静默覆盖。 */
    private static List<CampusResource> readRecords() throws IOException {
        return FileRecovery.read(RESOURCE_FILE, RowCodec::parseResource,
                CampusResource::getId, FileResourceDao::writeRecords);
    }

    /** 保存候选资源列表，成功后才替换正式文件。 */
    private static void writeRecords(List<CampusResource> resources) throws IOException {
        Path target = RESOURCE_FILE.toAbsolutePath();
        Path temporary = Files.createTempFile(target.getParent(), "resource-", ".tmp");
        try {
            try (BufferedWriter writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
                for (CampusResource resource : resources) {
                    writer.write(escape(resource.getId()) + "\t" + escape(resource.getName())
                            + "\t" + escape(resource.getType()) + "\t" + escape(resource.getStatus())
                            + "\t" + escape(resource.getLocation()));
                    writer.newLine();
                }
            }
            replaceFile(temporary, target);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    /** 所有字段均为不可变值类型，构造副本可隔离实体的 setter。 */
    private static CampusResource copy(CampusResource r) {
        return new CampusResource(r.getId(), r.getName(), r.getType(), r.getStatus(), r.getLocation());
    }

}
