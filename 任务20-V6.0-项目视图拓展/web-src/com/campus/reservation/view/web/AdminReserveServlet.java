package com.campus.reservation.view.web;

import com.campus.reservation.common.Result;
import com.campus.reservation.entity.CampusResource;
import com.campus.reservation.entity.ReserveRecord;
import com.campus.reservation.entity.User;
import com.campus.reservation.enums.ReserveStatus;
import java.io.IOException;
import java.net.URLEncoder;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * 管理员预约管理视图：查看全部/待审核预约、按资源名称/申请人/状态筛选及行内通过或驳回。
 */
public class AdminReserveServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        WebAppContext ctx = WebSupport.getContext(req);
        User user = WebSupport.currentUser(req);
        String tab = WebSupport.safeTrim(req.getParameter("tab"));
        String resourceId = WebSupport.safeTrim(req.getParameter("resourceId"));
        String applicant = WebSupport.safeTrim(req.getParameter("applicant"));
        String statusText = WebSupport.safeTrim(req.getParameter("status"));

        Result<List<CampusResource>> allResources = ctx.getResourceController().queryResources(user, "");
        if (allResources.isSuccess()) {
            ctx.cacheResources(allResources.getData());
            req.setAttribute("resources", allResources.getData());
        } else {
            req.setAttribute("resources", Collections.<CampusResource>emptyList());
        }

        Result<List<ReserveRecord>> result;
        if ("pending".equals(tab)) {
            result = ctx.getReserveController().queryPendingReservations(user);
        } else if (resourceId.isEmpty() && applicant.isEmpty() && statusText.isEmpty()) {
            result = ctx.getReserveController().queryAllReservations(user);
        } else {
            ReserveStatus status = null;
            if (!statusText.isEmpty()) {
                try {
                    status = ReserveStatus.valueOf(statusText.toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException e) {
                    req.setAttribute("errorMsg", "筛选失败：状态只能为 PENDING、PASS、REJECT 或 CANCEL。");
                    req.setAttribute("reservations", Collections.<ReserveRecord>emptyList());
                    setViewAttrs(req, ctx, tab, resourceId, applicant, statusText);
                    WebSupport.forward(req, resp, "/WEB-INF/jsp/admin_reservations.jsp");
                    return;
                }
            }
            result = ctx.getReserveController().filterReservations(user, resourceId, applicant, status);
        }

        if (result.isSuccess()) {
            req.setAttribute("reservations", result.getData());
            req.setAttribute("resultMsg", result.getMsg());
        } else {
            req.setAttribute("reservations", Collections.<ReserveRecord>emptyList());
            req.setAttribute("errorMsg", result.getMsg());
        }
        setViewAttrs(req, ctx, tab, resourceId, applicant, statusText);
        WebSupport.forward(req, resp, "/WEB-INF/jsp/admin_reservations.jsp");
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        WebAppContext ctx = WebSupport.getContext(req);
        User user = WebSupport.currentUser(req);
        String pathInfo = req.getPathInfo();
        if (!"/audit".equals(pathInfo)) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        String recordId = WebSupport.safeTrim(req.getParameter("recordId"));
        String decisionText = WebSupport.safeTrim(req.getParameter("decision")).toUpperCase(Locale.ROOT);
        String rejectReason = WebSupport.safe(req.getParameter("rejectReason")).trim();

        ReserveStatus decision;
        try {
            decision = ReserveStatus.valueOf(decisionText);
        } catch (IllegalArgumentException e) {
            WebSupport.setFlashError(req, "操作失败：审核结果只能为 PASS 或 REJECT。");
            WebSupport.redirect(req, resp, buildReturnUrl(req));
            return;
        }

        Result<ReserveRecord> result = ctx.getReserveController()
                .auditReservation(user, recordId, decision,
                        decision == ReserveStatus.REJECT ? rejectReason : "");
        if (result.isSuccess()) {
            WebSupport.setFlashSuccess(req, "审核完成，当前状态：" + WebSupport.reserveStatusText(decision) + "。");
        } else {
            WebSupport.setFlashError(req, result.getMsg());
        }
        WebSupport.redirect(req, resp, buildReturnUrl(req));
    }

    private void setViewAttrs(HttpServletRequest req, WebAppContext ctx, String tab,
                              String resourceId, String applicant, String statusText) {
        req.setAttribute("appContext", ctx);
        req.setAttribute("tab", tab);
        req.setAttribute("filterResourceId", resourceId);
        req.setAttribute("filterApplicant", applicant);
        req.setAttribute("filterStatus", statusText);
        req.setAttribute("activeNav", "pending".equals(tab) ? "admin_pending" : "admin_reservations");
    }

    private String buildReturnUrl(HttpServletRequest req) throws IOException {
        String tab = WebSupport.safeTrim(req.getParameter("returnTab"));
        String resourceId = WebSupport.safeTrim(req.getParameter("returnResourceId"));
        String applicant = WebSupport.safeTrim(req.getParameter("returnApplicant"));
        String status = WebSupport.safeTrim(req.getParameter("returnStatus"));
        StringBuilder url = new StringBuilder("/admin/reservations");
        String sep = "?";
        if (!tab.isEmpty()) {
            url.append(sep).append("tab=").append(URLEncoder.encode(tab, "UTF-8"));
            sep = "&";
        }
        if (!resourceId.isEmpty()) {
            url.append(sep).append("resourceId=").append(URLEncoder.encode(resourceId, "UTF-8"));
            sep = "&";
        }
        if (!applicant.isEmpty()) {
            url.append(sep).append("applicant=").append(URLEncoder.encode(applicant, "UTF-8"));
            sep = "&";
        }
        if (!status.isEmpty()) {
            url.append(sep).append("status=").append(URLEncoder.encode(status, "UTF-8"));
        }
        return url.toString();
    }
}
