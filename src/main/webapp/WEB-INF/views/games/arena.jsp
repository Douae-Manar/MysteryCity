<%--
    ============================================================================
    arena.jsp — L'Arène chronométrée (Réflexes & cibles célestes 30 s)
    ============================================================================
--%>
<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<jsp:include page="/WEB-INF/views/header.jsp">
    <jsp:param name="pageTitle" value="${challenge.title}"/>
    <jsp:param name="extraCss"  value="arena.css"/>
    <jsp:param name="extraJs"   value="arena.js"/>
    <jsp:param name="bodyTheme" value="theme-arena"/>
</jsp:include>

<section class="arena-shell animate-fade-in-up" id="arenaWrap"
         data-submit-url="${ctx}/arena?id=${challenge.id}"
         data-result-url="${ctx}/result">

    <div class="arena-topbar">
        <a href="${ctx}/challenges" class="arena-back-link">
            <span aria-hidden="true">&#8592;</span> Quitter l'arène
        </a>

        <div class="arena-topbar-stats">
            <span class="arena-topbar-metric">
                Score : <strong id="arenaScore" class="arena-score-accent">0/100</strong>
            </span>
            <span class="arena-topbar-metric">
                Cibles : <strong id="arenaHits">0</strong>
            </span>
            <span class="arena-topbar-metric">
                Combo : <strong id="arenaCombo">&times;1</strong>
            </span>
            <span class="arena-timer-pill" id="arenaTimerStat">
                <span class="inline-ico" aria-hidden="true">
                    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
                        <circle cx="12" cy="12" r="9"/>
                        <polyline points="12 7 12 12 15 14"/>
                    </svg>
                </span>
                <span id="arenaTimer">00:30</span>
            </span>
        </div>
    </div>

    <div class="arena-wrap">
        <header class="arena-card-head">
            <h1 class="arena-title">${challenge.title} &mdash; Défi des Cibles</h1>
            <p class="arena-subtitle">
                Touchez les boucliers dorés (+7) et cristaux bleus (+12). Évitez les pièges rouges (-10). Objectif : 60/100 en 30 secondes.
            </p>
        </header>

        <div class="arena-stage" id="arenaStage" aria-label="Terrain de L'Arène chronométrée">
            <div class="arena-start-screen" id="arenaStartScreen">
                <div class="arena-start-card">
                    <h2>Prêt pour l'arène ?</h2>
                    <p class="arena-start-desc">
                        Vous avez <strong>30 secondes</strong> pour toucher un maximum de boucliers solaires et de cristaux célestes sans toucher les orbes pièges.
                    </p>
                    <div class="arena-legend-line">
                        Bouclier doré : +7 &nbsp;&middot;&nbsp; Cristal bleu : +12 &nbsp;&middot;&nbsp; Piège rouge : -10
                    </div>
                    <button type="button" class="btn btn-submit btn-large" id="arenaStartBtn">
                        <span class="inline-ico" aria-hidden="true">
                            <svg viewBox="0 0 24 24" fill="currentColor"><polygon points="6,4 20,12 6,20"/></svg>
                        </span>
                        Lancer le chrono (30s)
                    </button>
                </div>
            </div>
        </div>

        <div class="arena-actions">
            <a href="${ctx}/challenges" class="btn btn-cancel arena-abandon" title="Abandonner et retourner aux défis">
                <span class="inline-ico" aria-hidden="true">
                    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                        <path d="M18 6L6 18M6 6l12 12"/>
                    </svg>
                </span>
                Abandonner
            </a>
            <button type="button" class="btn btn-restart" id="arenaRestartBtn">
                <svg viewBox="0 0 16 16" fill="none" style="width:16px;height:16px;vertical-align:text-bottom;margin-right:4px"><path d="M2,8a6,6 0 1,0 12,0a6,6 0 1,0 -12,0 M8,3v5l3,3" stroke="#10B981" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" fill="none"/></svg>
                Recommencer
            </button>
        </div>
    </div>
</section>

<div class="arena-victory-overlay" id="arenaVictoryOverlay" hidden>
    <div class="arena-victory-card">
        <h2>Temps écoulé !</h2>
        <p>Voici votre performance dans le colisée :</p>
        <div class="arena-v-stats">
            <div class="arena-v-stat">
                <span class="label">Score estimé</span>
                <span class="value" id="arenaVScore">0/100</span>
            </div>
            <div class="arena-v-stat">
                <span class="label">Boucliers</span>
                <span class="value" id="arenaVShields">0</span>
            </div>
            <div class="arena-v-stat">
                <span class="label">Cristaux</span>
                <span class="value" id="arenaVCrystals">0</span>
            </div>
        </div>
        <p id="arenaVictoryStatus"><span class="spinner"></span> Calcul et validation serveur...</p>
    </div>
</div>

<jsp:include page="/WEB-INF/views/footer.jsp"/>
