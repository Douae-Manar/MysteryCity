<%--
    ============================================================================
    index.jsp — Page d'accueil PUBLIQUE (Style Jeu AAA / Affiche Maquettes)
    ============================================================================
    Projet : Mystery City (Jakarta EE 10 / WildFly 41)
    Rôle : Landing page publique présentant l'univers, les 4 quartiers et les mini-jeux.
    ============================================================================
--%>
<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:if test="${not empty sessionScope.loggedUser}">
    <c:redirect url="/home"/>
</c:if>
<jsp:include page="/WEB-INF/views/header.jsp">
    <jsp:param name="pageTitle" value="Bienvenue"/>
    <jsp:param name="extraCss"  value="home.css"/>
    <jsp:param name="bodyTheme" value="theme-city"/>
</jsp:include>

<section class="page-header animate-fade-in-up">
    <h1>
        <span class="inline-ico hero-brand-mark" aria-hidden="true" style="width:58px;height:58px;">
            <%-- Blason Réaliste Mystery City Hero --%>
            <svg viewBox="0 0 54 54" fill="none">
                <defs>
                    <linearGradient id="crestGoldH" x1="27" y1="2" x2="27" y2="52" gradientUnits="userSpaceOnUse">
                        <stop offset="0%" stop-color="#FFFBEB"/>
                        <stop offset="25%" stop-color="#FDE68A"/>
                        <stop offset="55%" stop-color="#F59E0B"/>
                        <stop offset="85%" stop-color="#B45309"/>
                        <stop offset="100%" stop-color="#78350F"/>
                    </linearGradient>
                    <linearGradient id="crestDarkH" x1="27" y1="6" x2="27" y2="46" gradientUnits="userSpaceOnUse">
                        <stop offset="0%" stop-color="#1E293B"/>
                        <stop offset="50%" stop-color="#0F172A"/>
                        <stop offset="100%" stop-color="#020617"/>
                    </linearGradient>
                    <linearGradient id="gemRubyH" x1="27" y1="25" x2="27" y2="33" gradientUnits="userSpaceOnUse">
                        <stop offset="0%" stop-color="#FDA4AF"/>
                        <stop offset="40%" stop-color="#E11D48"/>
                        <stop offset="100%" stop-color="#881337"/>
                    </linearGradient>
                    <linearGradient id="swordBladeH" x1="12" y1="12" x2="42" y2="42" gradientUnits="userSpaceOnUse">
                        <stop offset="0%" stop-color="#FFFFFF"/>
                        <stop offset="60%" stop-color="#94A3B8"/>
                        <stop offset="100%" stop-color="#475569"/>
                    </linearGradient>
                </defs>

                <path d="M12 14C7 8 2 11 3 17C4 22 9 24 13 25" stroke="url(#crestGoldH)" stroke-width="2.2" stroke-linecap="round"/>
                <path d="M42 14C47 8 52 11 51 17C50 22 45 24 41 25" stroke="url(#crestGoldH)" stroke-width="2.2" stroke-linecap="round"/>

                <line x1="14" y1="14" x2="40" y2="40" stroke="url(#swordBladeH)" stroke-width="2.2" stroke-linecap="round"/>
                <line x1="40" y1="14" x2="14" y2="40" stroke="url(#swordBladeH)" stroke-width="2.2" stroke-linecap="round"/>
                <circle cx="12" cy="12" r="2.2" fill="#F59E0B" stroke="#78350F" stroke-width="1"/>
                <circle cx="42" cy="12" r="2.2" fill="#F59E0B" stroke="#78350F" stroke-width="1"/>

                <path d="M27 3L44 9.5V25C44 37 36 46.5 27 50C18 46.5 10 37 10 25V9.5L27 3Z"
                      fill="url(#crestGoldH)" stroke="#451A03" stroke-width="1.8" stroke-linejoin="round"/>
                <path d="M27 7L40 12.5V25C40 34.5 33.5 42.5 27 45.5C20.5 42.5 14 34.5 14 25V12.5L27 7Z"
                          fill="url(#crestDarkH)" stroke="#B45309" stroke-width="1.4"/>

                <path d="M27 10L30 24L27 22L24 24L27 10Z" fill="#FDE68A" opacity="0.5"/>
                <path d="M21 37V24L27 18L33 24V37H21Z" fill="#FFFDF7" stroke="#78350F" stroke-width="1.4" stroke-linejoin="round"/>
                <polygon points="27,14 31,18 23,18" fill="#F59E0B" stroke="#78350F" stroke-width="1"/>
                <polygon points="27,23 31,27 27,32 23,27" fill="url(#gemRubyH)" stroke="#FFFBEB" stroke-width="1"/>
                <path d="M18 44C21 47 24 48 27 48.5C30 48 33 47 36 44" stroke="#FDE68A" stroke-width="2" stroke-linecap="round"/>
            </svg>
        </span>
        Mystery City
    </h1>
    <p>Explorez &middot; Jouez &middot; Progressez &mdash; 4 quartiers fantastiques baignés de soleil et 4 mini-jeux uniques</p>
    <div style="display:flex;justify-content:center;gap:1rem;flex-wrap:wrap;margin-top:1.25rem;">
        <a href="${ctx}/register" class="btn btn-submit btn-large">
            <img src="${ctx}/assets/images/btn-commencer.png" alt="Commencer" class="btn-icon-img">
            Commencer l'aventure
        </a>
        <a href="${ctx}/login" class="btn btn-primary btn-large">Se connecter</a>
    </div>
</section>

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
                La cité de Mystery City
            </h2>
            <p class="section-subtitle">Progressez étape par étape à travers nos 4 lieux emblématiques et grimpez au classement.</p>
        </div>
    </div>

    <div class="interactive-city-board" style="margin-bottom:1.5rem;">
        <img src="${ctx}/assets/images/city_map_board.jpg"
             alt="Vue panoramique des 4 quartiers de Mystery City"
             class="city-board-img">
    </div>

    <%-- Grille 2x2 des 4 étapes avec bannières illustrées réalistes (Image 4 & 5) --%>
    <div class="challenges-grid">

        <!-- Étape 1 : La Bibliothèque -->
        <article class="challenge-card status-AVAILABLE">
            <div class="challenge-banner">
                <img src="${ctx}/assets/images/bg_library_quiz.jpg" alt="La Bibliothèque" class="challenge-banner-img">
                <div class="challenge-banner-scrim" aria-hidden="true"></div>
                <span class="challenge-zone-badge zone-QUIZ" aria-hidden="true">
                    <svg viewBox="0 0 32 32" fill="none">
                        <rect x="5" y="4" width="22" height="24" rx="3" fill="#78350F" stroke="#92400E" stroke-width="1.6"/>
                        <rect x="7" y="6" width="18" height="20" rx="1.5" fill="none" stroke="#FDE68A" stroke-width="1.2"/>
                        <path d="M16 6v20" stroke="#FDE68A" stroke-width="1.2" stroke-dasharray="2 1"/>
                        <polygon points="16,10 18,14 22,14.5 19,17.2 20,21 16,19 12,21 13,17.2 10,14.5 14,14" fill="#FBBF24"/>
                        <circle cx="16" cy="15" r="1.5" fill="#EF4444"/>
                    </svg>
                </span>
                <span class="challenge-banner-status status-pill-AVAILABLE">
                    <svg viewBox="0 0 14 14" fill="none" style="width:14px;height:14px;vertical-align:text-bottom;margin-right:4px"><polygon points="3,2 12,7 3,12" fill="#10B981" stroke="#059669" stroke-width="1.5" stroke-linejoin="round"/></svg>
                    Disponible
                </span>
            </div>
            <div class="challenge-body">
                <div class="challenge-eyebrow">Étape 1 &middot; Quiz du Savoir</div>
                <h2 class="challenge-title">LA BIBLIOTHÈQUE</h2>
                <p class="challenge-desc">Le seul QCM de l'aventure : répondez à 5 questions de culture et de magie web pour ouvrir les portes de la Forêt.</p>
                <hr class="challenge-divider">
                <div class="challenge-stats-row">
                    <span class="challenge-xp-diff">+50 XP &middot; Facile</span>
                    <span class="challenge-record-text">Seuil : 60/100</span>
                </div>
                <div class="challenge-action">
                    <a class="btn btn-submit" href="${ctx}/login">
                        <span class="inline-ico" aria-hidden="true"><svg viewBox="0 0 24 24" fill="currentColor"><polygon points="6,4 20,12 6,20"/></svg></span>
                        Jouer maintenant
                    </a>
                </div>
            </div>
        </article>

        <!-- Étape 2 : La Forêt mystérieuse -->
        <article class="challenge-card status-COMPLETED">
            <div class="challenge-banner">
                <img src="${ctx}/assets/images/bg_forest_memory.jpg" alt="La Forêt mystérieuse" class="challenge-banner-img">
                <div class="challenge-banner-scrim" aria-hidden="true"></div>
                <span class="challenge-zone-badge zone-MEMORY" aria-hidden="true">
                    <svg viewBox="0 0 32 32" fill="none">
                        <circle cx="16" cy="16" r="13" fill="#064E3B" stroke="#FDE68A" stroke-width="1.8"/>
                        <path d="M16 5C10 10 9 18 16 27C23 18 22 10 16 5Z" fill="#059669" stroke="#A7F3D0" stroke-width="1.2"/>
                        <path d="M16 7v18M16 13l4-3M16 17l-4-3" stroke="#FDE68A" stroke-width="1.4" stroke-linecap="round"/>
                        <circle cx="16" cy="16" r="2" fill="#FEF08A"/>
                    </svg>
                </span>
                <span class="challenge-banner-status status-pill-COMPLETED">
                    <svg viewBox="0 0 14 14" fill="none" style="width:14px;height:14px;vertical-align:text-bottom;margin-right:4px"><polyline points="2,7 5,10 12,3" stroke="#10B981" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/></svg>
                    Terminé
                </span>
            </div>
            <div class="challenge-body">
                <div class="challenge-eyebrow">Étape 2 &middot; Memory 3D des Runes</div>
                <h2 class="challenge-title">LA FORÊT MYSTÉRIEUSE</h2>
                <p class="challenge-desc">Retrouvez les 6 paires dissimulées sous les feuilles enchantées. Votre score combine efficacité (60 pts) et rapidité (40 pts).</p>
                <hr class="challenge-divider">
                <div class="challenge-stats-row">
                    <span class="challenge-xp-diff">+70 XP &middot; Moyen</span>
                    <span class="challenge-record-text">Record : 84/100</span>
                </div>
                <div class="challenge-action">
                    <a class="btn btn-replay-outline" href="${ctx}/login">
                        <span class="inline-ico" aria-hidden="true">
                            <svg viewBox="0 0 16 16" fill="none" style="width:16px;height:16px"><path d="M2,8a6,6 0 1,0 12,0a6,6 0 1,0 -12,0 M8,3v5l3,3" stroke="#10B981" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" fill="none"/></svg>
                        </span>
                        Rejouer pour s'entraîner
                    </a>
                </div>
            </div>
        </article>

        <!-- Étape 3 : Le Laboratoire secret -->
        <article class="challenge-card status-AVAILABLE">
            <div class="challenge-banner">
                <img src="${ctx}/assets/images/bg_lab_logic.jpg" alt="Le Laboratoire secret" class="challenge-banner-img">
                <div class="challenge-banner-scrim" aria-hidden="true"></div>
                <span class="challenge-zone-badge zone-LOGIC" aria-hidden="true">
                    <svg viewBox="0 0 32 32" fill="none">
                        <rect x="13" y="3" width="6" height="3" rx="1.5" fill="#FDE68A" stroke="#78350F" stroke-width="1"/>
                        <path d="M14 6v4l-6.5 12A3 3 0 0 0 10.1 26h11.8a3 3 0 0 0 2.6-4L18 10V6" fill="#4338CA" opacity="0.4" stroke="#E0E7FF" stroke-width="1.4"/>
                        <path d="M9.5 20l2.5-4h8l2.5 4a3 3 0 0 1-2.6 4h-7.8a3 3 0 0 1-2.6-4z" fill="#A855F7"/>
                        <circle cx="14" cy="19" r="1.2" fill="#FFF"/>
                        <circle cx="18" cy="17" r="0.9" fill="#FFF"/>
                    </svg>
                </span>
                <span class="challenge-banner-status status-pill-AVAILABLE">
                    <svg viewBox="0 0 14 14" fill="none" style="width:14px;height:14px;vertical-align:text-bottom;margin-right:4px"><polygon points="3,2 12,7 3,12" fill="#10B981" stroke="#059669" stroke-width="1.5" stroke-linejoin="round"/></svg>
                    Disponible
                </span>
            </div>
            <div class="challenge-body">
                <div class="challenge-eyebrow">Étape 3 &middot; Objets Cachés d'Alchimie</div>
                <h2 class="challenge-title">LE LABORATOIRE SECRET</h2>
                <p class="challenge-desc">Fouillez la verrière du laboratoire et retrouvez les 6 instruments alchimiques cachés dans le décor avant la fin du chrono.</p>
                <hr class="challenge-divider">
                <div class="challenge-stats-row">
                    <span class="challenge-xp-diff">+100 XP &middot; Moyen</span>
                    <span class="challenge-record-text">Seuil : 60/100</span>
                </div>
                <div class="challenge-action">
                    <a class="btn btn-submit" href="${ctx}/login">
                        <span class="inline-ico" aria-hidden="true"><svg viewBox="0 0 24 24" fill="currentColor"><polygon points="6,4 20,12 6,20"/></svg></span>
                        Jouer maintenant
                    </a>
                </div>
            </div>
        </article>

        <!-- Étape 4 : L'Arène chronométrée -->
        <article class="challenge-card status-AVAILABLE">
            <div class="challenge-banner">
                <img src="${ctx}/assets/images/bg_arena_challenge.jpg" alt="L'Arène chronométrée" class="challenge-banner-img">
                <div class="challenge-banner-scrim" aria-hidden="true"></div>
                <span class="challenge-zone-badge zone-ARENA" aria-hidden="true">
                    <svg viewBox="0 0 32 32" fill="none">
                        <path d="M16 3L27 7v9c0 7-5 12-11 14C10 28 5 23 5 16V7l11-4z" fill="#F59E0B" stroke="#78350F" stroke-width="1.8"/>
                        <circle cx="16" cy="15" r="4" fill="#FEF08A" stroke="#78350F" stroke-width="1"/>
                    </svg>
                </span>
                <span class="challenge-banner-status status-pill-AVAILABLE">
                    <svg viewBox="0 0 14 14" fill="none" style="width:14px;height:14px;vertical-align:text-bottom;margin-right:4px"><polygon points="3,2 12,7 3,12" fill="#10B981" stroke="#059669" stroke-width="1.5" stroke-linejoin="round"/></svg>
                    Disponible
                </span>
            </div>
            <div class="challenge-body">
                <div class="challenge-eyebrow">Étape 4 &middot; Réflexes &amp; Cibles Solaires</div>
                <h2 class="challenge-title">L'ARÈNE CHRONOMÉTRÉE</h2>
                <p class="challenge-desc">Pendant 30 secondes dans le colisée céleste, touchez les boucliers dorés et cristaux bonus tout en évitant les pièges écarlates.</p>
                <hr class="challenge-divider">
                <div class="challenge-stats-row">
                    <span class="challenge-xp-diff">+120 XP &middot; Difficile</span>
                    <span class="challenge-record-text">Seuil : 60/100</span>
                </div>
                <div class="challenge-action">
                    <a class="btn btn-submit" href="${ctx}/login">
                        <span class="inline-ico" aria-hidden="true"><svg viewBox="0 0 24 24" fill="currentColor"><polygon points="6,4 20,12 6,20"/></svg></span>
                        Jouer maintenant
                    </a>
                </div>
            </div>
        </article>
    </div>
</section>

<section class="visitor-actions-section animate-fade-in-up">
    <div class="visitor-actions-grid">
        <a href="${ctx}/feedback" class="visitor-action-card">
            <span class="visitor-action-icon">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                    <path d="M21 11.5a8.38 8.38 0 0 1-.9 3.8 8.5 8.5 0 0 1-7.6 4 7.6 4 0 0 1-3.8-6.6A8.38 8.38 0 0 1 3.8-7.6 8.5 8.5 0 0 1 4-7.6"/>
                    <path d="M12 12a4 4 0 1 0 4 4 4 4 0 0 0 4-4"/>
                </svg>
            </span>
            <h3>Feedback</h3>
            <p>Donnez votre avis sur Mystery City</p>
        </a>
        <a href="${ctx}/notifications" class="visitor-action-card">
            <span class="visitor-action-icon">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                    <path d="M18 8A6 6 0 0 0 6 2c0 7-3 9-12 9"/>
                    <path d="M13.73 21a2 2 0 0 1-3.46 0"/>
                    <path d="M12 2v2"/>
                    <path d="M12 22v-2"/>
                    <path d="M4.93 4.93l1.41 1.41"/>
                    <path d="M17.66 17.66l1.41 1.41"/>
                    <path d="M2 12h2"/>
                    <path d="M22 12h-2"/>
                    <path d="M6.34 17.66l-1.41 1.41"/>
                    <path d="M19.07 4.93l-1.41 1.41"/>
                </svg>
            </span>
            <h3>Notifications</h3>
            <p>Informations importantes sur le jeu</p>
        </a>
    </div>
</section>

<jsp:include page="/WEB-INF/views/footer.jsp"/>