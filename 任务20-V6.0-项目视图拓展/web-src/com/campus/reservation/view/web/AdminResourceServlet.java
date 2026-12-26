package com.campus.reservation.view.web;

import com.campus.reservation.common.Result;
import com.campus.reservation.entity.CampusResource;
import com.campus.reservation.entity.User;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * 管理员资源管理视图：展示全部资源、关键词查询、新增、修改与删除（隐藏域传递 ID）。
 */
public class AdminResourceServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        WebAppContext ctx = WebSupport.getContext(req);
        User user = WebSupport.currentUser(req);
        String keyword = WebSupport.safeTrim(req.getParameter("keyword"));
        String editId = WebSupport.safeTrim(req.getParameter("editId"));

        Result<List<CampusResource>> result = ctx.getResourceController().queryResources(user, keyword);
        List<CampusResource> resources = result.isSuccess()
                ? result.getData()
                : Collections.<CampusResource>emptyList();
        if (result.isSuccess()) {
            ctx.cacheResources(resources);
            req.setAttribute("resultMsg", result.getMsg());
        } else {
            req.setAttribute("errorMsg", result.getMsg());
        }

        if (!editId.isEmpty()) {
            Result<List<CampusResource>> allResult = keyword.isEmpty()
                    ? result
                    : ctx.getResourceController().queryResources(user, "");
            if (allResult.isSuccess()) {
                ctx.cacheResources(allResult.getData());
                for (CampusResource item : allResult.getData()) {
                    if (editId.equals(item.getId())) {
                        req.setAttribute("editingResource", item);
                        break;
                    }
                }
            }
        }

        req.setAttribute("resources", resources);
        req.setAttribute("keyword", keyword);
        req.setAttribute("activeNav", "admin_resources");
        WebSupport.forward(req, resp, "/WEB-INF/jsp/admin_resources.jsp");
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        WebAppContext ctx = WebSupport.getContext(req);
        User user = WebSupport.currentUser(req);
        String pathInfo = req.getPathInfo();

        if ("/add".equals(pathInfo)) {
            String name = WebSupport.safeTrim(req.getParameter("name"));
            String type = WebSupport.safeTrim(req.getParameter("type"));
            String location = WebSupport.safe(req.getParameter("location")).trim();
            Result<CampusResource> result = ctx.getResourceController().addResource(user, name, type, location);
            if (result.isSuccess()) {
                ctx.cacheResource(result.getData());
                WebSupport.setFlashSuccess(req, "资源新增成功：" + result.getData().getName());
            } else {
                WebSupport.setFlashError(req, result.getMsg());
            }
            WebSupport.redirect(req, resp, "/admin/resources");
            return;
        }
        if ("/update".equals(pathInfo)) {
            String id = WebSupport.safeTrim(req.getParameter("id"));
            String name = WebSupport.safeTrim(req.getParameter("name"));
            String type = WebSupport.safeTrim(req.getParameter("type"));
            String location = WebSupport.safe(req.getParameter("location")).trim();
            String status = WebSupport.safeTrim(req.getParameter("status"));
            Result<CampusResource> result = ctx.getResourceController()
                    .updateResource(user, id, name, type, location, status);
            if (result.isSuccess()) {
                ctx.cacheResource(result.getData());
                WebSupport.setFlashSuccess(req, "资源修改成功：" + result.getData().getName());
                WebSupport.redirect(req, resp, "/admin/resources");
            } else {
                WebSupport.setFlashError(req, result.getMsg());
                WebSupport.redirect(req, resp, "/admin/resources?editId=" + urlEncode(id));
            }
            return;
        }
        if ("/delete".equals(pathInfo)) {
            String id = WebSupport.safeTrim(req.getParameter("id"));
            Result<Void> result = ctx.getResourceController().deleteResource(user, id);
            if (result.isSuccess()) {
                ctx.removeResource(id);
                WebSupport.setFlashSuccess(req, result.getMsg());
            } else {
                WebSupport.setFlashError(req, result.getMsg());
            }
            WebSupport.redirect(req, resp, "/admin/resources");
            return;
        }
        resp.sendError(HttpServletResponse.SC_NOT_FOUND);
    }

    private static String urlEncode(String value) {
        try {
            return java.net.URLEncoder.encode(value, "UTF-8");
        } catch (IOException e) {
            return "";
        }
    }
}
