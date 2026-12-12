<%--
    ============================================================================
    result.jsp — Résultat avec Trophée, 3 Étoiles & Parchemin (Style Maquettes).
    ============================================================================
--%>
<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="earnedStars" value="${attempt.score >= 90 ? 3 : (attempt.score >= 75 ? 2 : (attempt.success ? 1 : 0))}"/>
<jsp:include page="/WEB-INF/views/header.jsp">
    <jsp:param name="pageTitle" value="Résultat"/>
    <jsp:param name="extraCss"  value="result.css"/>
    <jsp:param name="bodyTheme" value="theme-city"/>
</jsp:include>

<section class="result-page ${attempt.success ? 'success' : 'failure'} animate-fade-in-up">

    <div class="result-trophy-wrap">
        <c:choose>
            <c:when test="${attempt.success}">
                <img src="${ctx}/assets/images/trophy_victory.jpg"
                     alt="Trophée de victoire"
                     class="result-trophy-img">
            </c:when>
            <c:otherwise>
                <span class="result-icon" aria-hidden="true">
                    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                        <circle cx="12" cy="12" r="10"/>
                        <polygon points="16.24 7.76 14.12 14.12 7.76 16.24 9.88 9.88 16.24 7.76"/>
                    </svg>
                </span>
            </c:otherwise>
        </c:choose>
    </div>

    <div class="result-stars" aria-label="${earnedStars} étoiles sur 3">
        <c:forEach var="s" begin="1" end="3">
            <span class="result-star ${s <= earnedStars ? 'is-earned' : ''}" aria-hidden="true">&#9733;</span>
        </c:forEach>
    </div>

    <div class="result-scroll-ribbon">
        <c:choose>
            <c:when test="${attempt.success}">
                <h1>Bravo ! Défi réussi</h1>
            </c:when>
            <c:otherwise>
                <h1>Presque ! Réessayez</h1>
            </c:otherwise>
        </c:choose>
        <p class="result-challenge">${challenge.title}</p>
    </div>

    <div class="result-stats">
        <div class="stat-card">
            <span class="stat-label">Score</span>
            <span class="stat-value">${attempt.score}/100</span>
        </div>
        <div class="stat-card">
            <span class="stat-label">XP gagnés</span>
            <span class="stat-value">+${attempt.xpEarned}</span>
            <c:if test="${attempt.success and attempt.xpEarned == 0}">
                <span class="stat-hint">(déjà attribués &mdash; RG06)</span>
            </c:if>
        </div>
        <div class="stat-card">
            <span class="stat-label">Niveau</span>
            <span class="stat-value">${user.level}</span>
        </div>
        <div class="stat-card">
            <span class="stat-label">XP total</span>
            <span class="stat-value">${user.totalXp}</span>
        </div>
    </div>

    <c:if test="${attempt.success}">
        <div class="alert alert-success">
            Félicitations ! Vous avez validé cette étape avec succès.
            <c:if test="${attempt.xpEarned > 0}">
                Vous remportez <strong>+${attempt.xpEarned} XP</strong> !
            </c:if>
        </div>
    </c:if>
    <c:if test="${not attempt.success}">
        <div class="alert alert-info">
            Pas de panique : vous pouvez rejouer pour atteindre 60/100 et débloquer la suite.
        </div>
    </c:if>

    <c:set var="playUrl">
        <c:choose>
            <c:when test="${challenge.type == 'QUIZ'}">${ctx}/quiz</c:when>
            <c:when test="${challenge.type == 'MEMORY'}">${ctx}/memory</c:when>
            <c:when test="${challenge.type == 'ENIGME'}">${ctx}/logic</c:when>
            <c:when test="${challenge.type == 'ESCAPE_ROOM'}">${ctx}/arena</c:when>
            <c:otherwise>${ctx}/quiz</c:otherwise>
        </c:choose>
    </c:set>

    <div class="result-actions">
        <a href="${playUrl}?id=${challenge.id}" class="btn btn-primary">
            <svg viewBox="0 0 16 16" fill="none" style="width:16px;height:16px;vertical-align:text-bottom;margin-right:4px"><path d="M2,8a6,6 0 1,0 12,0a6,6 0 1,0 -12,0 M8,3v5l3,3" stroke="#10B981" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" fill="none"/></svg>
            Rejouer
        </a>

        <c:if test="${attempt.success and not empty nextChallenge}">
            <c:set var="nextUrl">
                <c:choose>
                    <c:when test="${nextChallenge.type == 'QUIZ'}">${ctx}/quiz</c:when>
                    <c:when test="${nextChallenge.type == 'MEMORY'}">${ctx}/memory</c:when>
                    <c:when test="${nextChallenge.type == 'ENIGME'}">${ctx}/logic</c:when>
                    <c:when test="${nextChallenge.type == 'ESCAPE_ROOM'}">${ctx}/arena</c:when>
                    <c:otherwise>${ctx}/quiz</c:otherwise>
                </c:choose>
            </c:set>
            <a href="${nextUrl}?id=${nextChallenge.id}" class="btn btn-submit">
                <svg viewBox="0 0 16 16" fill="none" style="width:16px;height:16px;vertical-align:text-bottom;margin-right:4px"><polygon points="3,2 12,7 3,12" fill="#10B981" stroke="#059669" stroke-width="1.5" stroke-linejoin="round"/></svg>
                Étape suivante : ${nextChallenge.title}
            </a>
        </c:if>

        <a href="${ctx}/home" class="btn btn-replay">Tableau de bord</a>
        <a href="${ctx}/leaderboard" class="btn btn-play">Classement</a>
    </div>

    <%-- Feedback post-partie : félicitation + option d'évaluer le jeu --%>
    <div class="result-feedback-cta">
        <span class="feedback-cta-icon" aria-hidden="true">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                <path d="M21 11.5a8.38 8.38 0 0 1-.9 3.8 8.5 8.5 0 0 1-7.6 4 7.6 4 0 0 1-3.8-6.6A8.38 8.38 0 0 1 3.8-7.6 8.5 8.5 0 0 1 4-7.6"/>
                <path d="M12 12a4 4 0 1 0 4 4 4 4 0 0 0 4-4"/>
            </svg>
        </span>
        <div class="feedback-cta-text">
            <h3>${attempt.success ? 'Félicitations !' : 'Merci d\'avoir joué !'}</h3>
            <p>Votre avis compte : évaluez cette étape en quelques secondes.</p>
        </div>
        <a href="${ctx}/feedback?game=${challenge.type}&amp;challenge=${challenge.title}&amp;score=${attempt.score}&amp;result=${attempt.id}"
           class="btn btn-feedback">
            <svg viewBox="0 0 16 16" fill="none" style="width:16px;height:16px;vertical-align:text-bottom;margin-right:4px"><polygon points="3,2 12,7 3,12" fill="#FBBF24" stroke="#B45309" stroke-width="1.5" stroke-linejoin="round"/></svg>
            Laisser un avis
        </a>
    </div>
</section>

<c:if test="${attempt.success}">
<script>
    document.addEventListener('DOMContentLoaded', function () {
        if (window.MC && MC.sound) MC.sound.play('victory');
        if (window.MC && MC.confetti) MC.confetti.burst();
    });
</script>
</c:if>

<%-- Modale feedback React : apparaît après chaque partie terminée --%>
<div id="feedback-modal-root"
     data-game="${challenge.type}"
     data-challenge="${challenge.title}"
     data-score="${attempt.score}"
     data-username="${sessionScope.loggedUser.username}"></div>
<script src="${ctx}/assets/js/vendor/react.production.min.js"></script>
<script src="${ctx}/assets/js/vendor/react-dom.production.min.js"></script>
<script src="${ctx}/assets/js/vendor/babel.min.js"></script>
<script type="text/babel" data-presets="env,react" src="${ctx}/assets/react/FeedbackModal.jsx"></script>

<jsp:include page="/WEB-INF/views/footer.jsp"/>
