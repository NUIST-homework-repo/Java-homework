<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="java.util.List" %>
<%@ page import="com.campus.reservation.entity.CampusResource" %>
<%@ page import="com.campus.reservation.entity.ReserveRecord" %>
<%@ page import="com.campus.reservation.enums.ReserveStatus" %>
<%@ page import="com.campus.reservation.view.web.WebAppContext" %>
<%
    String tab = (String) request.getAttribute("tab");
    boolean pendingOnly = "pending".equals(tab);
    request.setAttribute("pageTitle", pendingOnly ? "待审核预约" : "预约管理");
    List<?> resources = (List<?>) request.getAttribute("resources");
    List<?> reservations = (List<?>) request.getAttribute("reservations");
    WebAppContext appContext = (WebAppContext) request.getAttribute("appContext");
    String filterResourceId = (String) request.getAttribute("filterResourceId");
    if (filterResourceId == null) {
        filterResourceId = "";
    }
    String filterApplicant = (String) request.getAttribute("filterApplicant");
    if (filterApplicant == null) {
        filterApplicant = "";
    }
    String filterStatus = (String) request.getAttribute("filterStatus");
    if (filterStatus == null) {
        filterStatus = "";
    }
%>
<%@ include file="header.jspf" %>
<% if (!pendingOnly) { %>
<div class="section">
    <h2>筛选预约</h2>
    <form class="inline-form" method="get" action="<%= ctxPath %>/admin/reservations">
        <label>资源：
            <select name="resourceId">
                <option value="">全部资源</option>
                <% if (resources != null) {
                    for (Object obj : resources) {
                        CampusResource res = (CampusResource) obj;
                        String sel = res.getId().equals(filterResourceId) ? "selected" : ""; %>
                        <option value="<%= WebSupport.html(res.getId()) %>" <%= sel %>><%= WebSupport.html(WebSupport.formatResourceOption(res)) %></option>
                <%  }
                } %>
            </select>
        </label>
        <label>申请人：<input type="text" name="applicant" value="<%= WebSupport.html(filterApplicant) %>" placeholder="账号"></label>
        <label>状态：
            <select name="status">
                <option value="">全部状态</option>
                <% for (ReserveStatus st : ReserveStatus.values()) {
                    String sel = st.name().equalsIgnoreCase(filterStatus) ? "selected" : ""; %>
                    <option value="<%= st.name() %>" <%= sel %>><%= WebSupport.html(WebSupport.reserveStatusText(st)) %></option>
                <% } %>
            </select>
        </label>
        <button type="submit">筛选</button>
        <a class="btn" href="<%= ctxPath %>/admin/reservations">重置</a>
    </form>
</div>
<% } %>

<div class="section">
    <h3><%= pendingOnly ? "待审核预约列表" : "预约记录列表" %></h3>
    <% if (reservations == null || reservations.isEmpty()) { %>
        <p class="empty">暂无符合条件的记录。</p>
    <% } else { %>
    <table>
        <thead>
            <tr>
                <th>资源名称</th>
                <th>申请人</th>
                <th>申请时间</th>
                <th>预约时段</th>
                <th>状态</th>
                <th>备注</th>
                <th>驳回原因</th>
                <th>审核时间</th>
                <th>审核操作</th>
            </tr>
        </thead>
        <tbody>
        <% for (Object obj : reservations) {
            ReserveRecord r = (ReserveRecord) obj; %>
            <tr>
                <td><%= WebSupport.html(appContext.formatResourceLabel(r.getResourceId())) %></td>
                <td><%= WebSupport.html(r.getApplicantUsername()) %></td>
                <td><%= WebSupport.html(WebSupport.formatTime(r.getApplyTime(), "")) %></td>
                <td><%= WebSupport.html(WebSupport.formatTime(r.getReserveStartTime(), "")) %> 至 <%= WebSupport.html(WebSupport.formatTime(r.getReserveEndTime(), "")) %></td>
                <td><%= WebSupport.html(WebSupport.reserveStatusText(r.getStatus())) %></td>
                <td class="cell-wrap"><%= WebSupport.html(r.getRemark()) %></td>
                <td class="cell-wrap"><%= WebSupport.html(r.getRejectReason()) %></td>
                <td><%= WebSupport.html(WebSupport.formatTime(r.getAuditTime(), "未审核或历史未记录")) %></td>
                <td>
                    <% if (r.getStatus() == ReserveStatus.PENDING) { %>
                    <div class="audit-inline">
                        <form method="post" action="<%= ctxPath %>/admin/reservations/audit">
                            <input type="hidden" name="recordId" value="<%= WebSupport.html(r.getRecordId()) %>">
                            <input type="hidden" name="decision" value="PASS">
                            <input type="hidden" name="returnTab" value="<%= WebSupport.html(tab == null ? "" : tab) %>">
                            <input type="hidden" name="returnResourceId" value="<%= WebSupport.html(filterResourceId) %>">
                            <input type="hidden" name="returnApplicant" value="<%= WebSupport.html(filterApplicant) %>">
                            <input type="hidden" name="returnStatus" value="<%= WebSupport.html(filterStatus) %>">
                            <button type="submit">通过</button>
                        </form>
                        <form method="post" action="<%= ctxPath %>/admin/reservations/audit" class="audit-inline">
                            <input type="hidden" name="recordId" value="<%= WebSupport.html(r.getRecordId()) %>">
                            <input type="hidden" name="decision" value="REJECT">
                            <input type="hidden" name="returnTab" value="<%= WebSupport.html(tab == null ? "" : tab) %>">
                            <input type="hidden" name="returnResourceId" value="<%= WebSupport.html(filterResourceId) %>">
                            <input type="hidden" name="returnApplicant" value="<%= WebSupport.html(filterApplicant) %>">
                            <input type="hidden" name="returnStatus" value="<%= WebSupport.html(filterStatus) %>">
                            <input type="text" name="rejectReason" placeholder="驳回原因（可选）">
                            <button type="submit" class="btn-danger">驳回</button>
                        </form>
                    </div>
                    <% } else { %>
                        <span class="meta">已处理</span>
                    <% } %>
                </td>
            </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>
<%@ include file="footer.jspf" %>
