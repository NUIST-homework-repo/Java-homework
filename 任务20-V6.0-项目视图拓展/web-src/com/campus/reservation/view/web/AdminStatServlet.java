package com.campus.reservation.view.web;

import com.campus.reservation.common.Result;
import com.campus.reservation.controller.ReserveController;
import com.campus.reservation.entity.ResourceStatDTO;
import com.campus.reservation.entity.StatusStatDTO;
import com.campus.reservation.entity.User;
import com.campus.reservation.entity.UserStatDTO;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

/**
 * 管理员统计报表视图：复用 ReserveController 的四个异步统计方法，按会话限制最多 8 个待处理任务。
 */
public class AdminStatServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private static final String SESSION_STATS = "campus.web.statState";
    private static final int MAX_PENDING = 8;

    /** 退出登录或会话销毁前取消尚未展示的后台任务，避免泄漏到下次会话。 */
    public static void cancelSessionReports(HttpSession session) {
        if (session == null) {
            return;
        }
        Object obj = session.getAttribute(SESSION_STATS);
        if (obj instanceof StatState) {
            ((StatState) obj).cancelAll();
        }
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        StatState state = getOrCreateState(req.getSession(true));
        synchronized (state) {
            state.collectCompleted();
            req.setAttribute("pendingCount", Integer.valueOf(state.pending.size()));
            req.setAttribute("resourceStats", state.resourceStats);
            req.setAttribute("resourceMsg", state.resourceMsg);
            req.setAttribute("hotStats", state.hotStats);
            req.setAttribute("hotMsg", state.hotMsg);
            req.setAttribute("hotTopN", state.lastTopN);
            req.setAttribute("userStats", state.userStats);
            req.setAttribute("userMsg", state.userMsg);
            req.setAttribute("statusStats", state.statusStats);
            req.setAttribute("statusMsg", state.statusMsg);
            if (!state.notices.isEmpty()) {
                req.setAttribute("statNotices", new ArrayList<>(state.notices));
                state.notices.clear();
            }
        }
        req.setAttribute("activeNav", "admin_statistics");
        WebSupport.forward(req, resp, "/WEB-INF/jsp/admin_statistics.jsp");
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String pathInfo = req.getPathInfo();
        if (!"/submit".equals(pathInfo)) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        ReserveController controller = WebSupport.getContext(req).getReserveController();
        User user = WebSupport.currentUser(req);
        String type = WebSupport.safeTrim(req.getParameter("type"));
        String topNText = WebSupport.safeTrim(req.getParameter("topN"));
        int topN = 5;
        if ("hot".equals(type) || "all".equals(type)) {
            if (!topNText.isEmpty()) {
                try {
                    topN = Integer.parseInt(topNText);
                } catch (NumberFormatException e) {
                    WebSupport.setFlashError(req, "操作失败：TOP 条数必须为有效正整数，且不超过 2147483647。");
                    WebSupport.redirect(req, resp, "/admin/statistics");
                    return;
                }
            }
        }

        StatState state = getOrCreateState(req.getSession(true));
        List<Future<?>> justSubmitted = new ArrayList<>();
        int needed = "all".equals(type) ? 4 : 1;
        synchronized (state) {
            state.collectCompleted();
            if (state.pending.size() + needed > MAX_PENDING) {
                WebSupport.setFlashError(req, "统计失败：待查看报表过多，请点击刷新后重试。");
                WebSupport.redirect(req, resp, "/admin/statistics");
                return;
            }
            if ("resource".equals(type) || "all".equals(type)) {
                Future<Result<List<ResourceStatDTO>>> f = controller.queryResourceStatisticsAsync(user);
                state.pending.add(new PendingTask("resource", f));
                justSubmitted.add(f);
            }
            if ("hot".equals(type) || "all".equals(type)) {
                state.lastTopN = String.valueOf(topN);
                Future<Result<List<ResourceStatDTO>>> f = controller.queryHotResourcesAsync(user, topN);
                state.pending.add(new PendingTask("hot", f));
                justSubmitted.add(f);
            }
            if ("user".equals(type) || "all".equals(type)) {
                Future<Result<List<UserStatDTO>>> f = controller.queryUserStatisticsAsync(user);
                state.pending.add(new PendingTask("user", f));
                justSubmitted.add(f);
            }
            if ("status".equals(type) || "all".equals(type)) {
                Future<Result<List<StatusStatDTO>>> f = controller.queryStatusStatisticsAsync(user);
                state.pending.add(new PendingTask("status", f));
                justSubmitted.add(f);
            }
        }

        if (justSubmitted.isEmpty()) {
            WebSupport.setFlashError(req, "操作失败：未知统计类型。");
            WebSupport.redirect(req, resp, "/admin/statistics");
            return;
        }

        // 短暂等待最多 500ms：本地统计通常立刻完成，避免多点一次刷新；未完成任务保留在队列中。
        waitBriefly(justSubmitted, 500L);
        int remaining;
        synchronized (state) {
            state.collectCompleted();
            remaining = state.pending.size();
        }
        if (remaining == 0) {
            WebSupport.setFlashSuccess(req, "异步统计已完成并更新。");
        } else {
            WebSupport.setFlashSuccess(req, "统计任务已提交，仍有 " + remaining + " 项后台计算中，请稍后点击“刷新结果”。");
        }
        WebSupport.redirect(req, resp, "/admin/statistics");
    }

    private static void waitBriefly(List<Future<?>> futures, long maxWaitMs) {
        long deadline = System.currentTimeMillis() + maxWaitMs;
        while (System.currentTimeMillis() < deadline) {
            boolean allDone = true;
            for (Future<?> f : futures) {
                if (!f.isDone()) {
                    allDone = false;
                    break;
                }
            }
            if (allDone) {
                return;
            }
            try {
                Thread.sleep(20L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    private static StatState getOrCreateState(HttpSession session) {
        synchronized (session) {
            Object existing = session.getAttribute(SESSION_STATS);
            if (existing instanceof StatState) {
                return (StatState) existing;
            }
            StatState created = new StatState();
            session.setAttribute(SESSION_STATS, created);
            return created;
        }
    }

    private static final class PendingTask {
        final String kind;
        final Future<?> future;

        PendingTask(String kind, Future<?> future) {
            this.kind = kind;
            this.future = future;
        }
    }

    private static final class StatState {
        final List<PendingTask> pending = new ArrayList<>();
        final List<String> notices = new ArrayList<>();
        List<ResourceStatDTO> resourceStats;
        String resourceMsg;
        List<ResourceStatDTO> hotStats;
        String hotMsg;
        String lastTopN = "5";
        List<UserStatDTO> userStats;
        String userMsg;
        List<StatusStatDTO> statusStats;
        String statusMsg;

        void collectCompleted() {
            Iterator<PendingTask> iterator = pending.iterator();
            while (iterator.hasNext()) {
                PendingTask task = iterator.next();
                if (!task.future.isDone()) {
                    continue;
                }
                iterator.remove();
                applyResult(task);
            }
        }

        private void applyResult(PendingTask task) {
            try {
                Object value = task.future.get();
                if (!(value instanceof Result<?>)) {
                    notices.add("统计失败：返回结果格式异常。");
                    return;
                }
                Result<?> result = (Result<?>) value;
                if (!result.isSuccess()) {
                    notices.add(result.getMsg());
                    setFailure(task.kind, result.getMsg());
                    return;
                }
                Object data = result.getData();
                if ("resource".equals(task.kind)) {
                    resourceStats = castList(data, ResourceStatDTO.class);
                    resourceMsg = result.getMsg();
                } else if ("hot".equals(task.kind)) {
                    hotStats = castList(data, ResourceStatDTO.class);
                    hotMsg = result.getMsg();
                } else if ("user".equals(task.kind)) {
                    userStats = castList(data, UserStatDTO.class);
                    userMsg = result.getMsg();
                } else if ("status".equals(task.kind)) {
                    statusStats = castList(data, StatusStatDTO.class);
                    statusMsg = result.getMsg();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                notices.add("统计失败：结果读取被中断。");
            } catch (ExecutionException | CancellationException e) {
                notices.add("统计失败：后台任务未完成，请重试。");
            }
        }

        private void setFailure(String kind, String msg) {
            if ("resource".equals(kind)) {
                resourceStats = null;
                resourceMsg = msg;
            } else if ("hot".equals(kind)) {
                hotStats = null;
                hotMsg = msg;
            } else if ("user".equals(kind)) {
                userStats = null;
                userMsg = msg;
            } else if ("status".equals(kind)) {
                statusStats = null;
                statusMsg = msg;
            }
        }

        private static <T> List<T> castList(Object data, Class<T> type) {
            List<T> items = new ArrayList<>();
            if (data instanceof List<?>) {
                for (Object element : (List<?>) data) {
                    if (type.isInstance(element)) {
                        items.add(type.cast(element));
                    }
                }
            }
            return items;
        }

        void cancelAll() {
            for (PendingTask task : pending) {
                task.future.cancel(false);
            }
            pending.clear();
        }
    }
}
