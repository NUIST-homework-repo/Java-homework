package com.campus.reservation.view.web;

import com.campus.reservation.entity.User;
import java.io.IOException;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * 统一过滤器：设置 UTF-8 编码、放行静态资源、拦截启动异常并执行页面级登录与角色导航保护。
 */
public class WebFilter implements Filter {

    @Override
    public void init(FilterConfig filterConfig) {
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;
        req.setCharacterEncoding("UTF-8");
        resp.setCharacterEncoding("UTF-8");

        String path = req.getRequestURI().substring(req.getContextPath().length());
        if (path.startsWith("/static/")) {
            chain.doFilter(request, response);
            return;
        }

        WebAppContext ctx = WebSupport.getContext(req);
        if (ctx == null || ctx.hasStartupError()) {
            req.setAttribute("startupError", ctx == null
                    ? "系统尚未完成初始化，请检查 Tomcat 启动日志。"
                    : ctx.getStartupError());
            req.setAttribute("storageNotices", ctx == null ? null : ctx.getStartupNotices());
            req.setAttribute("storageType", ctx == null ? "file" : ctx.getStorageType());
            req.getRequestDispatcher("/WEB-INF/jsp/error.jsp").forward(req, resp);
            return;
        }

        User user = WebSupport.currentUser(req);
        if (path.isEmpty() || "/".equals(path)) {
            if (user == null) {
                WebSupport.redirect(req, resp, "/login");
            } else {
                resp.sendRedirect(WebSupport.homePath(req, user));
            }
            return;
        }

        if (path.startsWith("/student/")) {
            if (user == null) {
                WebSupport.setFlashError(req, "请先登录后再访问学生功能。");
                WebSupport.redirect(req, resp, "/login");
                return;
            }
            if (!WebSupport.isStudent(user)) {
                WebSupport.setFlashError(req, "当前为管理员账号，已返回管理员页面。");
                WebSupport.redirect(req, resp, "/admin/resources");
                return;
            }
        } else if (path.startsWith("/admin/")) {
            if (user == null) {
                WebSupport.setFlashError(req, "请先登录后再访问管理员功能。");
                WebSupport.redirect(req, resp, "/login");
                return;
            }
            if (!WebSupport.isAdmin(user)) {
                WebSupport.setFlashError(req, "无管理员权限，已返回学生页面。");
                WebSupport.redirect(req, resp, "/student/resources");
                return;
            }
        }

        chain.doFilter(request, response);
    }

    @Override
    public void destroy() {
    }
}
