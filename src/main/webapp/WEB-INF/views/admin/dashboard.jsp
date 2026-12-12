<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<jsp:include page="/WEB-INF/views/header.jsp">
    <jsp:param name="pageTitle" value="Administration"/>
    <jsp:param name="extraCss" value="admin.css"/>
    <jsp:param name="bodyTheme" value="theme-arena"/>
</jsp:include>
<div id="admin-root"></div>

<script src="${pageContext.request.contextPath}/assets/js/vendor/react.production.min.js"></script>
<script src="${pageContext.request.contextPath}/assets/js/vendor/react-dom.production.min.js"></script>
<script src="${pageContext.request.contextPath}/assets/js/vendor/babel.min.js"></script>
<script type="text/babel" src="${pageContext.request.contextPath}/assets/react/AdminApp.jsx"></script>
<jsp:include page="/WEB-INF/views/footer.jsp"/>
