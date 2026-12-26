package com.campus.reservation.dao;
import java.io.IOException;
/** 存储提供者聚合三个业务DAO；工厂不把具体实现泄露到Service。 */
public interface StorageProvider {
    /** 配置中的存储名称。 */
    String storageType();
    /** 获取用户访问契约，不向Service泄露存储实现。 */
    UserDao users() throws IOException;
    /** 获取与该提供者相同介质的资源访问契约。 */
    ResourceDao resources() throws IOException;
    /** 获取与该提供者相同介质的预约访问契约。 */
    ReserveRecordDao reservations() throws IOException;
}
