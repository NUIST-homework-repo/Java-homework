<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%
    request.setAttribute("pageTitle", "启动失败");
    String startupError = (String) request.getAttribute("startupError");
%>
<%@ include file="header.jspf" %>
<div class="section">
    <h2>系统暂不可用</h2>
    <p><%= WebSupport.html(startupError == null ? "启动失败，请检查配置后重启。" : startupError) %></p>
</div>
<%@ include file="footer.jspf" %>
