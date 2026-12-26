<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%
    request.setAttribute("pageTitle", "注册");
    String formUsername = (String) request.getAttribute("formUsername");
    if (formUsername == null) {
        formUsername = "";
    }
%>
<%@ include file="header.jspf" %>
<div class="auth-box">
    <h2>学生账号注册</h2>
    <form method="post" action="<%= ctxPath %>/register">
        <div class="form-row">
            <label for="username">账号</label>
            <input id="username" type="text" name="username" value="<%= WebSupport.html(formUsername) %>" required autofocus>
        </div>
        <div class="form-row">
            <label for="password">密码</label>
            <input id="password" type="password" name="password" required>
        </div>
        <div class="form-row">
            <button type="submit">注册</button>
            <a class="btn" href="<%= ctxPath %>/login" style="margin-left:8px;">返回登录</a>
        </div>
    </form>
</div>
<%@ include file="footer.jspf" %>
