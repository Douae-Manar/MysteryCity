<%--
    ============================================================================
    header.jsp — En-tête commun lumineux (Play Store HUD)
    ============================================================================
--%>
<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="resolvedTitle" value="${not empty param.pageTitle ? param.pageTitle : (not empty pageTitle ? pageTitle : 'Aventure')}"/>
<c:set var="resolvedCss"   value="${not empty param.extraCss ? param.extraCss : extraCss}"/>
<c:set var="resolvedJs"    value="${not empty param.extraJs ? param.extraJs : extraJs}"/>
<c:set var="resolvedTheme" value="${not empty param.bodyTheme ? param.bodyTheme : (not empty bodyTheme ? bodyTheme : 'theme-city')}"/>
<c:set var="activeUser"    value="${not empty user ? user : sessionScope.loggedUser}"/>
<!DOCTYPE html>
<html lang="fr">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <meta name="theme-color" content="#FFFCF5">
    <meta name="description" content="Mystery City — Plateforme interactive de mini-jeux Jakarta EE">
    <title>Mystery City &mdash; ${resolvedTitle}</title>
    <link rel="preconnect" href="https://fonts.googleapis.com">
    <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
    <link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Cinzel:wght@600;700;800&family=JetBrains+Mono:wght@500;700;800&family=Plus+Jakarta+Sans:wght@400;500;600;700;800&display=swap">
    <link rel="stylesheet" href="${ctx}/assets/css/global.css">
    <c:if test="${not empty resolvedCss}">
        <link rel="stylesheet" href="${ctx}/assets/css/${resolvedCss}">
    </c:if>
    <script src="${ctx}/assets/js/app.js"></script>
    <c:if test="${not empty resolvedJs}">
        <script src="${ctx}/assets/js/${resolvedJs}" defer></script>
    </c:if>
    <script>
        function changeLanguage(lang) {
            // Stocker la préférence de langue en session via AJAX
            fetch('${ctx}/setLanguage?lang=' + lang, {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/x-www-form-urlencoded',
                }
            }).then(() => {
                // Recharger la page pour appliquer la langue
                location.reload();
            });
        }
    </script>
</head>
<body class="${resolvedTheme}" data-ctx="${ctx}">
<header class="site-header">
    <div class="container header-inner">
        <a href="${ctx}/${not empty activeUser ? 'home' : ''}" class="brand" aria-label="Mystery City — Accueil">
            <span class="brand-mark" aria-hidden="true">
                <img src="${ctx}/assets/images/logo-citadel.png" alt="Mystery City" class="brand-logo-img">
            </span>
            <span class="brand-text-wrap">
                <span class="brand-text">Mystery City</span>
                <span class="brand-sub">Cité des Énigmes</span>
            </span>
        </a>

        <nav class="main-nav" aria-label="Navigation principale">
            <c:choose>
                <c:when test="${not empty activeUser}">
                    <a href="${ctx}/home">Accueil</a>
                    <a href="${ctx}/challenges">Défis</a>
                    <a href="${ctx}/games">Mini-Jeux</a>
                    <a href="${ctx}/leaderboard">Classement</a>
                    <a href="${ctx}/profile">Profil</a>
                    <c:if test="${activeUser.admin}">
                        <a href="${ctx}/admin" class="nav-admin">Admin</a>
                    </c:if>
                    <a href="${ctx}/logout" class="nav-logout">Déconnexion</a>
                </c:when>
                <c:otherwise>
                    <a href="${ctx}/">Accueil</a>
                    <a href="${ctx}/games">Mini-Jeux</a>
                    <a href="${ctx}/login">Connexion</a>
                    <a href="${ctx}/register" class="nav-admin">Inscription</a>
                </c:otherwise>
            </c:choose>
        </nav>

        <div class="hud-player-strip">
            <c:if test="${not empty activeUser}">
                <span class="hud-chip" title="Niveau actuel">
                    <img src="${ctx}/assets/images/level-star.png" alt="Niveau" class="hud-icon-img">
                    Niv. ${activeUser.level}
                </span>
                <span class="hud-chip" title="Points d'expérience">
                    <img src="${ctx}/assets/images/xp-crystal.png" alt="XP" class="hud-icon-img">
                    ${activeUser.totalXp} XP
                </span>
            </c:if>
            <div class="language-selector">
                <select id="languageSelect" class="language-select" onchange="changeLanguage(this.value)">
                    <option value="fr" ${empty sessionScope.userLanguage or sessionScope.userLanguage eq 'fr' ? 'selected' : ''}>FR</option>
                    <option value="en" ${sessionScope.userLanguage eq 'en' ? 'selected' : ''}>EN</option>
                </select>
            </div>
            <button type="button" id="soundToggleBtn" class="sound-toggle-btn" aria-label="Effets sonores"></button>
        </div>
    </div>
</header>
<main class="container main-content">
