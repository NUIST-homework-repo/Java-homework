<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="java.util.List" %>
<%@ page import="com.campus.reservation.entity.CampusResource" %>
<%
    request.setAttribute("pageTitle", "提交预约");
    List<?> resources = (List<?>) request.getAttribute("resources");
    String selectedResourceId = (String) request.getAttribute("selectedResourceId");
    if (selectedResourceId == null) {
        selectedResourceId = "";
    }
    String startTime = (String) request.getAttribute("startTime");
    if (startTime == null) {
        startTime = "";
    }
    String endTime = (String) request.getAttribute("endTime");
    if (endTime == null) {
        endTime = "";
    }
    String remark = (String) request.getAttribute("remark");
    if (remark == null) {
        remark = "";
    }
%>
<%@ include file="header.jspf" %>
<div class="section form-stack">
    <h2>提交预约申请</h2>
    <% if (resources == null || resources.isEmpty()) { %>
        <p class="empty">当前没有可预约的资源，请稍后再试。</p>
    <% } else { %>
    <form method="post" action="<%= ctxPath %>/student/reserve">
        <div class="form-row">
            <label for="resourceId">选择资源</label>
            <select id="resourceId" name="resourceId" required>
                <option value="">-- 请选择资源 --</option>
                <% for (Object obj : resources) {
                    CampusResource r = (CampusResource) obj;
                    String selected = r.getId().equals(selectedResourceId) ? "selected" : ""; %>
                    <option value="<%= WebSupport.html(r.getId()) %>" <%= selected %>><%= WebSupport.html(WebSupport.formatResourceOption(r)) %></option>
                <% } %>
            </select>
        </div>
        <div class="form-row">
            <label for="startTime">开始时间</label>
            <input id="startTime" type="datetime-local" name="startTime" value="<%= WebSupport.html(startTime) %>" required>
        </div>
        <div class="form-row">
            <label for="endTime">结束时间</label>
            <input id="endTime" type="datetime-local" name="endTime" value="<%= WebSupport.html(endTime) %>" required>
        </div>
        <div class="form-row">
            <label for="remark">备注（可留空）</label>
            <input id="remark" type="text" name="remark" value="<%= WebSupport.html(remark) %>">
        </div>
        <div class="form-row">
            <button type="submit">提交预约</button>
            <a class="btn" href="<%= ctxPath %>/student/resources" style="margin-left:8px;">返回资源列表</a>
        </div>
    </form>
    <% } %>
</div>
<%@ include file="footer.jspf" %>
