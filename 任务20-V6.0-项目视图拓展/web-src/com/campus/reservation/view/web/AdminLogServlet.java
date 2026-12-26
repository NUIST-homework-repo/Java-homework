package com.campus.reservation.view.web;

import com.campus.reservation.common.Result;
import com.campus.reservation.controller.OperationLogController;
import com.campus.reservation.entity.OperationLogRecord;
import com.campus.reservation.entity.User;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * 管理员操作日志视图：支持查看全部日志及按操作人用户名精确筛选。
 */
public class AdminLogServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        OperationLogController controller = WebSupport.getContext(req).getOperationLogController();
        User user = WebSupport.currentUser(req);
        String username = WebSupport.safeTrim(req.getParameter("username"));

        Result<List<OperationLogRecord>> result = username.isEmpty()
                ? controller.queryAllLogs(user)
                : controller.queryLogsByUsername(user, username);
        if (result.isSuccess()) {
            req.setAttribute("logs", result.getData());
            req.setAttribute("resultMsg", result.getMsg());
        } else {
            req.setAttribute("logs", Collections.<OperationLogRecord>emptyList());
            req.setAttribute("errorMsg", result.getMsg());
        }
        req.setAttribute("filterUsername", username);
        req.setAttribute("activeNav", "admin_logs");
        WebSupport.forward(req, resp, "/WEB-INF/jsp/admin_logs.jsp");
    }
}
