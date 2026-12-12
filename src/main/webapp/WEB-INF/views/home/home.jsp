<%--
    ============================================================================
    home.jsp — Tableau de bord du joueur (BF04) — Style Jeu AAA / Maquettes
    ============================================================================
    Projet : Mystery City (Jakarta EE 10 / WildFly 41)
    Rôle : Dashboard joueur avec profil RPG, progression, carte et étapes illustrées.
    ============================================================================
--%>
<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<jsp:include page="/WEB-INF/views/header.jsp">
    <jsp:param name="pageTitle" value="Tableau de bord"/>
    <jsp:param name="extraCss"  value="home.css"/>
    <jsp:param name="bodyTheme" value="theme-city"/>
</jsp:include>

<c:if test="${not empty infoMessage}">
    <div class="alert alert-success animate-fade-in-up">
        <svg viewBox="0 0 16 16" fill="none" style="width:16px;height:16px;vertical-align:text-bottom;margin-right:6px"><polyline points="3,8 6,11 13,4" stroke="#10B981" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/></svg>
        ${infoMessage}
    </div>
</c:if>

<%-- =========================================================================
     1. Profil Joueur Élite / HUD RPG (Maquette Image 2 Rehaussée)
     (CARTE SUPPRIMÉE SELON DEMANDE UTILISATEUR)
     ========================================================================= --%>
<%-- Carte dashboard-hero supprimée pour simplifier la page home --%>

<%-- =========================================================================
     2. Bandeau Continuer l'aventure
     ========================================================================= --%>
<c:if test="${not empty nextAvailable}">
    <c:set var="nextUrl" value="${nextAvailable.type.gameUrl}"/>
    <section class="cta-continue animate-fade-in-up">
        <div class="cta-content">
            <h2>
                Continuer votre aventure
            </h2>
            <p>Prochaine étape disponible : <strong>${nextAvailable.title}</strong> (+${nextAvailable.xpReward} XP &middot; ${nextAvailable.difficulty.label})</p>
        </div>
        <a href="${ctx}/${nextUrl}?id=${nextAvailable.id}" class="btn btn-submit btn-large">
            <span class="inline-ico" aria-hidden="true">
                <svg viewBox="0 0 24 24" fill="currentColor"><polygon points="6,4 20,12 6,20"/></svg>
            </span>
            Jouer maintenant
        </a>
    </section>
</c:if>

<%-- =========================================================================
     3. Carte Interactive de la Cité
     ========================================================================= --%>
<section class="city-map-section animate-fade-in-up">
    <div class="map-header-row">
        <div>
            <h2 class="section-title">
                <span class="inline-ico" aria-hidden="true">
                    <svg viewBox="0 0 24 24" fill="none">
                        <polygon points="1 6 1 22 8 18 16 22 23 18 23 2 16 6 8 2 1 6" fill="#FEF3C7" stroke="#92400E" stroke-width="1.8" stroke-linejoin="round"/>
                        <polygon points="8 2 16 6 16 22 8 18" fill="#BAE6FD" opacity="0.75"/>
                        <line x1="8" y1="2" x2="8" y2="18" stroke="#92400E" stroke-width="1.6"/>
                        <line x1="16" y1="6" x2="16" y2="22" stroke="#92400E" stroke-width="1.6"/>
                        <circle cx="17" cy="11" r="2.2" fill="#EF4444" stroke="#FFFFFF" stroke-width="1"/>
                    </svg>
                </span>
                Carte de Mystery City
            </h2>
            <p class="section-subtitle">Cliquez directement sur un monument débloqué pour lancer son mini-jeu.</p>
        </div>
        <a href="${ctx}/challenges" class="btn btn-replay">Voir tous les défis</a>
    </div>

    <div class="interactive-city-board" role="region" aria-label="Carte illustrée de Mystery City">
        <img src="${ctx}/assets/images/city_map_board.jpg"
             alt="Carte illustrée des 4 quartiers de Mystery City"
             class="city-board-img">

        <c:forEach var="challenge" items="${challenges}">
            <c:set var="pinStatus" value="LOCKED"/>
            <c:forEach var="p" items="${progressions}">
                <c:if test="${p.challenge.id == challenge.id}">
                    <c:set var="pinStatus" value="${p.status}"/>
                </c:if>
            </c:forEach>
            <c:set var="pinUrl" value="${challenge.type.gameUrl}"/>
            <c:set var="pinPos">
                <c:choose>
                    <c:when test="${challenge.orderIndex == 1}">left: 22%; top: 70%;</c:when>
                    <c:when test="${challenge.orderIndex == 2}">left: 44%; top: 24%;</c:when>
                    <c:when test="${challenge.orderIndex == 3}">left: 64%; top: 55%;</c:when>
                    <c:otherwise>left: 86%; top: 25%;</c:otherwise>
                </c:choose>
            </c:set>

            <c:choose>
                <c:when test="${pinStatus == 'LOCKED'}">
                    <div class="map-pin status-LOCKED" style="${pinPos}" title="Étape verrouillée : terminez la précédente">
                        <span class="map-pin-orb">
                            <span class="map-pin-inner-ico">
                                <c:choose>
                                    <c:when test="${challenge.type == 'QUIZ'}">
                                        <img src="${ctx}/assets/images/district-bibliotheque.png" alt="Bibliothèque" class="district-icon">
                                    </c:when>
                                    <c:when test="${challenge.type == 'MEMORY'}">
                                        <img src="${ctx}/assets/images/district-foret.png" alt="Forêt" class="district-icon">
                                    </c:when>
                                    <c:when test="${challenge.type == 'ENIGME'}">
                                        <img src="${ctx}/assets/images/district-laboratoire.png" alt="Laboratoire" class="district-icon">
                                    </c:when>
                                    <c:otherwise>
                                        <img src="${ctx}/assets/images/district-arene.png" alt="Arène" class="district-icon">
                                    </c:otherwise>
                                </c:choose>
                            </span>
                            <span class="map-pin-badge" aria-hidden="true">
                                <svg viewBox="0 0 16 16" fill="none"><rect x="3" y="5" width="10" height="8" rx="1" fill="#92400E" stroke="#F59E0B" stroke-width="1.2"/><path d="M6 5V3a2 2 0 0 1 4 0v2" stroke="#F59E0B" stroke-width="1.2" stroke-linecap="round"/></svg>
                            </span>
                        </span>
                        <span class="map-pin-label">${challenge.title}</span>
                    </div>
                </c:when>
                <c:otherwise>
                    <a href="${ctx}/${pinUrl}?id=${challenge.id}" class="map-pin status-${pinStatus}" style="${pinPos}">
                        <span class="map-pin-orb">
                            <span class="map-pin-inner-ico">
                                <c:choose>
                                    <c:when test="${challenge.type == 'QUIZ'}">
                                        <img src="${ctx}/assets/images/district-bibliotheque.png" alt="Bibliothèque" class="district-icon">
                                    </c:when>
                                    <c:when test="${challenge.type == 'MEMORY'}">
                                        <img src="${ctx}/assets/images/district-foret.png" alt="Forêt" class="district-icon">
                                    </c:when>
                                    <c:when test="${challenge.type == 'ENIGME'}">
                                        <img src="${ctx}/assets/images/district-laboratoire.png" alt="Laboratoire" class="district-icon">
                                    </c:when>
                                    <c:otherwise>
                                        <img src="${ctx}/assets/images/district-arene.png" alt="Arène" class="district-icon">
                                    </c:otherwise>
                                </c:choose>
                            </span>
                            <span class="map-pin-badge">
                                <c:choose>
                                    <c:when test="${pinStatus == 'COMPLETED'}">
                                        <svg viewBox="0 0 16 16" fill="none"><polyline points="3,8 6,11 13,4" stroke="#10B981" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/></svg>
                                    </c:when>
                                    <c:otherwise>
                                        <svg viewBox="0 0 16 16" fill="none"><polygon points="5,4 13,8 5,12" fill="#10B981" stroke="#059669" stroke-width="1.5" stroke-linejoin="round"/></svg>
                                    </c:otherwise>
                                </c:choose>
                            </span>
                        </span>
                        <span class="map-pin-label">${challenge.title}</span>
                    </a>
                </c:otherwise>
            </c:choose>
        </c:forEach>
    </div>

    <%-- =========================================================================
         4. Cartes des Étapes Illustrées (Style Maquettes Image 4 & 5 — Remplace Image 3)
         ========================================================================= --%>
    <div class="challenges-grid">
        <c:forEach var="p" items="${progressions}">
            <c:set var="challenge" value="${p.challenge}"/>
            <c:set var="gameUrl" value="${challenge.type.gameUrl}"/>
            <c:set var="bannerImage" value="${challenge.type.bannerImage}"/>
            <c:set var="submodeLabel" value="${challenge.type.submodeLabel}"/>
            <c:set var="difficultyLabel" value="${challenge.difficulty.label}"/>
            <c:set var="statusLabel" value="${p.status == 'COMPLETED' ? 'Terminé' : (p.status == 'AVAILABLE' ? 'Disponible' : 'Verrouillé')}"/>

            <article class="challenge-card status-${p.status}">
                <div class="challenge-banner">
                    <img src="${ctx}/assets/images/${bannerImage}"
                         alt="${challenge.title}"
                         class="challenge-banner-img">
                    <div class="challenge-banner-scrim" aria-hidden="true"></div>

                    <%-- Emblème réaliste de jeu AAA --%>
                    <span class="challenge-zone-badge zone-${challenge.type}" aria-hidden="true">
                        <c:choose>
                            <c:when test="${challenge.type == 'QUIZ'}">
                                <%-- Grimoire de Savoir --%>
                                <svg viewBox="0 0 32 32" fill="none">
                                    <defs>
                                        <linearGradient id="bookCoverH" x1="4" y1="4" x2="28" y2="28" gradientUnits="userSpaceOnUse">
                                            <stop offset="0%" stop-color="#78350F"/><stop offset="100%" stop-color="#451A03"/>
                                        </linearGradient>
                                        <linearGradient id="goldEdgeH" x1="8" y1="6" x2="24" y2="26" gradientUnits="userSpaceOnUse">
                                            <stop offset="0%" stop-color="#FDE68A"/><stop offset="50%" stop-color="#F59E0B"/><stop offset="100%" stop-color="#92400E"/>
                                        </linearGradient>
                                    </defs>
                                    <rect x="5" y="4" width="22" height="24" rx="3" fill="url(#bookCoverH)" stroke="#92400E" stroke-width="1.6"/>
                                    <rect x="7" y="6" width="18" height="20" rx="1.5" fill="none" stroke="url(#goldEdgeH)" stroke-width="1.2"/>
                                    <path d="M16 6v20" stroke="#FDE68A" stroke-width="1.2" stroke-dasharray="2 1"/>
                                    <polygon points="16,10 18,14 22,14.5 19,17.2 20,21 16,19 12,21 13,17.2 10,14.5 14,14" fill="url(#goldEdgeH)"/>
                                    <circle cx="16" cy="15" r="1.5" fill="#EF4444"/>
                                    <path d="M16 26v4l3-2 3 2v-4" fill="#DC2626"/>
                                </svg>
                            </c:when>
                            <c:when test="${challenge.type == 'MEMORY'}">
                                <%-- Rune Sylvestre & Émeraude sacrée --%>
                                <svg viewBox="0 0 32 32" fill="none">
                                    <defs>
                                        <linearGradient id="leafGradH" x1="16" y1="3" x2="16" y2="29" gradientUnits="userSpaceOnUse">
                                            <stop offset="0%" stop-color="#34D399"/><stop offset="50%" stop-color="#059669"/><stop offset="100%" stop-color="#064E3B"/>
                                        </linearGradient>
                                        <linearGradient id="runeGoldH" x1="8" y1="8" x2="24" y2="24" gradientUnits="userSpaceOnUse">
                                            <stop offset="0%" stop-color="#FEF08A"/><stop offset="100%" stop-color="#D97706"/>
                                        </linearGradient>
                                    </defs>
                                    <circle cx="16" cy="16" r="13" fill="#064E3B" stroke="url(#runeGoldH)" stroke-width="1.8"/>
                                    <path d="M16 5C10 10 9 18 16 27C23 18 22 10 16 5Z" fill="url(#leafGradH)" stroke="#A7F3D0" stroke-width="1.2"/>
                                    <path d="M16 7v18M16 13l4-3M16 17l-4-3M16 21l4-3" stroke="url(#runeGoldH)" stroke-width="1.4" stroke-linecap="round"/>
                                    <circle cx="16" cy="16" r="2.2" fill="#FEF08A" stroke="#78350F" stroke-width="0.8"/>
                                </svg>
                            </c:when>
                            <c:when test="${challenge.type == 'ENIGME'}">
                                <%-- Fiole d'Alchimie Céleste --%>
                                <svg viewBox="0 0 32 32" fill="none">
                                    <defs>
                                        <linearGradient id="phialGlassH" x1="10" y1="4" x2="22" y2="28" gradientUnits="userSpaceOnUse">
                                            <stop offset="0%" stop-color="#C7D2FE"/><stop offset="100%" stop-color="#4338CA"/>
                                        </linearGradient>
                                        <linearGradient id="elixirGradH" x1="8" y1="14" x2="24" y2="28" gradientUnits="userSpaceOnUse">
                                            <stop offset="0%" stop-color="#F43F5E"/><stop offset="50%" stop-color="#A855F7"/><stop offset="100%" stop-color="#6366F1"/>
                                        </linearGradient>
                                    </defs>
                                    <rect x="13" y="3" width="6" height="3" rx="1.5" fill="#FDE68A" stroke="#78350F" stroke-width="1"/>
                                    <path d="M14 6v4l-6.5 12A3 3 0 0 0 10.1 26h11.8a3 3 0 0 0 2.6-4L18 10V6" fill="url(#phialGlassH)" opacity="0.4" stroke="#E0E7FF" stroke-width="1.4"/>
                                    <path d="M9.5 20l2.5-4h8l2.5 4a3 3 0 0 1-2.6 4h-7.8a3 3 0 0 1-2.6-4z" fill="url(#elixirGradH)"/>
                                    <circle cx="14" cy="19" r="1.2" fill="#FFF"/>
                                    <circle cx="18" cy="17" r="0.9" fill="#FFF"/>
                                    <circle cx="15" cy="22" r="1.4" fill="#FFF"/>
                                    <polygon points="16,8 17.2,10.5 20,11 18,12.5 18.5,15 16,13.8 13.5,15 14,12.5 12,11 14.8,10.5" fill="#FBBF24"/>
                                </svg>
                            </c:when>
                            <c:otherwise>
                                <%-- Bouclier Solaire de l'Arène --%>
                                <svg viewBox="0 0 32 32" fill="none">
                                    <defs>
                                        <linearGradient id="arenaShieldH" x1="16" y1="3" x2="16" y2="29" gradientUnits="userSpaceOnUse">
                                            <stop offset="0%" stop-color="#FDE68A"/><stop offset="40%" stop-color="#F59E0B"/><stop offset="100%" stop-color="#9A3412"/>
                                        </linearGradient>
                                    </defs>
                                    <path d="M16 3L27 7v9c0 7-5 12-11 14C10 28 5 23 5 16V7l11-4z" fill="url(#arenaShieldH)" stroke="#78350F" stroke-width="1.8"/>
                                    <path d="M16 6.5L24 9.5v6.5c0 5-3.5 8.5-8 10-4.5-1.5-8-5-8-10V9.5l8-3z" fill="#FFFBEB" opacity="0.25"/>
                                    <circle cx="16" cy="15" r="4" fill="#FEF08A" stroke="#78350F" stroke-width="1"/>
                                    <path d="M16 8v3M16 19v3M10 15h3M19 15h3M12 11l2 2M18 17l2 2M12 19l2-2M18 13l2-2" stroke="#B45309" stroke-width="1.5" stroke-linecap="round"/>
                                </svg>
                            </c:otherwise>
                        </c:choose>
                    </span>

                    <span class="challenge-banner-status status-pill-${p.status}">
                        <c:if test="${p.status == 'COMPLETED'}">
                            <svg viewBox="0 0 14 14" fill="none" style="width:14px;height:14px;vertical-align:text-bottom;margin-right:4px"><polyline points="2,7 5,10 12,3" stroke="#10B981" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/></svg>
                        </c:if>
                        <c:if test="${p.status == 'AVAILABLE'}">
                            <svg viewBox="0 0 14 14" fill="none" style="width:14px;height:14px;vertical-align:text-bottom;margin-right:4px"><polygon points="3,2 12,7 3,12" fill="#10B981" stroke="#059669" stroke-width="1.5" stroke-linejoin="round"/></svg>
                        </c:if>
                        <c:if test="${p.status == 'LOCKED'}">
                            <svg viewBox="0 0 14 14" fill="none" style="width:14px;height:14px;vertical-align:text-bottom;margin-right:4px"><rect x="2" y="5" width="10" height="7" rx="1" fill="#92400E" stroke="#F59E0B" stroke-width="1.2"/><path d="M5 5V3a2 2 0 0 1 4 0v2" stroke="#F59E0B" stroke-width="1.2" stroke-linecap="round"/></svg>
                        </c:if>
                        ${statusLabel}
                    </span>
                </div>

                <div class="challenge-body">
                    <div class="challenge-eyebrow">Étape ${challenge.orderIndex} &middot; ${submodeLabel}</div>
                    <h2 class="challenge-title">${challenge.title}</h2>
                    <p class="challenge-desc">${challenge.description}</p>

                    <hr class="challenge-divider">

                    <div class="challenge-stats-row">
                        <span class="challenge-xp-diff">+${challenge.xpReward} XP &middot; ${difficultyLabel}</span>
                        <span class="challenge-record-text">
                            <c:choose>
                                <c:when test="${p.status == 'COMPLETED'}">Record : ${p.bestScore}/100</c:when>
                                <c:otherwise>Seuil : 60/100</c:otherwise>
                            </c:choose>
                        </span>
                    </div>

                    <div class="challenge-action">
                        <c:choose>
                            <c:when test="${p.status == 'COMPLETED'}">
                                <a class="btn btn-replay-outline" href="${ctx}/${gameUrl}?id=${challenge.id}">
                                    <span class="inline-ico" aria-hidden="true">
                                        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
                                            <path d="M3 12a9 9 0 1 0 3-6.7L3 8"/>
                                            <polyline points="3 3 3 8 8 8"/>
                                        </svg>
                                    </span>
                                    Rejouer pour s'entraîner
                                </a>
                            </c:when>
                            <c:when test="${p.status == 'AVAILABLE'}">
                                <a class="btn btn-submit" href="${ctx}/${gameUrl}?id=${challenge.id}">
                                    <span class="inline-ico" aria-hidden="true">
                                        <svg viewBox="0 0 24 24" fill="currentColor"><polygon points="6,4 20,12 6,20"/></svg>
                                    </span>
                                    Jouer maintenant
                                </a>
                            </c:when>
                            <c:otherwise>
                                <button type="button" class="btn btn-locked" disabled>
                                    <span class="inline-ico" aria-hidden="true">
                                        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round">
                                            <rect x="4" y="11" width="16" height="10" rx="2"/>
                                            <path d="M8 11V7a4 4 0 0 1 8 0v4"/>
                                        </svg>
                                    </span>
                                    Verrouillé
                                </button>
                            </c:otherwise>
                        </c:choose>
                    </div>
                </div>
            </article>
        </c:forEach>
    </div>
</section>

<%-- =========================================================================
     5. Raccourcis Rapides (Menu Navigation de Jeu)
     ========================================================================= --%>
<section class="quick-links animate-fade-in-up">
    <a href="${ctx}/leaderboard" class="quick-link">
        <span class="quick-icon qi-trophy" aria-hidden="true">
            <img src="${ctx}/assets/images/champions-trophy.png" alt="Classement" class="quick-icon-img">
        </span>
        <span class="quick-text">
            <span class="quick-label">Classement mondial</span>
            <span class="quick-sub">Top explorateurs &amp; podium</span>
        </span>
        <span class="quick-arrow" aria-hidden="true">&rarr;</span>
    </a>

    <a href="${ctx}/profile" class="quick-link">
        <span class="quick-icon qi-profile" aria-hidden="true">
            <img src="${ctx}/assets/images/avatar-generic.png" alt="Profil" class="quick-icon-img">
        </span>
        <span class="quick-text">
            <span class="quick-label">Mon profil &amp; historique</span>
            <span class="quick-sub">Stats, XP &amp; tentatives</span>
        </span>
        <span class="quick-arrow" aria-hidden="true">&rarr;</span>
    </a>

    <a href="${ctx}/challenges" class="quick-link">
        <span class="quick-icon qi-challenges" aria-hidden="true">
            <img src="${ctx}/assets/images/district-bibliotheque.png" alt="Défis" class="quick-icon-img">
        </span>
        <span class="quick-text">
            <span class="quick-label">Explorer tous les défis</span>
            <span class="quick-sub">4 quartiers &amp; mini-jeux</span>
        </span>
        <span class="quick-arrow" aria-hidden="true">&rarr;</span>
    </a>
</section>

<jsp:include page="/WEB-INF/views/footer.jsp"/>