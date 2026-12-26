<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="java.util.List" %>
<%@ page import="java.util.Locale" %>
<%@ page import="com.campus.reservation.entity.ResourceStatDTO" %>
<%@ page import="com.campus.reservation.entity.UserStatDTO" %>
<%@ page import="com.campus.reservation.entity.StatusStatDTO" %>
<%
    request.setAttribute("pageTitle", "统计报表");
    Integer pendingCount = (Integer) request.getAttribute("pendingCount");
    int pending = pendingCount == null ? 0 : pendingCount.intValue();
    List<?> statNotices = (List<?>) request.getAttribute("statNotices");
    List<?> resourceStats = (List<?>) request.getAttribute("resourceStats");
    String resourceMsg = (String) request.getAttribute("resourceMsg");
    List<?> hotStats = (List<?>) request.getAttribute("hotStats");
    String hotMsg = (String) request.getAttribute("hotMsg");
    String hotTopN = (String) request.getAttribute("hotTopN");
    if (hotTopN == null) {
        hotTopN = "5";
    }
    List<?> userStats = (List<?>) request.getAttribute("userStats");
    String userMsg = (String) request.getAttribute("userMsg");
    List<?> statusStats = (List<?>) request.getAttribute("statusStats");
    String statusMsg = (String) request.getAttribute("statusMsg");
%>
<%@ include file="header.jspf" %>
<% if (statNotices != null) {
    for (Object msg : statNotices) { %>
        <div class="msg msg-error"><%= WebSupport.html(msg) %></div>
<%  }
} %>

<div class="section">
    <h2>异步统计报表</h2>
    <p class="meta">当前后台待完成任务：<%= pending %> 项</p>
    <div class="inline-form">
        <form method="post" action="<%= ctxPath %>/admin/statistics/submit" class="inline-form">
            <input type="hidden" name="type" value="all">
            <label>TOP 条数：<input type="number" name="topN" min="1" value="<%= WebSupport.html(hotTopN) %>" style="width:76px;"></label>
            <button type="submit">生成全部报表</button>
        </form>
        <form method="post" action="<%= ctxPath %>/admin/statistics/submit">
            <input type="hidden" name="type" value="resource">
            <button type="submit">资源统计</button>
        </form>
        <form method="post" action="<%= ctxPath %>/admin/statistics/submit" class="inline-form">
            <input type="hidden" name="type" value="hot">
            <input type="number" name="topN" min="1" value="<%= WebSupport.html(hotTopN) %>" style="width:68px;" title="TOP 条数">
            <button type="submit">热门排行</button>
        </form>
        <form method="post" action="<%= ctxPath %>/admin/statistics/submit">
            <input type="hidden" name="type" value="user">
            <button type="submit">用户统计</button>
        </form>
        <form method="post" action="<%= ctxPath %>/admin/statistics/submit">
            <input type="hidden" name="type" value="status">
            <button type="submit">状态汇总</button>
        </form>
        <a class="btn" href="<%= ctxPath %>/admin/statistics">刷新结果</a>
    </div>
</div>

<div class="section">
    <h3>1. 资源预约统计</h3>
    <% if (resourceMsg != null) { %><div class="meta"><%= WebSupport.html(resourceMsg) %></div><% } %>
    <% if (resourceStats == null) { %>
        <p class="empty">尚未生成，点击上方按钮提交统计任务。</p>
    <% } else if (resourceStats.isEmpty()) { %>
        <p class="empty">暂无符合条件的记录。</p>
    <% } else { %>
    <table>
        <thead>
            <tr><th>序号</th><th>资源名称</th><th>总申请</th><th>通过</th><th>驳回</th><th>取消</th><th>通过率</th></tr>
        </thead>
        <tbody>
        <% for (int i = 0; i < resourceStats.size(); i++) {
            ResourceStatDTO row = (ResourceStatDTO) resourceStats.get(i); %>
            <tr>
                <td><%= i + 1 %></td>
                <td title="<%= WebSupport.html(row.getResourceId()) %>"><%= WebSupport.html(row.getResourceName()) %></td>
                <td><%= row.getTotalApplyCount() %></td>
                <td><%= row.getPassCount() %></td>
                <td><%= row.getRejectCount() %></td>
                <td><%= row.getCancelCount() %></td>
                <td><%= String.format(Locale.ROOT, "%.2f%%", row.getPassRate() * 100.0) %></td>
            </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>

<div class="section">
    <h3>2. 热门资源 TOP 排行</h3>
    <% if (hotMsg != null) { %><div class="meta"><%= WebSupport.html(hotMsg) %></div><% } %>
    <% if (hotStats == null) { %>
        <p class="empty">尚未生成，点击上方按钮提交统计任务。</p>
    <% } else if (hotStats.isEmpty()) { %>
        <p class="empty">暂无符合条件的记录。</p>
    <% } else { %>
    <table>
        <thead>
            <tr><th>排名</th><th>资源名称</th><th>总申请</th><th>通过</th><th>驳回</th><th>取消</th><th>通过率</th></tr>
        </thead>
        <tbody>
        <% for (int i = 0; i < hotStats.size(); i++) {
            ResourceStatDTO row = (ResourceStatDTO) hotStats.get(i); %>
            <tr>
                <td><%= i + 1 %></td>
                <td title="<%= WebSupport.html(row.getResourceId()) %>"><%= WebSupport.html(row.getResourceName()) %></td>
                <td><%= row.getTotalApplyCount() %></td>
                <td><%= row.getPassCount() %></td>
                <td><%= row.getRejectCount() %></td>
                <td><%= row.getCancelCount() %></td>
                <td><%= String.format(Locale.ROOT, "%.2f%%", row.getPassRate() * 100.0) %></td>
            </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>

<div class="section">
    <h3>3. 用户预约统计</h3>
    <% if (userMsg != null) { %><div class="meta"><%= WebSupport.html(userMsg) %></div><% } %>
    <% if (userStats == null) { %>
        <p class="empty">尚未生成，点击上方按钮提交统计任务。</p>
    <% } else if (userStats.isEmpty()) { %>
        <p class="empty">暂无符合条件的记录。</p>
    <% } else { %>
    <table>
        <thead>
            <tr><th>申请人账号</th><th>总提交</th><th>通过</th><th>驳回</th></tr>
        </thead>
        <tbody>
        <% for (Object obj : userStats) {
            UserStatDTO row = (UserStatDTO) obj; %>
            <tr>
                <td><%= WebSupport.html(row.getApplicantUsername()) %></td>
                <td><%= row.getTotalApplyCount() %></td>
                <td><%= row.getPassCount() %></td>
                <td><%= row.getRejectCount() %></td>
            </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>

<div class="section">
    <h3>4. 全局状态汇总</h3>
    <% if (statusMsg != null) { %><div class="meta"><%= WebSupport.html(statusMsg) %></div><% } %>
    <% if (statusStats == null) { %>
        <p class="empty">尚未生成，点击上方按钮提交统计任务。</p>
    <% } else if (statusStats.isEmpty()) { %>
        <p class="empty">暂无符合条件的记录。</p>
    <% } else { %>
    <table>
        <thead>
            <tr><th>预约状态</th><th>数量</th></tr>
        </thead>
        <tbody>
        <% for (Object obj : statusStats) {
            StatusStatDTO row = (StatusStatDTO) obj; %>
            <tr>
                <td><%= WebSupport.html(WebSupport.reserveStatusText(row.getStatus())) %>（<%= WebSupport.html(row.getStatus()) %>）</td>
                <td><%= row.getCount() %></td>
            </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>
<%@ include file="footer.jspf" %>
