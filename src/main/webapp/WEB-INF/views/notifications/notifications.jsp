<%--
    ============================================================================
    notifications.jsp — Notifications système (React)
    ============================================================================
--%>
<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<jsp:include page="/WEB-INF/views/header.jsp">
    <jsp:param name="pageTitle" value="Notifications"/>
    <jsp:param name="extraCss"  value="notifications.css"/>
    <jsp:param name="bodyTheme" value="theme-city"/>
</jsp:include>

<section class="notifications-page">
    <div id="notifications-container"></div>
</section>

<%-- React 18 UMD + Babel (JSX dans le navigateur) --%>
<script src="${ctx}/assets/js/vendor/react.production.min.js"></script>
<script src="${ctx}/assets/js/vendor/react-dom.production.min.js"></script>
<script src="${ctx}/assets/js/vendor/babel.min.js"></script>
<script type="text/babel" data-presets="env,react" src="${ctx}/assets/react/NotificationsApp.jsx"></script>

<jsp:include page="/WEB-INF/views/footer.jsp"/>
