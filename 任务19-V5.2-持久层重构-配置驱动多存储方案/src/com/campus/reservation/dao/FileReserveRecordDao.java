package com.campus.reservation.dao;

import com.campus.reservation.entity.ReserveRecord;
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

/** ReserveRecord 数据访问：持有内存集合并维护 reserve.txt，不判断角色和业务状态。 */
public final class FileReserveRecordDao implements ReserveRecordDao {
    private static final Path RESERVE_FILE = Paths.get("reserve.txt");
    private static final FileReserveRecordDao INSTANCE;
    private static final IOException INITIALIZATION_ERROR;

    // 饿汉初始化只读取一次；保留错误供入口报告具体文件。
    static {
        FileReserveRecordDao instance = null;
        IOException error = null;
        try {
            instance = new FileReserveRecordDao();
        } catch (IOException e) {
            error = e;
        }
        INSTANCE = instance;
        INITIALIZATION_ERROR = error;
    }
    // 集合同时充当固定监视器；保存时更新内容，不能替换锁对象。
    private final List<ReserveRecord> items = new ArrayList<>();

    /** 启动时加载当前任务的文件，损坏记录交由入口报告。 */
    private FileReserveRecordDao() throws IOException {
        synchronized (items) { items.addAll(readRecords()); }
    }

    /** 获取唯一实例；加载失败时保留原始 IO 错误。 */
    public static FileReserveRecordDao getInstance() throws IOException {
        if (INITIALIZATION_ERROR != null) {
            throw INITIALIZATION_ERROR;
        }
        return INSTANCE;
    }

    /** 按业务锁→集合锁顺序复制实体，调用方的增删和 setter 均不影响 DAO 缓存。 */
    public List<ReserveRecord> findAll() {
        synchronized (BusinessLock.MONITOR) {
            synchronized (items) {
                return items.stream().map(FileReserveRecordDao::copy).collect(Collectors.toList());
            }
        }
    }

    /** 按主键检索；不存在使用 Optional 表达，业务层决定失败消息。 */
    public Optional<ReserveRecord> findByRecordId(String key) {
        synchronized (BusinessLock.MONITOR) {
            synchronized (items) {
                return items.stream().filter(Objects::nonNull)
                        .filter(item -> Objects.equals(key, item.getRecordId())).findFirst().map(FileReserveRecordDao::copy);
            }
        }
    }

    /** 插入前检查主键，落盘成功后才更新集合内容。 */
    public void insert(ReserveRecord item) throws IOException {
        synchronized (BusinessLock.MONITOR) {
            synchronized (items) {
                if (findByRecordId(item.getRecordId()).isPresent()) {
                    throw new IOException("数据主键已存在。");
                }
                List<ReserveRecord> updated = findAll();
                updated.add(item);
                saveAll(updated);
            }
        }
    }

    /** 按主键替换一条记录，不在原实体上修改字段。 */
    public void update(ReserveRecord item) throws IOException {
        synchronized (BusinessLock.MONITOR) {
            synchronized (items) {
                ReserveRecord existing = findByRecordId(item.getRecordId())
                        .orElseThrow(() -> new IOException("待更新记录不存在。"));
                List<ReserveRecord> updated = findAll();
                for (int i = 0; i < updated.size(); i++) {
                    if (Objects.equals(updated.get(i).getRecordId(), existing.getRecordId())) { updated.set(i, item); break; }
                }
                saveAll(updated);
            }
        }
    }

    /** 按主键删除，预约关联和权限由业务层预先校验。 */
    public void delete(String key) throws IOException {
        synchronized (BusinessLock.MONITOR) {
            synchronized (items) {
                ReserveRecord existing = findByRecordId(key)
                        .orElseThrow(() -> new IOException("待删除记录不存在。"));
                List<ReserveRecord> updated = findAll();
                updated.removeIf(row -> Objects.equals(row.getRecordId(), existing.getRecordId()));
                saveAll(updated);
            }
        }
    }

    /** 按统一锁顺序保存候选集合；写盘成功才更新固定集合，支持联动失败补偿。 */
    public void saveAll(List<ReserveRecord> updated) throws IOException {
        synchronized (BusinessLock.MONITOR) {
            synchronized (items) {
                List<ReserveRecord> snapshot = updated.stream().map(FileReserveRecordDao::copy).collect(Collectors.toList());
                writeRecords(snapshot);
                items.clear();
                items.addAll(snapshot);
            }
        }
    }

    /** 兼容八列历史记录和十列审核记录；空文件表示当前没有预约。 */
    private static List<ReserveRecord> readRecords() throws IOException {
        return FileRecovery.read(RESERVE_FILE, RowCodec::parseReserveRecord,
                ReserveRecord::getRecordId, FileReserveRecordDao::writeRecords);
    }

    /** 统一写入十列，空审核时间保留为未知；转义避免破坏行列结构。 */
    private static void writeRecords(List<ReserveRecord> records) throws IOException {
        Path target = RESERVE_FILE.toAbsolutePath();
        Path temporary = Files.createTempFile(target.getParent(), "reserve-", ".tmp");
        try {
            try (BufferedWriter writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
                for (ReserveRecord record : records) {
                    writer.write(escape(record.getRecordId()) + "\t" + escape(record.getResourceId())
                            + "\t" + escape(record.getApplicantUsername()) + "\t" + record.getApplyTime()
                            + "\t" + record.getReserveStartTime() + "\t" + record.getReserveEndTime()
                            + "\t" + (record.getStatus() == null ? "" : record.getStatus().name())
                            + "\t" + escape(record.getRemark())
                            + "\t" + escape(record.getRejectReason())
                            + "\t" + (record.getAuditTime() == null ? "" : record.getAuditTime()));
                    writer.newLine();
                }
            }
            replaceFile(temporary, target);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    /** 所有字段均为不可变值类型，构造副本可隔离实体的 setter。 */
    private static ReserveRecord copy(ReserveRecord r) {
        return new ReserveRecord(r.getRecordId(), r.getResourceId(), r.getApplicantUsername(), r.getApplyTime(), r.getReserveStartTime(), r.getReserveEndTime(), r.getStatus(), r.getRemark(), r.getRejectReason(), r.getAuditTime());
    }

}
