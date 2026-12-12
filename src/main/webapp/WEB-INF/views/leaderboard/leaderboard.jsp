<%--
    ============================================================================
    leaderboard.jsp — Classement des joueurs (BF14, SC13).
    ============================================================================
--%>
<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" language="java" %>
<%@ taglib prefix="c"  uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="stageMax" value="${not empty totalChallenges ? totalChallenges : 4}"/>
<jsp:include page="/WEB-INF/views/header.jsp">
    <jsp:param name="pageTitle" value="Classement"/>
    <jsp:param name="extraCss"  value="leaderboard.css"/>
    <jsp:param name="bodyTheme" value="theme-city"/>
</jsp:include>

<section class="page-header animate-fade-in-up">
    <h1>
        <span class="inline-ico" aria-hidden="true">
            <img src="${ctx}/assets/images/champions-trophy.png" alt="Classement" class="header-icon-img">
        </span>
        CLASSEMENT MONDIAL
    </h1>
    <p>Les meilleurs explorateurs de Mystery City</p>
</section>

<section class="leaderboard-wrapper animate-fade-in-up">
    <c:choose>
        <c:when test="${empty entries}">
            <div class="empty-state">
                <p>Aucun joueur classé pour le moment. Soyez le premier à marquer des points !</p>
            </div>
        </c:when>

        <c:otherwise>
            <div class="podium">
                <c:forEach var="entry" items="${entries}" end="2">
                    <c:set var="podiumClass" value="podium-${entry.rank}"/>
                    <c:if test="${entry.userId == user.id}"><c:set var="podiumClass" value="${podiumClass} is-me"/></c:if>

                    <div class="podium-card ${podiumClass}">
                        <div class="podium-avatar">
                            <c:choose>
                                <c:when test="${entry.rank == 1}">
                                    <img src="${ctx}/assets/images/npc_library_scholar.jpg" alt="${entry.username}" class="podium-avatar-img">
                                </c:when>
                                <c:when test="${entry.rank == 2}">
                                    <img src="${ctx}/assets/images/npc_lab_alchemist.jpg" alt="${entry.username}" class="podium-avatar-img">
                                </c:when>
                                <c:otherwise>
                                    <img src="${ctx}/assets/images/trophy_victory.jpg" alt="${entry.username}" class="podium-avatar-img">
                                </c:otherwise>
                            </c:choose>
                            <div class="podium-medal" aria-label="Rang ${entry.rank}">
                                <c:choose>
                                    <c:when test="${entry.rank == 1}">1</c:when>
                                    <c:when test="${entry.rank == 2}">2</c:when>
                                    <c:otherwise>3</c:otherwise>
                                </c:choose>
                            </div>
                        </div>
                        <div class="podium-username">${entry.username}</div>
                        <c:if test="${entry.userId == user.id}">
                            <span class="podium-me-badge">VOUS</span>
                        </c:if>
                        <div class="podium-xp">${entry.totalXp} XP</div>
                        <div class="podium-level">Niveau ${entry.level}</div>
                        <div class="podium-stages">${entry.completedStages}/${stageMax} étape(s)</div>
                    </div>
                </c:forEach>
            </div>

            <div class="leaderboard-table-wrap">
                <table class="leaderboard-table">
                    <thead>
                        <tr>
                            <th class="col-rank">Rang</th>
                            <th class="col-player">Joueur</th>
                            <th class="col-level">Niveau</th>
                            <th class="col-stages">Étapes</th>
                            <th class="col-xp">XP total</th>
                        </tr>
                    </thead>
                    <tbody>
                        <c:forEach var="entry" items="${entries}">
                            <c:set var="isMe" value="${entry.userId == user.id}"/>
                            <tr class="${isMe ? 'is-me' : ''}">
                                <td class="col-rank">
                                    <c:choose>
                                        <c:when test="${entry.rank == 1}">
                                            <span class="rank-medal-badge">
                                                <img src="${ctx}/assets/images/medal-gold.png" alt="#1" class="medal-icon-img">
                                                #1
                                            </span>
                                        </c:when>
                                        <c:when test="${entry.rank == 2}">
                                            <span class="rank-medal-badge">
                                                <img src="${ctx}/assets/images/medal-silver.png" alt="#2" class="medal-icon-img">
                                                #2
                                            </span>
                                        </c:when>
                                        <c:when test="${entry.rank == 3}">
                                            <span class="rank-medal-badge">
                                                <img src="${ctx}/assets/images/medal-bronze.png" alt="#3" class="medal-icon-img">
                                                #3
                                            </span>
                                        </c:when>
                                        <c:otherwise>#${entry.rank}</c:otherwise>
                                    </c:choose>
                                </td>
                                <td class="col-player">
                                    <c:choose>
                                        <c:when test="${entry.rank == 1}">
                                            <img src="${ctx}/assets/images/npc_library_scholar.jpg" alt="${entry.username}" class="player-avatar-img">
                                        </c:when>
                                        <c:when test="${entry.rank == 2}">
                                            <img src="${ctx}/assets/images/npc_lab_alchemist.jpg" alt="${entry.username}" class="player-avatar-img">
                                        </c:when>
                                        <c:when test="${entry.rank == 3}">
                                            <img src="${ctx}/assets/images/trophy_victory.jpg" alt="${entry.username}" class="player-avatar-img">
                                        </c:when>
                                        <c:otherwise>
                                            <img src="${ctx}/assets/images/city_map_board.jpg" alt="${entry.username}" class="player-avatar-img">
                                        </c:otherwise>
                                    </c:choose>
                                    <span class="player-name">${entry.username}</span>
                                    <c:if test="${isMe}">
                                        <span class="me-badge">VOUS</span>
                                    </c:if>
                                </td>
                                <td class="col-level">
                                    <span class="level-pill">${entry.level}</span>
                                </td>
                                <td class="col-stages">
                                    <span class="stages-bar">
                                        <c:forEach var="idx" begin="1" end="${stageMax}">
                                            <span class="stages-dot ${idx <= entry.completedStages ? '' : 'empty'}"></span>
                                        </c:forEach>
                                    </span>
                                    ${entry.completedStages}/${stageMax}
                                </td>
                                <td class="col-xp">
                                    <strong>${entry.totalXp}</strong> XP
                                </td>
                            </tr>
                        </c:forEach>
                    </tbody>
                </table>
            </div>

            <c:if test="${!iAmInTop}">
                <div class="my-rank-card">
                    <div>
                        <strong>Votre position :</strong> ${user.username}
                    </div>
                    <div>
                        <strong>${user.totalXp} XP</strong> &middot; Niveau ${user.level}
                    </div>
                </div>
            </c:if>
        </c:otherwise>
    </c:choose>

    <div class="leaderboard-actions">
        <a href="${ctx}/home" class="btn btn-cancel">&larr; Retour au tableau de bord</a>
        <a href="${ctx}/challenges" class="btn btn-play">
            <span class="inline-ico" aria-hidden="true">
                <svg viewBox="0 0 24 24" fill="currentColor"><polygon points="6,4 20,12 6,20"/></svg>
            </span>
            Jouer pour progresser
        </a>
    </div>
</section>

<jsp:include page="/WEB-INF/views/footer.jsp"/>
