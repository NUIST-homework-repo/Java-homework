<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="java.util.List" %>
<%@ page import="com.campus.reservation.entity.CampusResource" %>
<%
    request.setAttribute("pageTitle", "资源管理");
    String keyword = (String) request.getAttribute("keyword");
    if (keyword == null) {
        keyword = "";
    }
    List<?> resources = (List<?>) request.getAttribute("resources");
    CampusResource editing = (CampusResource) request.getAttribute("editingResource");
    String[] types = {"教室", "实验室", "设备", "场地"};
    String[] statuses = {"AVAILABLE", "OCCUPIED", "DISABLED"};
%>
<%@ include file="header.jspf" %>
<% if (editing != null) { %>
<div class="section">
    <h2>修改资源：<%= WebSupport.html(editing.getName()) %></h2>
    <form class="inline-form" method="post" action="<%= ctxPath %>/admin/resources/update">
        <input type="hidden" name="id" value="<%= WebSupport.html(editing.getId()) %>">
        <label>名称：<input type="text" name="name" value="<%= WebSupport.html(editing.getName()) %>" required></label>
        <label>类型：
            <select name="type">
                <% for (String t : types) { %>
                    <option value="<%= t %>" <%= t.equals(editing.getType()) ? "selected" : "" %>><%= t %></option>
                <% } %>
            </select>
        </label>
        <label>位置：<input type="text" name="location" value="<%= WebSupport.html(editing.getLocation()) %>"></label>
        <label>状态：
            <select name="status">
                <% for (String s : statuses) { %>
                    <option value="<%= s %>" <%= s.equals(editing.getStatus()) ? "selected" : "" %>><%= WebSupport.html(WebSupport.resourceStatusText(s)) %>（<%= s %>）</option>
                <% } %>
            </select>
        </label>
        <button type="submit">保存修改</button>
        <a class="btn" href="<%= ctxPath %>/admin/resources">取消编辑</a>
    </form>
</div>
<% } else { %>
<div class="section">
    <h2>新增资源</h2>
    <form class="inline-form" method="post" action="<%= ctxPath %>/admin/resources/add">
        <label>名称：<input type="text" name="name" required></label>
        <label>类型：
            <select name="type">
                <% for (String t : types) { %>
                    <option value="<%= t %>"><%= t %></option>
                <% } %>
            </select>
        </label>
        <label>位置：<input type="text" name="location" placeholder="可留空"></label>
        <button type="submit">新增</button>
    </form>
</div>
<% } %>

<div class="section">
    <h3>查询与全部资源列表</h3>
    <form class="inline-form" method="get" action="<%= ctxPath %>/admin/resources" style="margin-bottom:8px;">
        <label for="keyword">名称关键词：</label>
        <input id="keyword" type="text" name="keyword" value="<%= WebSupport.html(keyword) %>" placeholder="留空显示全部">
        <button type="submit">查询</button>
        <% if (!keyword.isEmpty()) { %>
            <a class="btn" href="<%= ctxPath %>/admin/resources">清空</a>
        <% } %>
    </form>
    <% if (resources == null || resources.isEmpty()) { %>
        <p class="empty">暂无符合条件的记录。</p>
    <% } else { %>
    <table>
        <thead>
            <tr>
                <th>资源名称</th>
                <th>类型</th>
                <th>位置</th>
                <th>状态</th>
                <th>资源ID（参考）</th>
                <th>操作</th>
            </tr>
        </thead>
        <tbody>
        <% for (Object obj : resources) {
            CampusResource r = (CampusResource) obj;
            String shortId = r.getId() != null && r.getId().length() > 8 ? r.getId().substring(0, 8) : r.getId(); %>
            <tr>
                <td><%= WebSupport.html(r.getName()) %></td>
                <td><%= WebSupport.html(r.getType()) %></td>
                <td><%= WebSupport.html(r.getLocation()) %></td>
                <td><%= WebSupport.html(WebSupport.resourceStatusText(r.getStatus())) %></td>
                <td class="cell-id" title="<%= WebSupport.html(r.getId()) %>"><%= WebSupport.html(shortId) %></td>
                <td class="actions">
                    <a class="btn" href="<%= ctxPath %>/admin/resources?editId=<%= java.net.URLEncoder.encode(r.getId(), "UTF-8") %>">修改</a>
                    <form method="post" action="<%= ctxPath %>/admin/resources/delete" onsubmit="return confirm('确认删除资源？');">
                        <input type="hidden" name="id" value="<%= WebSupport.html(r.getId()) %>">
                        <button type="submit" class="btn-danger">删除</button>
                    </form>
                </td>
            </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>
<%@ include file="footer.jspf" %>
