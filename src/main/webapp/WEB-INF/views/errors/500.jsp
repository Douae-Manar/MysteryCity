<%--
    ============================================================================
    500.jsp — Page d'erreur 500 (Erreur interne du serveur).
    ============================================================================
--%>
<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" language="java" %>
<!DOCTYPE html>
<html lang="fr">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>500 &mdash; Erreur serveur &middot; Mystery City</title>
    <link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Cinzel:wght@600;700;800&family=Plus+Jakarta+Sans:wght@400;600;700;800&display=swap">
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/global.css">
</head>
<body class="theme-city">
<main class="container main-content">
    <div class="error-page animate-fade-in-up">
        <h1>500</h1>
        <h2>Une erreur est survenue</h2>
        <p>Quelque chose s'est mal passé côté serveur. Réessayez dans un instant.</p>
        <a href="${pageContext.request.contextPath}/home" class="btn btn-submit">
            <span class="inline-ico" aria-hidden="true">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><path d="M3 10.5L12 3l9 7.5"/><path d="M5 10v10h14V10"/></svg>
            </span>
            Retour à l'accueil
        </a>
    </div>
</main>
</body>
</html>
