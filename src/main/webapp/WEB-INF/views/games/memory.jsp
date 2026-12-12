<%--
    ============================================================================
    memory.jsp — Memory de la Forêt mystérieuse (BF07) — thème forêt ensoleillée
    ============================================================================
--%>
<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<jsp:include page="/WEB-INF/views/header.jsp">
    <jsp:param name="pageTitle" value="${challenge.title}"/>
    <jsp:param name="extraCss"  value="memory.css"/>
    <jsp:param name="extraJs"   value="memory.js"/>
    <jsp:param name="bodyTheme" value="theme-forest"/>
</jsp:include>

<section class="page-header animate-fade-in-up">
    <h1>
        <span class="inline-ico" aria-hidden="true">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round">
                <path d="M12 22v-8"/>
                <path d="M12 14c4.5 0 7-3.5 7-7.5C15.5 6.5 12 9 12 14z"/>
                <path d="M12 14c-4.5 0-7-3.5-7-7.5C8.5 6.5 12 9 12 14z"/>
                <path d="M12 10c0-4 2-6.5 2-8-1.5 1-2 3-2 8z"/>
            </svg>
        </span>
        ${challenge.title}
    </h1>
    <p class="challenge-desc">${challenge.description}</p>
    <p class="rules">6 paires à retrouver &middot; 12 cartes 3D &middot; score = efficacité (60) + temps (40)</p>
</section>

<section class="memory-game animate-fade-in-up" id="memoryGame"
         data-submit-url="${ctx}/memory?id=${challenge.id}"
         data-result-url="${ctx}/result">

    <div class="memory-stats">
        <div class="stat" id="statAttempts">
            <span class="stat-label">Tentatives</span>
            <span class="stat-value" id="attemptsCount">0</span>
        </div>
        <div class="stat" id="statPairs">
            <span class="stat-label">Paires</span>
            <span class="stat-value"><span id="pairsFound">0</span>/6</span>
        </div>
        <div class="stat" id="statCombo">
            <span class="stat-label">Combo</span>
            <span class="stat-value" id="comboValue">x1</span>
        </div>
        <div class="stat" id="statTime">
            <span class="stat-label">Temps</span>
            <span class="stat-value" id="timer">0s</span>
        </div>
    </div>

    <div class="memory-combo-bar" id="comboBar">
        <div class="memory-combo-bar-fill" id="comboBarFill"></div>
    </div>

    <div class="memory-grid" id="memoryGrid" role="grid" aria-label="Grille de memory"></div>

    <div class="memory-actions">
        <a href="${ctx}/challenges" class="btn btn-cancel memory-abandon" title="Abandonner et retourner aux défis">
            <span class="inline-ico" aria-hidden="true">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                    <path d="M18 6L6 18M6 6l12 12"/>
                </svg>
            </span>
            Abandonner
        </a>
        <button type="button" class="btn btn-hint" id="hintBtn">
            <span class="inline-ico" aria-hidden="true">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round">
                    <path d="M9 18h6"/>
                    <path d="M10 22h4"/>
                    <path d="M15.09 14c.18-.98.65-1.74 1.41-2.5A4.65 4.65 0 0 0 18 8 6 6 0 0 0 6 8c0 1 .23 2.23 1.5 3.5A4.61 4.61 0 0 1 8.91 14"/>
                </svg>
            </span>
            Indice (<span id="hintCount">3</span>)
        </button>
        <button type="button" class="btn btn-restart" id="restartBtn">
            <svg viewBox="0 0 16 16" fill="none" style="width:16px;height:16px;vertical-align:text-bottom;margin-right:4px"><path d="M2,8a6,6 0 1,0 12,0a6,6 0 1,0 -12,0 M8,3v5l3,3" stroke="#10B981" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" fill="none"/></svg>
            Recommencer
        </button>
    </div>

    <div class="memory-message" id="memoryMessage" hidden></div>
</section>

<div class="memory-victory-overlay" id="victoryOverlay" hidden>
    <div class="memory-victory-card">
        <h2>Bravo !</h2>
        <p>Vous avez retrouvé les 6 paires de la forêt !</p>
        <div class="victory-stats">
            <div class="victory-stat">
                <span class="label">Tentatives</span>
                <span class="value" id="vAttempts">0</span>
            </div>
            <div class="victory-stat">
                <span class="label">Temps</span>
                <span class="value" id="vTime">0s</span>
            </div>
            <div class="victory-stat">
                <span class="label">Meilleur combo</span>
                <span class="value" id="vCombo">x1</span>
            </div>
        </div>
        <p class="victory-loading" id="victoryLoading">
            <span class="spinner"></span> Enregistrement de votre score...
        </p>
    </div>
</div>

<jsp:include page="/WEB-INF/views/footer.jsp"/>
