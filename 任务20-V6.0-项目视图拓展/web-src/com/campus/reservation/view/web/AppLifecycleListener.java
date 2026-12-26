package com.campus.reservation.view.web;

import com.campus.reservation.common.Result;
import com.campus.reservation.common.util.StorageNotice;
import com.campus.reservation.common.util.ThreadPoolUtil;
import com.campus.reservation.controller.OperationLogController;
import com.campus.reservation.controller.ReserveController;
import com.campus.reservation.controller.ResourceController;
import com.campus.reservation.controller.UserController;
import com.campus.reservation.dao.DaoFactory;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import javax.servlet.ServletContext;
import javax.servlet.ServletContextEvent;
import javax.servlet.ServletContextListener;

/**
 * Web 应用生命周期监听器：负责与 SystemMain 一致的线程池、存储、默认管理员初始化和退出收尾。
 */
public class AppLifecycleListener implements ServletContextListener {

    @Override
    public void contextInitialized(ServletContextEvent event) {
        ServletContext servletContext = event.getServletContext();
        ThreadPoolUtil.initialize();
        String loadingTarget = "user.txt";
        List<String> notices = new ArrayList<>();
        try {
            DaoFactory.getUserDao();
            loadingTarget = "resource.txt";
            DaoFactory.getResourceDao();
            loadingTarget = "reserve.txt";
            DaoFactory.getReserveRecordDao();
            // 操作日志独立于业务存储，失败提示留待管理员查询时展示。
            DaoFactory.getOperationLogDao();
            notices.addAll(StorageNotice.drain());

            UserController userController = new UserController();
            ResourceController resourceController = new ResourceController();
            ReserveController reserveController = new ReserveController();
            OperationLogController logController = new OperationLogController();

            Result<Void> initAdmin = userController.initializeDefaultAdministrator();
            if (!initAdmin.isSuccess()) {
                notices.addAll(StorageNotice.drain());
                servletContext.setAttribute(WebAppContext.ATTR_NAME,
                        new WebAppContext(DaoFactory.storageType(), initAdmin.getMsg(), notices));
                return;
            }

            WebAppContext context = new WebAppContext(
                    userController, resourceController, reserveController, logController,
                    DaoFactory.storageType(), notices);
            // 启动时预先读取资源名称缓存，保证学生先登录时也能看到 OCCUPIED/DISABLED 资源名称。
            context.cacheResources(DaoFactory.getResourceDao().findAll());
            servletContext.setAttribute(WebAppContext.ATTR_NAME, context);
        } catch (IOException e) {
            notices.addAll(StorageNotice.drain());
            String message;
            if ("db".equals(DaoFactory.storageType())) {
                message = "数据库加载失败，请检查本机配置、JDBC驱动及数据库服务；不会静默切换为文件存储。";
            } else {
                message = "系统错误：数据加载失败，请检查 " + loadingTarget + " 的内容、占用或访问权限后重试。";
            }
            servletContext.setAttribute(WebAppContext.ATTR_NAME,
                    new WebAppContext(DaoFactory.storageType(), message, notices));
        } catch (RuntimeException e) {
            notices.addAll(StorageNotice.drain());
            servletContext.setAttribute(WebAppContext.ATTR_NAME,
                    new WebAppContext(safeStorageType(), "系统错误：Web 视图启动异常，请检查配置后重启。", notices));
        }
    }

    @Override
    public void contextDestroyed(ServletContextEvent event) {
        // 容器停止时等待异步日志等后台任务收尾，避免丢失已提交记录。
        ThreadPoolUtil.shutdown();
    }

    private static String safeStorageType() {
        try {
            return DaoFactory.storageType();
        } catch (RuntimeException e) {
            return "file";
        }
    }
}
