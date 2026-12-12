<%--
    ============================================================================
    feedback.jsp — Formulaire de feedback (React)
    ============================================================================
--%>
<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<jsp:include page="/WEB-INF/views/header.jsp">
    <jsp:param name="pageTitle" value="Feedback"/>
    <jsp:param name="extraCss"  value="feedback.css"/>
    <jsp:param name="bodyTheme" value="theme-city"/>
</jsp:include>

<section class="feedback-page">
    <div id="feedback-container"
         data-game="${param.game}"
         data-challenge="${param.challenge}"
         data-score="${param.score}"
         data-result-id="${param.result}"
         data-username="${sessionScope.loggedUser.username}"></div>
</section>

<%-- React 18 UMD + Babel (JSX dans le navigateur) --%>
<script src="${ctx}/assets/js/vendor/react.production.min.js"></script>
<script src="${ctx}/assets/js/vendor/react-dom.production.min.js"></script>
<script src="${ctx}/assets/js/vendor/babel.min.js"></script>
<script type="text/babel" data-presets="env,react" src="${ctx}/assets/react/FeedbackApp.jsx"></script>

<jsp:include page="/WEB-INF/views/footer.jsp"/>
