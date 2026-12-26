<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="java.util.List" %>
<%@ page import="com.campus.reservation.entity.ReserveRecord" %>
<%@ page import="com.campus.reservation.enums.ReserveStatus" %>
<%@ page import="com.campus.reservation.view.web.WebAppContext" %>
<%
    request.setAttribute("pageTitle", "我的预约");
    List<?> reservations = (List<?>) request.getAttribute("reservations");
    WebAppContext appContext = (WebAppContext) request.getAttribute("appContext");
%>
<%@ include file="header.jspf" %>
<div class="section">
    <h2>我的预约记录</h2>
    <% if (reservations == null || reservations.isEmpty()) { %>
        <p class="empty">暂无符合条件的记录。</p>
    <% } else { %>
    <table>
        <thead>
            <tr>
                <th>资源名称</th>
                <th>申请时间</th>
                <th>预约时段</th>
                <th>状态</th>
                <th>备注</th>
                <th>驳回原因</th>
                <th>审核时间</th>
                <th>操作</th>
            </tr>
        </thead>
        <tbody>
        <% for (Object obj : reservations) {
            ReserveRecord r = (ReserveRecord) obj;
            boolean canCancel = r.getStatus() == ReserveStatus.PENDING || r.getStatus() == ReserveStatus.PASS; %>
            <tr>
                <td><%= WebSupport.html(appContext.formatResourceLabel(r.getResourceId())) %></td>
                <td><%= WebSupport.html(WebSupport.formatTime(r.getApplyTime(), "")) %></td>
                <td><%= WebSupport.html(WebSupport.formatTime(r.getReserveStartTime(), "")) %> 至 <%= WebSupport.html(WebSupport.formatTime(r.getReserveEndTime(), "")) %></td>
                <td><%= WebSupport.html(WebSupport.reserveStatusText(r.getStatus())) %></td>
                <td class="cell-wrap"><%= WebSupport.html(r.getRemark()) %></td>
                <td class="cell-wrap"><%= WebSupport.html(r.getRejectReason()) %></td>
                <td><%= WebSupport.html(WebSupport.formatTime(r.getAuditTime(), "未审核或历史未记录")) %></td>
                <td class="actions">
                    <% if (canCancel) { %>
                    <form method="post" action="<%= ctxPath %>/student/reservations/cancel">
                        <input type="hidden" name="recordId" value="<%= WebSupport.html(r.getRecordId()) %>">
                        <button type="submit" class="btn-danger">取消预约</button>
                    </form>
                    <% } else { %>
                        <span class="meta">-</span>
                    <% } %>
                </td>
            </tr>
        <% } %>
        </tbody>
    </table>
    <% } %>
</div>
<%@ include file="footer.jspf" %>
