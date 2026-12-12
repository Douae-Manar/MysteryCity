<%--
    ============================================================================
    profile.jsp — Profil joueur et historique des tentatives (BF04, BF13).
    ============================================================================
--%>
<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" language="java" %>
<%@ taglib prefix="c"  uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<jsp:include page="/WEB-INF/views/header.jsp">
    <jsp:param name="pageTitle" value="Mon profil"/>
    <jsp:param name="extraCss"  value="profile.css"/>
    <jsp:param name="bodyTheme" value="theme-city"/>
</jsp:include>

<section class="page-header animate-fade-in-up">
    <h1>
        <span class="inline-ico" aria-hidden="true">
            <svg viewBox="0 0 28 28" fill="none">
                <path d="M14 2L24 6V13.5C24 19.6 19.6 24.4 14 26C8.4 24.4 4 19.6 4 13.5V6L14 2Z"
                      fill="#2563EB" stroke="#1E3A8A" stroke-width="1.8" stroke-linejoin="round"/>
                <circle cx="14" cy="11.5" r="3.2" fill="#FEF3C7" stroke="#92400E" stroke-width="1.4"/>
                <path d="M9.5 19.5C10.3 17 12 15.8 14 15.8C16 15.8 17.7 17 18.5 19.5"
                      fill="#FDE68A" stroke="#92400E" stroke-width="1.4" stroke-linecap="round"/>
            </svg>
        </span>
        Mon profil
    </h1>
    <p>Suivez votre progression, vos récompenses XP et votre historique d'aventure</p>
</section>

<c:choose>
    <c:when test="${user.level == 1}"><c:set var="prevXp" value="0"/>  <c:set var="nextXp" value="50"/></c:when>
    <c:when test="${user.level == 2}"><c:set var="prevXp" value="50"/> <c:set var="nextXp" value="120"/></c:when>
    <c:when test="${user.level == 3}"><c:set var="prevXp" value="120"/><c:set var="nextXp" value="220"/></c:when>
    <c:when test="${user.level == 4}"><c:set var="prevXp" value="220"/><c:set var="nextXp" value="340"/></c:when>
    <c:otherwise>                     <c:set var="prevXp" value="340"/><c:set var="nextXp" value="${user.totalXp}"/></c:otherwise>
</c:choose>
<c:set var="xpPct" value="${nextXp == prevXp ? 100 : (user.totalXp - prevXp) * 100 / (nextXp - prevXp)}"/>
<c:if test="${xpPct > 100}"><c:set var="xpPct" value="100"/></c:if>
<c:if test="${xpPct < 0}"><c:set var="xpPct" value="0"/></c:if>

<section class="profile-card animate-fade-in-up">
    <div class="profile-hero-top">
        <div class="profile-identity">
            <div class="profile-avatar-portrait" data-level="${user.level}">
                <div class="portrait-frame">
                    <img src="${ctx}/assets/images/npc_library_scholar.jpg" alt="Portrait aventurier" class="portrait-img">
                    <div class="portrait-level-badge">Niv. ${user.level}</div>
                </div>
            </div>

            <div class="profile-info">
                <h2>${user.username}</h2>
                <p class="profile-email">${user.email}</p>
                <div class="profile-meta-pills">
                    <span class="tag ${user.admin ? 'tag-QUIZ' : 'tag-difficulty'}">
                        ${user.admin ? 'ADMINISTRATEUR' : 'EXPLORATEUR'}
                    </span>
                    <span class="profile-rank-pill">
                        ${completedStages}/${fn:length(challenges)} étapes validées
                    </span>
                </div>
            </div>
        </div>

        <div class="profile-hero-xp-box">
            <span class="xp-box-label">EXPÉRIENCE CUMULÉE</span>
            <span class="xp-box-val">${user.totalXp} XP</span>
        </div>
    </div>

    <div class="profile-xp-bar-wrap">
        <div class="profile-xp-info">
            <span>Progression niveau ${user.level} → ${user.level < 5 ? user.level + 1 : 5}</span>
            <c:choose>
                <c:when test="${user.level < 5}">
                    <span class="profile-xp-next">Encore ${nextXp - user.totalXp} XP avant le niveau ${user.level + 1}</span>
                </c:when>
                <c:otherwise>
                    <span class="profile-xp-next">Niveau maximum atteint !</span>
                </c:otherwise>
            </c:choose>
        </div>
        <div class="profile-xp-track">
            <div class="profile-xp-fill" style="width: ${xpPct}%"></div>
        </div>
    </div>
</section>

<section class="profile-stats animate-fade-in-up">
    <div class="stat-card">
        <img src="${ctx}/assets/images/level-star.png" alt="Niveau" class="stat-img">
        <span class="stat-label">NIVEAU</span>
        <span class="stat-value">${user.level} sur 5</span>
    </div>
    <div class="stat-card">
        <img src="${ctx}/assets/images/xp-crystal.png" alt="XP" class="stat-img">
        <span class="stat-label">XP TOTAL</span>
        <span class="stat-value">${user.totalXp} points d'expérience</span>
    </div>
    <div class="stat-card">
        <img src="${ctx}/assets/images/icon-etapes.png" alt="Étapes" class="stat-img">
        <span class="stat-label">ÉTAPES RÉUSSIES</span>
        <span class="stat-value">${completedStages}/${fn:length(challenges)} défis complétés</span>
    </div>
    <div class="stat-card">
        <img src="${ctx}/assets/images/icon-tentatives.png" alt="Tentatives" class="stat-img">
        <span class="stat-label">TENTATIVES</span>
        <span class="stat-value">${totalAttempts} parties jouées</span>
    </div>
    <div class="stat-card">
        <img src="${ctx}/assets/images/icon-victoires.png" alt="Réussites" class="stat-img">
        <span class="stat-label">RÉUSSITES</span>
        <span class="stat-value">${successCount} victoires</span>
    </div>
    <div class="stat-card">
        <img src="${ctx}/assets/images/icon-meilleur-score.png" alt="Meilleur score" class="stat-img">
        <span class="stat-label">MEILLEUR SCORE</span>
        <span class="stat-value">${bestScoreOverall}/100 record personnel</span>
    </div>
</section>

<section class="profile-section animate-fade-in-up">
    <h3 class="section-title">
        <span class="inline-ico" aria-hidden="true">
            <svg viewBox="0 0 24 24" fill="none">
                <polygon points="1 6 1 22 8 18 16 22 23 18 23 2 16 6 8 2 1 6" fill="#FEF3C7" stroke="#92400E" stroke-width="1.8" stroke-linejoin="round"/>
                <polygon points="8 2 16 6 16 22 8 18" fill="#BAE6FD" opacity="0.75"/>
                <line x1="8" y1="2" x2="8" y2="18" stroke="#92400E" stroke-width="1.5"/>
                <line x1="16" y1="6" x2="16" y2="22" stroke="#92400E" stroke-width="1.5"/>
            </svg>
        </span>
        Progression par défi
    </h3>

    <div class="challenge-progress-list">
        <c:forEach var="challenge" items="${challenges}">
            <c:set var="p" value="${progressionByChallenge[challenge.id]}"/>
            <c:set var="status" value="${empty p ? 'LOCKED' : p.status}"/>
            <c:set var="bestScore" value="${empty p ? 0 : p.bestScore}"/>
            <c:set var="thumbImg">
                <c:choose>
                    <c:when test="${challenge.type == 'QUIZ'}">bg_library_quiz.jpg</c:when>
                    <c:when test="${challenge.type == 'MEMORY'}">bg_forest_memory.jpg</c:when>
                    <c:when test="${challenge.type == 'ENIGME'}">bg_lab_logic.jpg</c:when>
                    <c:when test="${challenge.type == 'ESCAPE_ROOM'}">bg_arena_challenge.jpg</c:when>
                    <c:otherwise>bg_mystery_city.jpg</c:otherwise>
                </c:choose>
            </c:set>
            <c:set var="playPath">
                <c:choose>
                    <c:when test="${challenge.type == 'QUIZ'}">quiz</c:when>
                    <c:when test="${challenge.type == 'MEMORY'}">memory</c:when>
                    <c:when test="${challenge.type == 'ENIGME'}">logic</c:when>
                    <c:when test="${challenge.type == 'ESCAPE_ROOM'}">arena</c:when>
                    <c:otherwise>quiz</c:otherwise>
                </c:choose>
            </c:set>

            <div class="challenge-progress-item status-${status}">
                <div class="cp-thumb-wrap">
                    <img src="${ctx}/assets/images/${thumbImg}" alt="${challenge.title}" class="cp-thumb-img">
                    <div class="cp-icon zone-${challenge.type}" aria-hidden="true">
                        <c:choose>
                            <c:when test="${challenge.type == 'QUIZ'}">
                                <svg viewBox="0 0 32 32" fill="none">
                                    <defs>
                                        <linearGradient id="bookCoverProf" x1="4" y1="4" x2="28" y2="28" gradientUnits="userSpaceOnUse">
                                            <stop offset="0%" stop-color="#78350F"/><stop offset="100%" stop-color="#451A03"/>
                                        </linearGradient>
                                        <linearGradient id="goldEdgeProf" x1="8" y1="6" x2="24" y2="26" gradientUnits="userSpaceOnUse">
                                            <stop offset="0%" stop-color="#FDE68A"/><stop offset="50%" stop-color="#F59E0B"/><stop offset="100%" stop-color="#92400E"/>
                                        </linearGradient>
                                    </defs>
                                    <rect x="5" y="4" width="22" height="24" rx="3" fill="url(#bookCoverProf)" stroke="#92400E" stroke-width="1.6"/>
                                    <rect x="7" y="6" width="18" height="20" rx="1.5" fill="none" stroke="url(#goldEdgeProf)" stroke-width="1.2"/>
                                    <path d="M16 6v20" stroke="#FDE68A" stroke-width="1.2" stroke-dasharray="2 1"/>
                                    <polygon points="16,10 18,14 22,14.5 19,17.2 20,21 16,19 12,21 13,17.2 10,14.5 14,14" fill="url(#goldEdgeProf)"/>
                                    <circle cx="16" cy="15" r="1.5" fill="#EF4444"/>
                                    <path d="M16 26v4l3-2 3 2v-4" fill="#DC2626"/>
                                </svg>
                            </c:when>
                            <c:when test="${challenge.type == 'MEMORY'}">
                                <svg viewBox="0 0 32 32" fill="none">
                                    <defs>
                                        <linearGradient id="leafGradProf" x1="16" y1="3" x2="16" y2="29" gradientUnits="userSpaceOnUse">
                                            <stop offset="0%" stop-color="#34D399"/><stop offset="50%" stop-color="#059669"/><stop offset="100%" stop-color="#064E3B"/>
                                        </linearGradient>
                                        <linearGradient id="runeGoldProf" x1="8" y1="8" x2="24" y2="24" gradientUnits="userSpaceOnUse">
                                            <stop offset="0%" stop-color="#FEF08A"/><stop offset="100%" stop-color="#D97706"/>
                                        </linearGradient>
                                    </defs>
                                    <circle cx="16" cy="16" r="13" fill="#064E3B" stroke="url(#runeGoldProf)" stroke-width="1.8"/>
                                    <path d="M16 5C10 10 9 18 16 27C23 18 22 10 16 5Z" fill="url(#leafGradProf)" stroke="#A7F3D0" stroke-width="1.2"/>
                                    <path d="M16 7v18M16 13l4-3M16 17l-4-3M16 21l4-3" stroke="url(#runeGoldProf)" stroke-width="1.4" stroke-linecap="round"/>
                                    <circle cx="16" cy="16" r="2.2" fill="#FEF08A" stroke="#78350F" stroke-width="0.8"/>
                                </svg>
                            </c:when>
                            <c:when test="${challenge.type == 'ENIGME'}">
                                <svg viewBox="0 0 32 32" fill="none">
                                    <defs>
                                        <linearGradient id="phialGlassProf" x1="10" y1="4" x2="22" y2="28" gradientUnits="userSpaceOnUse">
                                            <stop offset="0%" stop-color="#C7D2FE"/><stop offset="100%" stop-color="#4338CA"/>
                                        </linearGradient>
                                        <linearGradient id="elixirGradProf" x1="8" y1="14" x2="24" y2="28" gradientUnits="userSpaceOnUse">
                                            <stop offset="0%" stop-color="#F43F5E"/><stop offset="50%" stop-color="#A855F7"/><stop offset="100%" stop-color="#6366F1"/>
                                        </linearGradient>
                                    </defs>
                                    <rect x="13" y="3" width="6" height="3" rx="1.5" fill="#FDE68A" stroke="#78350F" stroke-width="1"/>
                                    <path d="M14 6v4l-6.5 12A3 3 0 0 0 10.1 26h11.8a3 3 0 0 0 2.6-4L18 10V6" fill="url(#phialGlassProf)" opacity="0.4" stroke="#E0E7FF" stroke-width="1.4"/>
                                    <path d="M9.5 20l2.5-4h8l2.5 4a3 3 0 0 1-2.6 4h-7.8a3 3 0 0 1-2.6-4z" fill="url(#elixirGradProf)"/>
                                    <circle cx="14" cy="19" r="1.2" fill="#FFF"/>
                                    <circle cx="18" cy="17" r="0.9" fill="#FFF"/>
                                    <circle cx="15" cy="22" r="1.4" fill="#FFF"/>
                                    <polygon points="16,8 17.2,10.5 20,11 18,12.5 18.5,15 16,13.8 13.5,15 14,12.5 12,11 14.8,10.5" fill="#FBBF24"/>
                                </svg>
                            </c:when>
                            <c:otherwise>
                                <svg viewBox="0 0 32 32" fill="none">
                                    <defs>
                                        <linearGradient id="arenaShieldProf" x1="16" y1="3" x2="16" y2="29" gradientUnits="userSpaceOnUse">
                                            <stop offset="0%" stop-color="#FCD34D"/><stop offset="50%" stop-color="#F59E0B"/><stop offset="100%" stop-color="#B45309"/>
                                        </linearGradient>
                                        <linearGradient id="arenaGoldProf" x1="8" y1="8" x2="24" y2="24" gradientUnits="userSpaceOnUse">
                                            <stop offset="0%" stop-color="#FEF3C7"/><stop offset="100%" stop-color="#F59E0B"/>
                                        </linearGradient>
                                    </defs>
                                    <path d="M16 3L28 7v8c0 7-5 13-12 15-7-2-12-8-12-15V7L16 3z" fill="url(#arenaShieldProf)" stroke="#78350F" stroke-width="1.8" stroke-linejoin="round"/>
                                    <path d="M16 3L28 7v8c0 7-5 13-12 15V3z" fill="url(#arenaGoldProf)" opacity="0.5"/>
                                    <circle cx="16" cy="13" r="4" fill="#DC2626" stroke="#FEF3C7" stroke-width="1.5"/>
                                    <line x1="13" y1="16" x2="19" y2="10" stroke="#FEF3C7" stroke-width="2" stroke-linecap="round"/>
                                    <line x1="19" y1="16" x2="13" y2="10" stroke="#FEF3C7" stroke-width="2" stroke-linecap="round"/>
                                    <polygon points="16,3 18,8 24,8 19,12 21,18 16,15 11,18 13,12 8,8 14,8" fill="#FEF3C7" stroke="#78350F" stroke-width="1"/>
                                </svg>
                            </c:otherwise>
                        </c:choose>
                    </div>
                </div>

                <div class="cp-info">
                    <div class="cp-header-line">
                        <div class="cp-title">${challenge.title}</div>
                        <c:if test="${status != 'LOCKED'}">
                            <a href="${ctx}/${playPath}?id=${challenge.id}" class="cp-action-mini">
                                <c:choose>
                                    <c:when test="${status == 'COMPLETED'}">
                                        <svg viewBox="0 0 16 16" fill="none" style="width:16px;height:16px;vertical-align:text-bottom;margin-right:4px"><path d="M2,8a6,6 0 1,0 12,0a6,6 0 1,0 -12,0 M8,3v5l3,3" stroke="#10B981" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" fill="none"/></svg>
                                        Rejouer
                                    </c:when>
                                    <c:otherwise>
                                        <svg viewBox="0 0 16 16" fill="none" style="width:16px;height:16px;vertical-align:text-bottom;margin-right:4px"><polygon points="3,2 12,7 3,12" fill="#10B981" stroke="#059669" stroke-width="1.5" stroke-linejoin="round"/></svg>
                                        Jouer
                                    </c:otherwise>
                                </c:choose>
                            </a>
                        </c:if>
                    </div>
                    <div class="cp-status-row">
                        <span class="zone-status-pill status-${status}">
                            <c:choose>
                                <c:when test="${status == 'LOCKED'}">
                                    <span class="inline-ico" aria-hidden="true">
                                        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
                                            <rect x="4" y="11" width="16" height="10" rx="2"/>
                                            <path d="M8 11V7a4 4 0 0 1 8 0v4"/>
                                        </svg>
                                    </span>
                                    Verrouillé
                                </c:when>
                                <c:when test="${status == 'AVAILABLE'}">
                                    <svg viewBox="0 0 16 16" fill="none" style="width:16px;height:16px;vertical-align:text-bottom;margin-right:4px"><polygon points="3,2 12,7 3,12" fill="#10B981" stroke="#059669" stroke-width="1.5" stroke-linejoin="round"/></svg>
                                    Disponible
                                </c:when>
                                <c:when test="${status == 'COMPLETED'}">
                                    <svg viewBox="0 0 16 16" fill="none" style="width:16px;height:16px;vertical-align:text-bottom;margin-right:4px"><polyline points="2,7 5,10 12,3" stroke="#10B981" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/></svg>
                                    Réussi
                                </c:when>
                            </c:choose>
                        </span>
                        <c:if test="${status == 'COMPLETED'}">
                            <span class="cp-best">Record : ${bestScore}/100</span>
                        </c:if>
                    </div>
                    <div class="cp-score-bar">
                        <div class="cp-score-fill" style="width: ${bestScore}%"></div>
                    </div>
                </div>
            </div>
        </c:forEach>
    </div>
</section>

<section class="profile-section animate-fade-in-up">
    <h3 class="section-title">
        <span class="inline-ico" aria-hidden="true">
            <svg viewBox="0 0 24 24" fill="none">
                <path d="M6 3h10l4 4v14H6a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z" fill="#FEF3C7" stroke="#92400E" stroke-width="1.8" stroke-linejoin="round"/>
                <polyline points="16 3 16 7 20 7" fill="#FDE68A" stroke="#92400E" stroke-width="1.6" stroke-linejoin="round"/>
                <line x1="8" y1="11" x2="16" y2="11" stroke="#B45309" stroke-width="1.8" stroke-linecap="round"/>
                <line x1="8" y1="15" x2="14" y2="15" stroke="#B45309" stroke-width="1.8" stroke-linecap="round"/>
            </svg>
        </span>
        Historique des tentatives
    </h3>

    <c:choose>
        <c:when test="${empty attempts}">
            <div class="empty-state">
                <p>Aucune tentative pour le moment.</p>
                <a href="${ctx}/challenges" class="btn btn-play" style="margin-top:0.85rem;">
                    <span class="inline-ico" aria-hidden="true">
                        <svg viewBox="0 0 24 24" fill="currentColor"><polygon points="6,4 20,12 6,20"/></svg>
                    </span>
                    Lancer votre première partie
                </a>
            </div>
        </c:when>

        <c:otherwise>
            <div class="history-table-wrap">
                <table class="history-table">
                    <thead>
                        <tr>
                            <th>Date</th>
                            <th>Défi</th>
                            <th>Type</th>
                            <th>Score</th>
                            <th>XP gagnés</th>
                            <th>Résultat</th>
                        </tr>
                    </thead>
                    <tbody>
                        <c:forEach var="att" items="${attempts}">
                            <tr class="${att.success ? 'row-success' : 'row-fail'}">
                                <td class="col-date">${att.formattedCompletedAt}</td>
                                <td class="col-challenge">${att.challenge.title}</td>
                                <td class="col-type">
                                    <span class="tag tag-${att.challenge.type}">${att.challenge.type}</span>
                                </td>
                                <td class="col-score">
                                    <div class="score-mini-bar">
                                        <div class="score-mini-fill" style="width: ${att.score}%"></div>
                                    </div>
                                    <strong>${att.score}</strong>/100
                                </td>
                                <td class="col-xp">
                                    <c:choose>
                                        <c:when test="${att.xpEarned > 0}">
                                            <span class="xp-gained">+${att.xpEarned} XP</span>
                                        </c:when>
                                        <c:otherwise>
                                            <span class="xp-none">&mdash;</span>
                                        </c:otherwise>
                                    </c:choose>
                                </td>
                                <td class="col-result">
                                    <c:choose>
                                        <c:when test="${att.success}">
                                            <span class="result-pill result-success">
                                                <svg viewBox="0 0 16 16" fill="none" style="width:16px;height:16px;vertical-align:text-bottom;margin-right:4px"><polyline points="2,7 5,10 12,3" stroke="#10B981" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/></svg>
                                                Réussi
                                            </span>
                                        </c:when>
                                        <c:otherwise>
                                            <span class="result-pill result-fail">
                                                <svg viewBox="0 0 16 16" fill="none" style="width:16px;height:16px;vertical-align:text-bottom;margin-right:4px"><line x1="3" y1="3" x2="13" y2="13" stroke="#EF4444" stroke-width="2" stroke-linecap="round"/><line x1="13" y1="3" x2="3" y2="13" stroke="#EF4444" stroke-width="2" stroke-linecap="round"/></svg>
                                                Échec
                                            </span>
                                        </c:otherwise>
                                    </c:choose>
                                </td>
                            </tr>
                        </c:forEach>
                    </tbody>
                </table>
            </div>
        </c:otherwise>
    </c:choose>
</section>

<div class="profile-actions">
    <a href="${ctx}/home" class="btn btn-cancel">&larr; Tableau de bord</a>
    <a href="${ctx}/leaderboard" class="btn btn-primary">
        <span class="inline-ico" aria-hidden="true">
            <svg viewBox="0 0 24 24" fill="none">
                <path d="M7 4h10v6.5c0 3-2.2 5.5-5 5.5s-5-2.5-5-5.5V4z" fill="#FBBF24" stroke="#FFFBEB" stroke-width="1.6" stroke-linejoin="round"/>
                <rect x="10.5" y="16" width="3" height="3" fill="#FDE68A"/>
                <rect x="8" y="19" width="8" height="2" rx="1" fill="#FFFBEB"/>
            </svg>
        </span>
        Classement
    </a>
    <a href="${ctx}/challenges" class="btn btn-play">
        <span class="inline-ico" aria-hidden="true">
            <svg viewBox="0 0 24 24" fill="currentColor"><polygon points="6,4 20,12 6,20"/></svg>
        </span>
        Nouvelle partie
    </a>
</div>

<jsp:include page="/WEB-INF/views/footer.jsp"/>
