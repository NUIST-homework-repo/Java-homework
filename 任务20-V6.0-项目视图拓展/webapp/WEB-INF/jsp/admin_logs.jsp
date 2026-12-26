<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="java.util.List" %>
<%@ page import="com.campus.reservation.entity.OperationLogRecord" %>
<%
    request.setAttribute("pageTitle", "操作日志");
    String filterUsername = (String) request.getAttribute("filterUsername");
    if (filterUsername == null) {
        filterUsername = "";
    }
    String resultMsg = (String) request.getAttribute("resultMsg");
    List<?> logs = (List<?>) request.getAttribute("logs");
%>
<%@ include file="header.jspf" %>
<div class="section">
    <h2>查询操作日志</h2>
    <form class="inline-form" method="get" action="<%= ctxPath %>/admin/logs">
        <label for="username">操作人用户名：</label>
        <input id="username" type="text" name="username" value="<%= WebSupport.html(filterUsername) %>" placeholder="留空查看全部">
        <button type="submit">查询</button>
        <a class="btn" href="<%= ctxPath %>/admin/logs<%= filterUsername.isEmpty() ? "" : "?username=" + java.net.URLEncoder.encode(filterUsername, "UTF-8") %>">刷新日志</a>
        <% if (!filterUsername.isEmpty()) { %>
            <a class="btn" href="<%= ctxPath %>/admin/logs">查看全部</a>
        <% } %>
    </form>
    <% if (resultMsg != null) { %>
        <p class="meta" style="margin:8px 0 0;"><%= WebSupport.html(resultMsg) %></p>
    <% } %>
</div>

<div class="section">
    <h3>日志列表</h3>
    <% if (logs == null || logs.isEmpty()) { %>
        <p class="empty">暂无符合条件的记录。</p>
    <% } else { %>
    <table>
        <thead>
            <tr>
                <th>时间</th>
                <th>操作人</th>
                <th>操作说明</th>
                <th>方法名</th>
                <th>参数</th>
                <th>结果</th>
                <th>异常信息</th>
            </tr>
        </thead>
        <tbody>
        <% for (Object obj : logs) {
            OperationLogRecord log = (OperationLogRecord) obj; %>
            <tr>
                <td><%= WebSupport.html(WebSupport.formatTime(log.getOperateTime(), "")) %></td>
                <td><%= WebSupport.html(log.getUsername()) %></td>
                <td><%= WebSupport.html(log.getOperationDesc()) %></td>
                <td class="cell-wrap"><%= WebSupport.html(log.getMethodFullName()) %></td>
                <td class="cell-wrap"><%= WebSupport.html(log.getParams()) %></td>
                <td class="cell-wrap"><%= WebSupport.html(log.getResultInfo()) %></td>
                <td class="cell-wrap"><%= WebSupport.html(log.getExceptionMsg()) %></td>
            </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>
<%@ include file="footer.jspf" %>
