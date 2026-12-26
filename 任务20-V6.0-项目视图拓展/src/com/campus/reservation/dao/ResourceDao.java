package com.campus.reservation.dao;

import com.campus.reservation.entity.CampusResource;
import java.io.IOException;
import java.util.List;
import java.util.Optional;

/** Resource持久化契约：服务只依赖CRUD与副本语义，不依赖存储介质。 */
public interface ResourceDao {
    /** 获取独立快照，调用者修改不影响持久化缓存。 */
    List<CampusResource> findAll();
    /** 获取独立快照，调用者修改不影响持久化缓存。 */
    Optional<CampusResource> findById(String key);
    /** 同步保存，失败不发布新缓存；异常由原业务层处理。 */
    void insert(CampusResource item) throws IOException;
    /** 同步保存，失败不发布新缓存；异常由原业务层处理。 */
    void update(CampusResource item) throws IOException;
    /** 同步保存，失败不发布新缓存；异常由原业务层处理。 */
    void delete(String key) throws IOException;
    /** 同步保存，失败不发布新缓存；异常由原业务层处理。 */
    void saveAll(List<CampusResource> updated) throws IOException;
}
