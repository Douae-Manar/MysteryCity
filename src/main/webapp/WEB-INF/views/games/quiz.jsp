<%--
    ============================================================================
    quiz.jsp — La Bibliothèque : Mascotte Chouette Érudite + Parchemin QCM (BF06).
    ============================================================================
--%>
<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<jsp:include page="/WEB-INF/views/header.jsp">
    <jsp:param name="pageTitle" value="${challenge.title}"/>
    <jsp:param name="extraCss"  value="quiz.css"/>
    <jsp:param name="extraJs"   value="quiz.js"/>
    <jsp:param name="bodyTheme" value="theme-library"/>
</jsp:include>

<section class="page-header animate-fade-in-up">
    <h1>
        <span class="inline-ico" aria-hidden="true">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round">
                <path d="M2 3h6a4 4 0 0 1 4 4v14a3 3 0 0 0-3-3H2z"/>
                <path d="M22 3h-6a4 4 0 0 0-4 4v14a3 3 0 0 1 3-3h7z"/>
            </svg>
        </span>
        ${challenge.title}
    </h1>
    <p class="challenge-desc">${challenge.description}</p>
    <p class="rules">5 questions QCM &middot; 20 pts/question &middot; réussite à 60/100 &middot; 30 s par question</p>
</section>

<div class="quiz-progress-bar" aria-hidden="true">
    <div class="quiz-progress-fill" id="quizProgressFill" style="width: 0%"></div>
</div>

<div class="quiz-hud">
    <div class="quiz-hud-item">
        <span class="hud-label">Question</span>
        <span class="hud-value"><span id="quizCurrentNum">1</span> / ${fn:length(questions)}</span>
    </div>
    <div class="quiz-hud-item quiz-timer" id="quizTimerWrap">
        <span class="hud-label">Temps</span>
        <span class="hud-value" id="quizTimer">30s</span>
        <div class="quiz-timer-ring" aria-hidden="true">
            <svg viewBox="0 0 36 36">
                <circle class="ring-bg" cx="18" cy="18" r="15.9"/>
                <circle class="ring-fg" cx="18" cy="18" r="15.9" id="timerRing"/>
            </svg>
        </div>
    </div>
    <div class="quiz-hud-item">
        <span class="hud-label">Répondu</span>
        <span class="hud-value"><span id="quizAnsweredCount">0</span> / ${fn:length(questions)}</span>
    </div>
</div>

<div class="quiz-stage-shell animate-fade-in-up">
    <aside class="quiz-guide-card" aria-label="Gardien de la Bibliothèque">
        <div class="quiz-guide-frame">
            <img src="${ctx}/assets/images/npc_library_scholar.jpg"
                 alt="Chouette érudite de la Bibliothèque"
                 class="quiz-guide-img">
        </div>
        <div class="quiz-guide-bubble">
            « Choisissez la bonne réponse avant la fin du sablier pour décrocher les +${challenge.xpReward} XP ! »
        </div>
    </aside>

    <form action="${ctx}/quiz?id=${challenge.id}" method="post" class="quiz-form" id="quizForm" novalidate>
        <div class="quiz-slides" id="quizSlides">
            <c:forEach var="q" items="${questions}" varStatus="vs">
                <fieldset class="question-slide ${vs.first ? 'is-active' : ''}" data-index="${vs.index}" data-question-id="${q.id}">
                    <legend class="sr-only">Question ${vs.index + 1}</legend>

                    <header class="question-header">
                        <span class="q-num">Question ${vs.index + 1}</span>
                        <span class="q-points">+${q.points} pts</span>
                    </header>

                    <p class="q-text">${q.text}</p>

                    <div class="quiz-options" role="radiogroup" aria-label="Réponses possibles">
                        <c:forEach var="letter" items="A,B,C,D">
                            <c:set var="optionValue">
                                <c:choose>
                                    <c:when test="${letter == 'A'}">${q.optionA}</c:when>
                                    <c:when test="${letter == 'B'}">${q.optionB}</c:when>
                                    <c:when test="${letter == 'C'}">${q.optionC}</c:when>
                                    <c:when test="${letter == 'D'}">${q.optionD}</c:when>
                                </c:choose>
                            </c:set>
                            <c:if test="${not empty optionValue}">
                                <label class="quiz-option" data-letter="${letter}">
                                    <input type="radio" name="q_${q.id}" value="${letter}" id="q${q.id}_${letter}" class="sr-only">
                                    <span class="quiz-option-key" aria-hidden="true">${letter}</span>
                                    <span class="quiz-option-text">${optionValue}</span>
                                </label>
                            </c:if>
                        </c:forEach>
                    </div>
                </fieldset>
            </c:forEach>
        </div>

        <nav class="quiz-nav" aria-label="Navigation entre questions">
            <a href="${ctx}/challenges" class="btn btn-cancel quiz-abandon" title="Abandonner et retourner aux défis">
                <span class="inline-ico" aria-hidden="true">
                    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                        <path d="M18 6L6 18M6 6l12 12"/>
                    </svg>
                </span>
                Abandonner
            </a>
            <button type="button" class="btn btn-cancel" id="quizPrev" disabled>&larr; Précédent</button>
            <span class="quiz-nav-dots" id="quizDots" aria-hidden="true"></span>
            <button type="button" class="btn btn-primary" id="quizNext">Suivant &rarr;</button>
            <button type="submit" class="btn btn-submit" id="quizSubmit" hidden>
                <svg viewBox="0 0 16 16" fill="none" style="width:16px;height:16px;vertical-align:text-bottom;margin-right:4px"><polyline points="2,7 5,10 12,3" stroke="#10B981" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/></svg>
                Valider mes réponses
            </button>
        </nav>

        <div class="quiz-hint" id="quizHint" hidden>
            Astuce : utilisez les touches <kbd>1</kbd> à <kbd>4</kbd> pour répondre, <kbd>&rarr;</kbd> pour passer à la suivante.
        </div>
    </form>
</div>

<jsp:include page="/WEB-INF/views/footer.jsp"/>
