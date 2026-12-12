<%--
    ============================================================================
    logic.jsp — Le Laboratoire secret : Objets cachés d'alchimie + Compagnon (BF08)
    ============================================================================
--%>
<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<jsp:include page="/WEB-INF/views/header.jsp">
    <jsp:param name="pageTitle" value="${challenge.title}"/>
    <jsp:param name="extraCss"  value="logic.css"/>
    <jsp:param name="extraJs"   value="logic.js"/>
    <jsp:param name="bodyTheme" value="theme-lab"/>
</jsp:include>

<section class="page-header animate-fade-in-up">
    <h1>
        <span class="inline-ico" aria-hidden="true">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round">
                <path d="M9 3h6"/>
                <path d="M10 3v6l-5 8a3 3 0 0 0 2.6 4.5h8.8A3 3 0 0 0 19 17l-5-8V3"/>
                <path d="M7.5 14h9"/>
            </svg>
        </span>
        ${challenge.title}
    </h1>
    <p class="challenge-desc">${challenge.description}</p>
    <p class="rules">6 artefacts à dénicher dans l'atelier &middot; 2 indices max &middot; score = objets + précision + rapidité</p>
</section>

<section class="lab-game-wrap animate-fade-in-up" id="labGameWrap"
         data-submit-url="${ctx}/logic?id=${challenge.id}"
         data-result-url="${ctx}/result">

    <div class="lab-hud">
        <div class="lab-stat">
            <span class="stat-label">Objets trouvés</span>
            <span class="stat-value" id="labFoundCount">0/6</span>
        </div>
        <div class="lab-stat">
            <span class="stat-label">Erreurs</span>
            <span class="stat-value" id="labErrorsCount">0</span>
        </div>
        <div class="lab-stat">
            <span class="stat-label">Temps</span>
            <span class="stat-value" id="labTimer">0s</span>
        </div>
        <div class="lab-stat">
            <span class="stat-label">Score estimé</span>
            <span class="stat-value" id="labScoreEst">0</span>
        </div>
    </div>

    <div class="lab-layout">
        <div class="lab-scene" id="labScene" aria-label="Scène du laboratoire d'alchimie">
            <%-- logic.js injecte les 6 artefacts interactifs ici --%>
        </div>

        <aside class="lab-sidebar" aria-label="Compagnon et liste des artefacts">
            <div class="lab-companion-card">
                <img src="${ctx}/assets/images/npc_lab_alchemist.jpg"
                     alt="Automate alchimiste du laboratoire"
                     class="lab-companion-img">
                <p class="lab-companion-text">
                    « Inspectez les étagères et tables du laboratoire pour retrouver mes 6 instruments ! »
                </p>
            </div>

            <div class="lab-checklist">
                <h3>
                    <span class="inline-ico" aria-hidden="true">
                        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round">
                            <path d="M9 3h6"/>
                            <path d="M10 3v6l-5 8a3 3 0 0 0 2.6 4.5h8.8A3 3 0 0 0 19 17l-5-8V3"/>
                        </svg>
                    </span>
                    Artefacts recherchés
                </h3>
                <ul class="lab-items-list" id="labItemsList"></ul>
            </div>
        </aside>
    </div>

    <div class="lab-actions">
        <a href="${ctx}/challenges" class="btn btn-cancel lab-abandon" title="Abandonner et retourner aux défis">
            <span class="inline-ico" aria-hidden="true">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                    <path d="M18 6L6 18M6 6l12 12"/>
                </svg>
            </span>
            Abandonner
        </a>
        <button type="button" class="btn btn-hint" id="labHintBtn">
            <span class="inline-ico" aria-hidden="true">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round">
                    <path d="M9 18h6"/>
                    <path d="M10 22h4"/>
                    <path d="M15.09 14c.18-.98.65-1.74 1.41-2.5A4.65 4.65 0 0 0 18 8 6 6 0 0 0 6 8c0 1 .23 2.23 1.5 3.5A4.61 4.61 0 0 1 8.91 14"/>
                </svg>
            </span>
            Indice (<span id="labHintCount">2</span>)
        </button>
        <button type="button" class="btn btn-restart" id="labRestartBtn">
            <svg viewBox="0 0 16 16" fill="none" style="width:16px;height:16px;vertical-align:text-bottom;margin-right:4px"><path d="M2,8a6,6 0 1,0 12,0a6,6 0 1,0 -12,0 M8,3v5l3,3" stroke="#10B981" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" fill="none"/></svg>
            Recommencer
        </button>
    </div>
</section>

<div class="lab-victory-overlay" id="labVictoryOverlay" hidden>
    <div class="lab-victory-card">
        <h2>Laboratoire élucidé !</h2>
        <p>Tous les artefacts alchimiques ont été retrouvés !</p>
        <div class="lab-victory-stats">
            <div class="lab-v-stat">
                <span class="label">Artefacts</span>
                <span class="value" id="labVFound">6/6</span>
            </div>
            <div class="lab-v-stat">
                <span class="label">Temps</span>
                <span class="value" id="labVTime">0s</span>
            </div>
            <div class="lab-v-stat">
                <span class="label">Score</span>
                <span class="value" id="labVScore">0/100</span>
            </div>
        </div>
        <p><span class="spinner"></span> Validation du score côté serveur...</p>
    </div>
</div>

<jsp:include page="/WEB-INF/views/footer.jsp"/>
