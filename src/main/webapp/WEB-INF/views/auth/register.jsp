<%--
    ============================================================================
    register.jsp — Formulaire d'inscription (BF01).
    ============================================================================
--%>
<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<jsp:include page="/WEB-INF/views/header.jsp">
    <jsp:param name="pageTitle" value="Inscription"/>
    <jsp:param name="extraCss"  value="auth.css"/>
    <jsp:param name="bodyTheme" value="theme-city"/>
</jsp:include>

<section class="auth-page">
    <div class="auth-card auth-card-wide">
        <div class="auth-brand">
            <span class="auth-mark" aria-hidden="true">
                <svg viewBox="0 0 48 48" fill="none">
                    <defs>
                        <linearGradient id="mcRegCrestRim" x1="24" y1="2" x2="24" y2="46" gradientUnits="userSpaceOnUse">
                            <stop offset="0%" stop-color="#FFE58F"/>
                            <stop offset="50%" stop-color="#F59E0B"/>
                            <stop offset="100%" stop-color="#B45309"/>
                        </linearGradient>
                        <linearGradient id="mcRegCrestSky" x1="24" y1="6" x2="24" y2="38" gradientUnits="userSpaceOnUse">
                            <stop offset="0%" stop-color="#38BDF8"/>
                            <stop offset="65%" stop-color="#2563EB"/>
                            <stop offset="100%" stop-color="#1E3A8A"/>
                        </linearGradient>
                    </defs>
                    <path d="M24 3L41 9.5V22.5C41 33.4 33.6 41.8 24 45C14.4 41.8 7 33.4 7 22.5V9.5L24 3Z"
                          fill="url(#mcRegCrestRim)" stroke="#78350F" stroke-width="2" stroke-linejoin="round"/>
                    <path d="M24 6.8L37.5 12V22.5C37.5 31.3 31.6 38.2 24 41C16.4 38.2 10.5 31.3 10.5 22.5V12L24 6.8Z"
                          fill="url(#mcRegCrestSky)"/>
                    <path d="M13 33.5C16.5 36.2 20 38 24 39.2C28 38 31.5 36.2 35 33.5V27H13V33.5Z" fill="#10B981" opacity="0.9"/>
                    <path d="M16.5 32V21L20 18.5L24 14L28 18.5L31.5 21V32H16.5Z" fill="#FFFBEB" stroke="#78350F" stroke-width="1.4" stroke-linejoin="round"/>
                    <polygon points="24,9.5 28.2,14.5 19.8,14.5" fill="#FBBF24" stroke="#78350F" stroke-width="1.3" stroke-linejoin="round"/>
                    <path d="M21.5 32V26.5C21.5 25.1 22.6 24 24 24C25.4 24 26.5 25.1 26.5 26.5V32H21.5Z" fill="#D97706"/>
                    <polygon points="24,18.2 25.1,20.5 27.6,20.8 25.7,22.5 26.2,25 24,23.8 21.8,25 22.3,22.5 20.4,20.8 22.9,20.5" fill="#F59E0B"/>
                </svg>
            </span>
            <h1>Rejoindre Mystery City</h1>
            <p class="auth-tagline">Créez votre compte et lancez l'aventure</p>
        </div>

        <c:if test="${not empty errorMessage}">
            <div class="alert alert-error" role="alert">${errorMessage}</div>
        </c:if>

        <form action="${ctx}/register" method="post" class="auth-form" novalidate>
            <div class="form-field">
                <label for="username">Pseudo</label>
                <input type="text" id="username" name="username"
                       value="${lastUsername}" placeholder="explorateur"
                       pattern="[A-Za-z0-9_-]{3,30}"
                       title="3 à 30 caractères : lettres, chiffres, _ ou -"
                       autocomplete="username" required>
                <span class="field-hint">3 à 30 caractères : lettres, chiffres, _ ou -</span>
            </div>

            <div class="form-field">
                <label for="email">Adresse email</label>
                <input type="email" id="email" name="email"
                       value="${lastEmail}" placeholder="vous@exemple.com"
                       autocomplete="email" required>
            </div>

            <div class="form-field">
                <label for="password">Mot de passe</label>
                <div class="password-wrap">
                    <input type="password" id="password" name="password"
                           placeholder="Au moins 6 caractères"
                           autocomplete="new-password" required minlength="6">
                    <button type="button" class="password-toggle"
                            onclick="MC.togglePassword('password', this)" aria-label="Afficher le mot de passe">
                        <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                            <path d="M1 12s4-7 11-7 11 7 11 7-4 7-11 7-11-7-11-7z"/><circle cx="12" cy="12" r="3"/>
                        </svg>
                    </button>
                </div>
                <div class="password-strength" id="passwordStrength" aria-live="polite"></div>
            </div>

            <div class="form-field">
                <label for="confirm">Confirmer le mot de passe</label>
                <div class="password-wrap">
                    <input type="password" id="confirm" name="confirm"
                           placeholder="Saisissez à nouveau"
                           autocomplete="new-password" required>
                    <button type="button" class="password-toggle"
                            onclick="MC.togglePassword('confirm', this)" aria-label="Afficher le mot de passe">
                        <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                            <path d="M1 12s4-7 11-7 11 7 11 7-4 7-11 7-11-7-11-7z"/><circle cx="12" cy="12" r="3"/>
                        </svg>
                    </button>
                </div>
            </div>

            <button type="submit" class="btn btn-submit btn-block">
                Créer mon compte &rarr;
            </button>
        </form>

        <div class="auth-divider"><span>ou</span></div>

        <a href="${ctx}/login/google" class="btn btn-google btn-block">
            <svg viewBox="0 0 24 24" width="18" height="18" aria-hidden="true">
                <path fill="#4285F4" d="M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92a5.06 5.06 0 0 1-2.2 3.32v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.1z"/>
                <path fill="#34A853" d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z"/>
                <path fill="#FBBC05" d="M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.07H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.93l2.85-2.22.81-.62z"/>
                <path fill="#EA4335" d="M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.07l3.66 2.84c.87-2.6 3.3-4.53 6.16-4.53z"/>
            </svg>
            Continuer avec Google
        </a>

        <a href="${ctx}/login/facebook" class="btn btn-facebook btn-block">
            <svg viewBox="0 0 24 24" width="18" height="18" aria-hidden="true">
                <path fill="#1877F2" d="M24 12.07C24 5.4 18.63 0 12 0S0 5.4 0 12.07C0 18.1 4.39 23.09 10.13 24v-8.44H7.08v-3.49h3.05V9.41c0-3.02 1.79-4.7 4.53-4.7 1.31 0 2.68.24 2.68.24v2.97h-1.51c-1.49 0-1.96.93-1.96 1.89v2.26h3.33l-.53 3.49h-2.8V24C19.61 23.09 24 18.1 24 12.07z"/>
            </svg>
            Continuer avec Facebook
        </a>

        <div class="auth-footer">
            <p>Déjà inscrit ? <a href="${ctx}/login">Se connecter</a></p>
        </div>
    </div>
</section>

<script>
    document.addEventListener('DOMContentLoaded', function () {
        if (window.MC && MC.passwordStrength) {
            MC.passwordStrength('password', 'passwordStrength');
        }
    });
</script>

<jsp:include page="/WEB-INF/views/footer.jsp"/>
