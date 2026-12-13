package com.campus.reservation.dao;

import com.campus.reservation.entity.ReserveRecord;
import java.io.IOException;
import java.util.List;
import java.util.Optional;

/** ReserveRecord持久化契约：服务只依赖CRUD与副本语义，不依赖存储介质。 */
public interface ReserveRecordDao {
    /** 获取独立快照，调用者修改不影响持久化缓存。 */
    List<ReserveRecord> findAll();
    /** 获取独立快照，调用者修改不影响持久化缓存。 */
    Optional<ReserveRecord> findByRecordId(String key);
    /** 同步保存，失败不发布新缓存；异常由原业务层处理。 */
    void insert(ReserveRecord item) throws IOException;
    /** 同步保存，失败不发布新缓存；异常由原业务层处理。 */
    void update(ReserveRecord item) throws IOException;
    /** 同步保存，失败不发布新缓存；异常由原业务层处理。 */
    void delete(String key) throws IOException;
    /** 同步保存，失败不发布新缓存；异常由原业务层处理。 */
    void saveAll(List<ReserveRecord> updated) throws IOException;
}
