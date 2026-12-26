package com.campus.reservation.view.web;

import com.campus.reservation.common.util.StorageNotice;
import com.campus.reservation.entity.CampusResource;
import com.campus.reservation.entity.User;
import com.campus.reservation.enums.ReserveStatus;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import javax.servlet.ServletContext;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

/**
 * Web 视图公共工具：统一 HTML 转义、状态与时间格式化、Session 状态和 PRG 提示消息处理。
 */
public final class WebSupport {
    public static final String SESSION_USER = "campus.web.user";
    public static final String FLASH_SUCCESS = "campus.web.flashSuccess";
    public static final String FLASH_ERROR = "campus.web.flashError";
    public static final String FLASH_NOTICES = "campus.web.flashNotices";

    private static final DateTimeFormatter DISPLAY_MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter DISPLAY_SECOND = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private WebSupport() {
    }

    public static WebAppContext getContext(ServletContext servletContext) {
        Object value = servletContext.getAttribute(WebAppContext.ATTR_NAME);
        return value instanceof WebAppContext ? (WebAppContext) value : null;
    }

    public static WebAppContext getContext(HttpServletRequest req) {
        return getContext(req.getServletContext());
    }

    public static User currentUser(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session == null) {
            return null;
        }
        Object value = session.getAttribute(SESSION_USER);
        return value instanceof User ? (User) value : null;
    }

    public static boolean isAdmin(User user) {
        return user != null && "admin".equals(user.getRole());
    }

    public static boolean isStudent(User user) {
        return user != null && "student".equals(user.getRole());
    }

    public static String homePath(HttpServletRequest req, User user) {
        String base = req.getContextPath();
        return base + (isAdmin(user) ? "/admin/resources" : "/student/resources");
    }

    /** 将文本做 HTML 转义，防止 XSS；null 返回空串。 */
    public static String html(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '&': sb.append("&amp;"); break;
                case '<': sb.append("&lt;"); break;
                case '>': sb.append("&gt;"); break;
                case '"': sb.append("&quot;"); break;
                case '\'': sb.append("&#39;"); break;
                default: sb.append(c);
            }
        }
        return sb.toString();
    }

    public static String html(Object value) {
        return value == null ? "" : html(value.toString());
    }

    /** 格式化时间供表格展示，未知的历史审核时间保持友好提示。 */
    public static String formatTime(LocalDateTime time, String emptyText) {
        if (time == null) {
            return emptyText;
        }
        return time.getSecond() == 0 ? time.format(DISPLAY_MINUTE) : time.format(DISPLAY_SECOND);
    }

    /** 解析表单时间输入（兼容 HTML datetime-local 与手动输入的 ISO 格式）。 */
    public static LocalDateTime parseDateTime(String value, String fieldName) {
        String trimmed = safeTrim(value);
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException(fieldName + "不能为空。");
        }
        try {
            return LocalDateTime.parse(trimmed);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(fieldName + "格式错误，请使用 yyyy-MM-ddTHH:mm。");
        }
    }

    public static String resourceStatusText(String status) {
        if ("AVAILABLE".equals(status)) {
            return "可预约";
        }
        if ("OCCUPIED".equals(status)) {
            return "已占用";
        }
        if ("DISABLED".equals(status)) {
            return "已停用";
        }
        return status == null ? "" : status;
    }

    public static String reserveStatusText(ReserveStatus status) {
        if (status == null) {
            return "";
        }
        switch (status) {
            case PENDING: return "待审核";
            case PASS: return "已通过";
            case REJECT: return "已驳回";
            case CANCEL: return "已取消";
            default: return status.name();
        }
    }

    public static String formatResourceOption(CampusResource resource) {
        if (resource == null) {
            return "";
        }
        String name = safe(resource.getName());
        String type = safe(resource.getType());
        String location = safeTrim(resource.getLocation());
        if (!location.isEmpty()) {
            return name + "（" + type + " · " + location + "）";
        }
        return name + "（" + type + "）";
    }

    public static String safe(String value) {
        return value == null ? "" : value;
    }

    public static String safeTrim(String value) {
        return value == null ? "" : value.trim();
    }

    public static void setFlashSuccess(HttpServletRequest req, String message) {
        req.getSession(true).setAttribute(FLASH_SUCCESS, message);
    }

    public static void setFlashError(HttpServletRequest req, String message) {
        req.getSession(true).setAttribute(FLASH_ERROR, message);
    }

    /** 取出当前存储层积累的提示并附加到 Session Flash，防止 PRG 重定向丢失提示。 */
    public static void captureNoticesToFlash(HttpServletRequest req) {
        List<String> notices = StorageNotice.drain();
        if (notices.isEmpty()) {
            return;
        }
        HttpSession session = req.getSession(true);
        List<String> existing = readStringList(session.getAttribute(FLASH_NOTICES));
        List<String> merged = new ArrayList<>(existing);
        merged.addAll(notices);
        session.setAttribute(FLASH_NOTICES, merged);
    }

    /** 渲染 JSP 前将 Flash 与即时 StorageNotice 转移到 request 属性并清除 Session 中的旧消息。 */
    public static void prepareMessages(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session != null) {
            Object success = session.getAttribute(FLASH_SUCCESS);
            if (success != null) {
                req.setAttribute("successMsg", success.toString());
                session.removeAttribute(FLASH_SUCCESS);
            }
            Object error = session.getAttribute(FLASH_ERROR);
            if (error != null) {
                req.setAttribute("errorMsg", error.toString());
                session.removeAttribute(FLASH_ERROR);
            }
            List<String> storedNotices = readStringList(session.getAttribute(FLASH_NOTICES));
            session.removeAttribute(FLASH_NOTICES);
            List<String> liveNotices = StorageNotice.drain();
            if (!storedNotices.isEmpty() || !liveNotices.isEmpty()) {
                List<String> all = new ArrayList<>(storedNotices);
                all.addAll(liveNotices);
                req.setAttribute("storageNotices", all);
            }
        } else {
            List<String> liveNotices = StorageNotice.drain();
            if (!liveNotices.isEmpty()) {
                req.setAttribute("storageNotices", liveNotices);
            }
        }
        WebAppContext ctx = getContext(req);
        if (ctx != null) {
            req.setAttribute("storageType", ctx.getStorageType());
        }
        User user = currentUser(req);
        if (user != null) {
            req.setAttribute("currentUser", user);
        }
    }

    public static void forward(HttpServletRequest req, HttpServletResponse resp, String jspPath)
            throws ServletException, IOException {
        prepareMessages(req);
        req.getRequestDispatcher(jspPath).forward(req, resp);
    }

    public static void redirect(HttpServletRequest req, HttpServletResponse resp, String appRelativePath)
            throws IOException {
        captureNoticesToFlash(req);
        resp.sendRedirect(req.getContextPath() + appRelativePath);
    }

    private static List<String> readStringList(Object value) {
        List<String> result = new ArrayList<>();
        if (value instanceof List<?>) {
            for (Object item : (List<?>) value) {
                if (item != null) {
                    result.add(item.toString());
                }
            }
        }
        return result;
    }
}
