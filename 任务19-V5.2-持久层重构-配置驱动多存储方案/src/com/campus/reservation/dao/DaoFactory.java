package com.campus.reservation.dao;
import com.campus.reservation.common.util.ConfigUtil;
import java.io.IOException;
/** 简单工厂按配置选择整个业务存储，禁止运行中逐DAO静默回退导致混存。 */
public final class DaoFactory {
    private static final StorageProvider PROVIDER = select();
    /** 内置两种提供者，新增方案可通过JDK ServiceLoader注册，无需修改Service或选择算法。 */
    private static StorageProvider select() {
        java.util.Map<String,StorageProvider> providers=new java.util.LinkedHashMap<>();
        providers.put("file",new FileProvider()); providers.put("db",new DatabaseProvider());
        try {
            for(StorageProvider provider:java.util.ServiceLoader.load(StorageProvider.class)) {
                String name=provider.storageType();
                if(name!=null && !providers.containsKey(name)) { providers.put(name,provider); }
            }
        } catch(java.util.ServiceConfigurationError e) {
            com.campus.reservation.common.util.StorageNotice.add("额外存储提供者无法加载，仍保留内置file/db方案。");
        }
        StorageProvider selected=providers.get(ConfigUtil.storageType());
        if(selected==null) {
            com.campus.reservation.common.util.StorageNotice.add("storageType配置非法，已降级为文件存储。");
            selected=providers.get("file");
        }
        return selected;
    }
    /** 实际选择的介质，用于显示友好提示；启动后不切换。 */
    public static String storageType() { return PROVIDER.storageType(); }
    private DaoFactory() { }
    /** 返回启动时选定介质的用户DAO。 */
    public static UserDao getUserDao() throws IOException { return PROVIDER.users(); }
    /** 返回同一介质的资源DAO，不单独降级。 */
    public static ResourceDao getResourceDao() throws IOException { return PROVIDER.resources(); }
    /** 返回同一介质的预约DAO，保持跨DAO业务的数据来源一致。 */
    public static ReserveRecordDao getReserveRecordDao() throws IOException { return PROVIDER.reservations(); }
    /** 审计日志独立于业务存储，沿用已验收的异步文件追加，切换时不丢日志。 */
    public static OperationLogDao getOperationLogDao() { return OperationLogDao.getInstance(); }
    /** 文件提供者延迟触发各个饿汉单例，保留逐文件启动诊断。 */
    private static final class FileProvider implements StorageProvider {
        /** 声明配置使用的介质名称。 */
        public String storageType() { return "file"; }
        /** 延迟取得该介质的用户单例。 */
        public UserDao users() throws IOException { return FileUserDao.getInstance(); }
        /** 延迟取得该介质的资源单例。 */
        public ResourceDao resources() throws IOException { return FileResourceDao.getInstance(); }
        /** 延迟取得该介质的预约单例。 */
        public ReserveRecordDao reservations() throws IOException { return FileReserveRecordDao.getInstance(); }
    }
    /** 数据库初始化失败只报错，不将数据库账号替换成一套空文件账号。 */
    private static final class DatabaseProvider implements StorageProvider {
        /** 声明配置使用的介质名称。 */
        public String storageType() { return "db"; }
        /** 延迟取得该介质的用户单例。 */
        public UserDao users() throws IOException { return DBUserDao.getInstance(); }
        /** 延迟取得该介质的资源单例。 */
        public ResourceDao resources() throws IOException { return DBResourceDao.getInstance(); }
        /** 延迟取得该介质的预约单例。 */
        public ReserveRecordDao reservations() throws IOException { return DBReserveRecordDao.getInstance(); }
    }
}
