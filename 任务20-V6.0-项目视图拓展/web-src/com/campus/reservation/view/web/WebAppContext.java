package com.campus.reservation.view.web;

import com.campus.reservation.controller.OperationLogController;
import com.campus.reservation.controller.ReserveController;
import com.campus.reservation.controller.ResourceController;
import com.campus.reservation.controller.UserController;
import com.campus.reservation.entity.CampusResource;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Web 视图层共享上下文：持有既有控制器与资源显示名称缓存，不包含业务规则或数据持久化逻辑。
 */
public class WebAppContext {
    public static final String ATTR_NAME = "campus.web.appContext";

    private final UserController userController;
    private final ResourceController resourceController;
    private final ReserveController reserveController;
    private final OperationLogController operationLogController;
    private final String storageType;
    private final String startupError;
    private final List<String> startupNotices;
    private final Map<String, ResourceLabel> resourceLabels = new ConcurrentHashMap<>();

    /** 构造正常运行的上下文。 */
    public WebAppContext(UserController userController,
                         ResourceController resourceController,
                         ReserveController reserveController,
                         OperationLogController operationLogController,
                         String storageType,
                         List<String> startupNotices) {
        this.userController = userController;
        this.resourceController = resourceController;
        this.reserveController = reserveController;
        this.operationLogController = operationLogController;
        this.storageType = storageType == null ? "file" : storageType;
        this.startupError = null;
        this.startupNotices = startupNotices == null
                ? Collections.<String>emptyList()
                : Collections.unmodifiableList(new ArrayList<>(startupNotices));
    }

    /** 构造启动失败的上下文，供错误页展示脱敏提示。 */
    public WebAppContext(String storageType, String startupError, List<String> startupNotices) {
        this.userController = null;
        this.resourceController = null;
        this.reserveController = null;
        this.operationLogController = null;
        this.storageType = storageType == null ? "file" : storageType;
        this.startupError = startupError;
        this.startupNotices = startupNotices == null
                ? Collections.<String>emptyList()
                : Collections.unmodifiableList(new ArrayList<>(startupNotices));
    }

    public UserController getUserController() {
        return userController;
    }

    public ResourceController getResourceController() {
        return resourceController;
    }

    public ReserveController getReserveController() {
        return reserveController;
    }

    public OperationLogController getOperationLogController() {
        return operationLogController;
    }

    public String getStorageType() {
        return storageType;
    }

    public String getStartupError() {
        return startupError;
    }

    public List<String> getStartupNotices() {
        return startupNotices;
    }

    public boolean hasStartupError() {
        return startupError != null && !startupError.trim().isEmpty();
    }

    /** 用资源列表更新显示名称缓存（不清空已有条目，避免学生仅见可用资源时丢失 OCCUPIED 映射）。 */
    public void cacheResources(List<CampusResource> resources) {
        if (resources == null) {
            return;
        }
        for (CampusResource resource : resources) {
            cacheResource(resource);
        }
    }

    /** 缓存单个资源的显示信息。 */
    public void cacheResource(CampusResource resource) {
        if (resource == null || resource.getId() == null) {
            return;
        }
        resourceLabels.put(resource.getId(),
                new ResourceLabel(resource.getName(), resource.getType(), resource.getLocation()));
    }

    /** 管理员删除资源成功后移除对应显示缓存。 */
    public void removeResource(String resourceId) {
        if (resourceId != null) {
            resourceLabels.remove(resourceId);
        }
    }

    /** 将 resourceId 映射为供页面展示的“名称（位置）”；已删除资源返回明确标注。 */
    public String formatResourceLabel(String resourceId) {
        if (resourceId == null || resourceId.trim().isEmpty()) {
            return "未知资源";
        }
        ResourceLabel label = resourceLabels.get(resourceId);
        if (label != null) {
            return label.displayText();
        }
        String shortId = resourceId.length() > 8 ? resourceId.substring(0, 8) : resourceId;
        return "已删除资源（ID: " + shortId + "）";
    }

    /** 资源仅用于下拉框与预约表格的纯展示标签，不参与业务判断。 */
    public static final class ResourceLabel {
        private final String name;
        private final String type;
        private final String location;

        public ResourceLabel(String name, String type, String location) {
            this.name = name == null ? "" : name;
            this.type = type == null ? "" : type;
            this.location = location == null ? "" : location;
        }

        public String getName() {
            return name;
        }

        public String getType() {
            return type;
        }

        public String getLocation() {
            return location;
        }

        public String displayText() {
            if (!location.trim().isEmpty()) {
                return name + "（" + location + "）";
            }
            if (!type.trim().isEmpty()) {
                return name + "（" + type + "）";
            }
            return name;
        }
    }
}
