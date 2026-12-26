package com.campus.reservation.view.web;

import com.campus.reservation.common.Result;
import com.campus.reservation.entity.CampusResource;
import com.campus.reservation.entity.ReserveRecord;
import com.campus.reservation.entity.User;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * 学生功能视图：查询可预约资源、通过下拉框选择资源提交预约、查看并取消自己的预约。
 */
public class StudentServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        WebAppContext ctx = WebSupport.getContext(req);
        User user = WebSupport.currentUser(req);
        String pathInfo = req.getPathInfo();
        if (pathInfo == null || "/".equals(pathInfo) || "/resources".equals(pathInfo)) {
            showResources(req, resp, ctx, user);
            return;
        }
        if ("/reserve".equals(pathInfo)) {
            showReserveForm(req, resp, ctx, user, WebSupport.safeTrim(req.getParameter("resourceId")), "", "", "");
            return;
        }
        if ("/reservations".equals(pathInfo)) {
            showMyReservations(req, resp, ctx, user);
            return;
        }
        resp.sendError(HttpServletResponse.SC_NOT_FOUND);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        WebAppContext ctx = WebSupport.getContext(req);
        User user = WebSupport.currentUser(req);
        String pathInfo = req.getPathInfo();
        if ("/reserve".equals(pathInfo)) {
            submitReservation(req, resp, ctx, user);
            return;
        }
        if ("/reservations/cancel".equals(pathInfo)) {
            String recordId = WebSupport.safeTrim(req.getParameter("recordId"));
            Result<ReserveRecord> result = ctx.getReserveController().cancelReservation(user, recordId);
            if (result.isSuccess()) {
                WebSupport.setFlashSuccess(req, "预约已取消。");
            } else {
                WebSupport.setFlashError(req, result.getMsg());
            }
            WebSupport.redirect(req, resp, "/student/reservations");
            return;
        }
        resp.sendError(HttpServletResponse.SC_NOT_FOUND);
    }

    private void showResources(HttpServletRequest req, HttpServletResponse resp,
                               WebAppContext ctx, User user) throws ServletException, IOException {
        String keyword = WebSupport.safeTrim(req.getParameter("keyword"));
        Result<List<CampusResource>> result = ctx.getResourceController().queryResources(user, keyword);
        if (result.isSuccess()) {
            ctx.cacheResources(result.getData());
            req.setAttribute("resources", result.getData());
            req.setAttribute("resultMsg", result.getMsg());
        } else {
            req.setAttribute("resources", Collections.<CampusResource>emptyList());
            req.setAttribute("errorMsg", result.getMsg());
        }
        req.setAttribute("keyword", keyword);
        req.setAttribute("activeNav", "student_resources");
        WebSupport.forward(req, resp, "/WEB-INF/jsp/student_resources.jsp");
    }

    private void showReserveForm(HttpServletRequest req, HttpServletResponse resp,
                                 WebAppContext ctx, User user,
                                 String selectedResourceId, String startText,
                                 String endText, String remark) throws ServletException, IOException {
        Result<List<CampusResource>> result = ctx.getResourceController().queryResources(user, "");
        if (result.isSuccess()) {
            ctx.cacheResources(result.getData());
            req.setAttribute("resources", result.getData());
        } else {
            req.setAttribute("resources", Collections.<CampusResource>emptyList());
            req.setAttribute("errorMsg", result.getMsg());
        }
        req.setAttribute("selectedResourceId", selectedResourceId);
        req.setAttribute("startTime", startText);
        req.setAttribute("endTime", endText);
        req.setAttribute("remark", remark);
        req.setAttribute("activeNav", "student_reserve");
        WebSupport.forward(req, resp, "/WEB-INF/jsp/student_reserve.jsp");
    }

    private void submitReservation(HttpServletRequest req, HttpServletResponse resp,
                                   WebAppContext ctx, User user) throws ServletException, IOException {
        String resourceId = WebSupport.safeTrim(req.getParameter("resourceId"));
        String startText = WebSupport.safeTrim(req.getParameter("startTime"));
        String endText = WebSupport.safeTrim(req.getParameter("endTime"));
        String remark = WebSupport.safe(req.getParameter("remark"));
        if (resourceId.isEmpty()) {
            req.setAttribute("errorMsg", "预约失败：请选择要预约的资源。");
            showReserveForm(req, resp, ctx, user, resourceId, startText, endText, remark);
            return;
        }
        LocalDateTime start;
        LocalDateTime end;
        try {
            start = WebSupport.parseDateTime(startText, "开始时间");
            end = WebSupport.parseDateTime(endText, "结束时间");
        } catch (IllegalArgumentException e) {
            req.setAttribute("errorMsg", "预约失败：" + e.getMessage());
            showReserveForm(req, resp, ctx, user, resourceId, startText, endText, remark);
            return;
        }
        Result<ReserveRecord> result = ctx.getReserveController()
                .submitReservation(user, resourceId, start, end, remark);
        if (result.isSuccess()) {
            WebSupport.setFlashSuccess(req, "预约申请已提交，当前状态：待审核。");
            WebSupport.redirect(req, resp, "/student/reservations");
            return;
        }
        req.setAttribute("errorMsg", result.getMsg());
        showReserveForm(req, resp, ctx, user, resourceId, startText, endText, remark);
    }

    private void showMyReservations(HttpServletRequest req, HttpServletResponse resp,
                                    WebAppContext ctx, User user) throws ServletException, IOException {
        Result<List<ReserveRecord>> result = ctx.getReserveController().queryMyReservations(user);
        if (result.isSuccess()) {
            req.setAttribute("reservations", result.getData());
            req.setAttribute("resultMsg", result.getMsg());
        } else {
            req.setAttribute("reservations", Collections.<ReserveRecord>emptyList());
            req.setAttribute("errorMsg", result.getMsg());
        }
        req.setAttribute("appContext", ctx);
        req.setAttribute("activeNav", "student_reservations");
        WebSupport.forward(req, resp, "/WEB-INF/jsp/student_reservations.jsp");
    }
}
