package com.campus.reservation.view.web;

import com.campus.reservation.common.Result;
import com.campus.reservation.controller.UserController;
import com.campus.reservation.entity.User;
import java.io.IOException;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

/**
 * 认证控制器视图：处理登录、注册与退出登录，业务校验统一委托 UserController。
 */
public class AuthServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String path = req.getServletPath();
        User current = WebSupport.currentUser(req);
        if ("/login".equals(path)) {
            if (current != null) {
                resp.sendRedirect(WebSupport.homePath(req, current));
                return;
            }
            WebSupport.forward(req, resp, "/WEB-INF/jsp/login.jsp");
            return;
        }
        if ("/register".equals(path)) {
            if (current != null) {
                resp.sendRedirect(WebSupport.homePath(req, current));
                return;
            }
            WebSupport.forward(req, resp, "/WEB-INF/jsp/register.jsp");
            return;
        }
        WebSupport.redirect(req, resp, "/login");
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String path = req.getServletPath();
        if ("/logout".equals(path)) {
            HttpSession session = req.getSession(false);
            if (session != null) {
                AdminStatServlet.cancelSessionReports(session);
                session.invalidate();
            }
            WebSupport.setFlashSuccess(req, "已退出登录。");
            WebSupport.redirect(req, resp, "/login");
            return;
        }
        UserController userController = WebSupport.getContext(req).getUserController();
        String username = WebSupport.safeTrim(req.getParameter("username"));
        String password = WebSupport.safe(req.getParameter("password"));
        if ("/login".equals(path)) {
            handleLogin(req, resp, userController, username, password);
            return;
        }
        if ("/register".equals(path)) {
            handleRegister(req, resp, userController, username, password);
            return;
        }
        resp.sendError(HttpServletResponse.SC_NOT_FOUND);
    }

    private void handleLogin(HttpServletRequest req, HttpServletResponse resp,
                             UserController userController, String username, String password)
            throws ServletException, IOException {
        Result<Void> check = userController.checkUsername(username);
        if (!check.isSuccess()) {
            req.setAttribute("errorMsg", "登录失败：" + check.getMsg());
            req.setAttribute("formUsername", username);
            WebSupport.forward(req, resp, "/WEB-INF/jsp/login.jsp");
            return;
        }
        Result<User> login = userController.loginUser(username, password);
        if (!login.isSuccess()) {
            req.setAttribute("errorMsg", login.getMsg());
            req.setAttribute("formUsername", username);
            WebSupport.forward(req, resp, "/WEB-INF/jsp/login.jsp");
            return;
        }
        HttpSession oldSession = req.getSession(false);
        if (oldSession != null) {
            AdminStatServlet.cancelSessionReports(oldSession);
            oldSession.invalidate();
        }
        HttpSession newSession = req.getSession(true);
        newSession.setAttribute(WebSupport.SESSION_USER, login.getData());
        WebSupport.setFlashSuccess(req, login.getMsg());
        resp.sendRedirect(WebSupport.homePath(req, login.getData()));
    }

    private void handleRegister(HttpServletRequest req, HttpServletResponse resp,
                                UserController userController, String username, String password)
            throws ServletException, IOException {
        Result<Void> check = userController.checkUsername(username);
        if (!check.isSuccess()) {
            req.setAttribute("errorMsg", "注册失败：" + check.getMsg());
            req.setAttribute("formUsername", username);
            WebSupport.forward(req, resp, "/WEB-INF/jsp/register.jsp");
            return;
        }
        Result<User> register = userController.registerUser(username, password);
        if (!register.isSuccess()) {
            req.setAttribute("errorMsg", register.getMsg());
            req.setAttribute("formUsername", username);
            WebSupport.forward(req, resp, "/WEB-INF/jsp/register.jsp");
            return;
        }
        WebSupport.setFlashSuccess(req, register.getMsg());
        WebSupport.redirect(req, resp, "/login");
    }
}
