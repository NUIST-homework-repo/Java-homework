<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="java.util.List" %>
<%@ page import="com.campus.reservation.entity.CampusResource" %>
<%
    request.setAttribute("pageTitle", "可预约资源");
    String keyword = (String) request.getAttribute("keyword");
    if (keyword == null) {
        keyword = "";
    }
    List<?> resources = (List<?>) request.getAttribute("resources");
%>
<%@ include file="header.jspf" %>
<div class="section">
    <h2>查询可预约资源</h2>
    <form class="inline-form" method="get" action="<%= ctxPath %>/student/resources">
        <label for="keyword">资源名称关键词：</label>
        <input id="keyword" type="text" name="keyword" value="<%= WebSupport.html(keyword) %>" placeholder="留空显示全部">
        <button type="submit">查询</button>
        <% if (!keyword.isEmpty()) { %>
            <a class="btn" href="<%= ctxPath %>/student/resources">清空</a>
        <% } %>
    </form>
</div>

<div class="section">
    <h3>可预约资源列表</h3>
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
                <th>操作</th>
            </tr>
        </thead>
        <tbody>
        <% for (Object obj : resources) {
            CampusResource r = (CampusResource) obj; %>
            <tr>
                <td><%= WebSupport.html(r.getName()) %></td>
                <td><%= WebSupport.html(r.getType()) %></td>
                <td><%= WebSupport.html(r.getLocation()) %></td>
                <td><%= WebSupport.html(WebSupport.resourceStatusText(r.getStatus())) %></td>
                <td class="actions">
                    <a class="btn" href="<%= ctxPath %>/student/reserve?resourceId=<%= java.net.URLEncoder.encode(r.getId(), "UTF-8") %>">去预约</a>
                </td>
            </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>
<%@ include file="footer.jspf" %>
