/* ============================================================================
 * logic.js — Le Laboratoire secret : Jeu d'objets cachés d'alchimie (BF08)
 * ============================================================================
 * Le joueur explore la scène lumineuse du laboratoire pour retrouver 6 artefacts
 * alchimiques dissimulés.
 *
 * Règles :
 *   - 6 artefacts à cliquer sur la scène
 *   - 2 indices maximum (cercle sonar doré autour d'un objet restant)
 *   - Clic dans le vide = erreur comptabilisée + onde visuelle
 *   - Score calculé autoritairement côté serveur (LogicService.evaluateHiddenObjects)
 *   - Redirection vers /result?id=<idAttempt>
 * ============================================================================ */

(function () {
    'use strict';

    var ARTIFACTS = [
        {
            id: 'grimoire',
            label: 'Grimoire d\'Hermès',
            x: 18,
            y: 66,
            svg: '<svg viewBox="0 0 48 48" fill="none">' +
                 '<rect x="9" y="6" width="30" height="36" rx="3" fill="#78350F" stroke="#451A03" stroke-width="2"/>' +
                 '<rect x="12" y="8" width="24" height="32" rx="1.5" fill="none" stroke="#FDE68A" stroke-width="1.2"/>' +
                 '<polygon points="24,14 27,21 34,21 28,25 30,32 24,28 18,32 20,25 14,21 21,21" fill="#F59E0B" stroke="#78350F" stroke-width="1"/>' +
                 '<circle cx="24" cy="24" r="2" fill="#EF4444"/>' +
                 '</svg>'
        },
        {
            id: 'phial',
            label: 'Fiole d\'Émeraude',
            x: 41,
            y: 52,
            svg: '<svg viewBox="0 0 48 48" fill="none">' +
                 '<rect x="21" y="5" width="6" height="4" rx="1.5" fill="#FDE68A" stroke="#78350F" stroke-width="1"/>' +
                 '<path d="M21 9v6l-9 17a4 4 0 0 0 3.5 6h17a4 4 0 0 0 3.5-6l-9-17V9" fill="#064E3B" opacity="0.35" stroke="#A7F3D0" stroke-width="1.6"/>' +
                 '<path d="M14 28l4-7h12l4 7a4 4 0 0 1-3.5 6h-13a4 4 0 0 1-3.5-6z" fill="#10B981"/>' +
                 '<circle cx="21" cy="26" r="1.5" fill="#FFF"/>' +
                 '<circle cx="27" cy="24" r="1" fill="#FFF"/>' +
                 '</svg>'
        },
        {
            id: 'hourglass',
            label: 'Sablier des Éons',
            x: 64,
            y: 35,
            svg: '<svg viewBox="0 0 48 48" fill="none">' +
                 '<rect x="12" y="6" width="24" height="4" rx="2" fill="#F59E0B" stroke="#78350F" stroke-width="1.5"/>' +
                 '<rect x="12" y="38" width="24" height="4" rx="2" fill="#F59E0B" stroke="#78350F" stroke-width="1.5"/>' +
                 '<path d="M16 10c0 8 7 11 7 14s-7 6-7 14h16c0-8-7-11-7-14s7-6 7-14H16z" fill="#FEF3C7" opacity="0.4" stroke="#B45309" stroke-width="1.8"/>' +
                 '<polygon points="24,24 19,37 29,37" fill="#F59E0B"/>' +
                 '<circle cx="24" cy="20" r="1.5" fill="#FDE68A"/>' +
                 '</svg>'
        },
        {
            id: 'compass',
            label: 'Astrolabe Céleste',
            x: 82,
            y: 68,
            svg: '<svg viewBox="0 0 48 48" fill="none">' +
                 '<circle cx="24" cy="24" r="18" fill="#1E293B" stroke="#F59E0B" stroke-width="2.5"/>' +
                 '<circle cx="24" cy="24" r="13" fill="none" stroke="#FDE68A" stroke-width="1" stroke-dasharray="2 2"/>' +
                 '<polygon points="24,9 28,24 24,20 20,24" fill="#EF4444" stroke="#991B1B" stroke-width="0.8"/>' +
                 '<polygon points="24,39 28,24 24,28 20,24" fill="#0284C7" stroke="#075985" stroke-width="0.8"/>' +
                 '<circle cx="24" cy="24" r="3" fill="#FDE68A" stroke="#78350F" stroke-width="1"/>' +
                 '</svg>'
        },
        {
            id: 'key',
            label: 'Clé Runique',
            x: 29,
            y: 25,
            svg: '<svg viewBox="0 0 48 48" fill="none">' +
                 '<circle cx="16" cy="24" r="9" fill="none" stroke="#F59E0B" stroke-width="2.8"/>' +
                 '<circle cx="16" cy="24" r="4" fill="#38BDF8" stroke="#0284C7" stroke-width="1.2"/>' +
                 '<path d="M25 24h15v7M34 24v5" stroke="#F59E0B" stroke-width="3" stroke-linecap="round"/>' +
                 '<circle cx="16" cy="24" r="1.5" fill="#FFFFFF"/>' +
                 '</svg>'
        },
        {
            id: 'lens',
            label: 'Lentille d\'Aura',
            x: 74,
            y: 20,
            svg: '<svg viewBox="0 0 48 48" fill="none">' +
                 '<circle cx="20" cy="20" r="12" fill="#E0F2FE" opacity="0.6" stroke="#D97706" stroke-width="2.8"/>' +
                 '<circle cx="20" cy="20" r="9" fill="none" stroke="#BAE6FD" stroke-width="1.2"/>' +
                 '<path d="M29 29l11 11" stroke="#78350F" stroke-width="4.5" stroke-linecap="round"/>' +
                 '<line x1="32" y1="32" x2="38" y2="38" stroke="#FDE68A" stroke-width="2"/>' +
                 '<circle cx="16" cy="16" r="2" fill="#FFFFFF"/>' +
                 '</svg>'
        }
    ];

    var HINT_MAX = 2;

    var state = {
        foundIds: [],
        wrongClicks: 0,
        hintsLeft: HINT_MAX,
        startTime: Date.now(),
        timerId: null,
        finished: false
    };

    document.addEventListener('DOMContentLoaded', init);

    function init() {
        var wrap = document.getElementById('labGameWrap');
        if (!wrap) return;

        renderChecklist();
        renderHotspots();
        bindEvents();
        startTimer();
    }

    function renderChecklist() {
        var list = document.getElementById('labItemsList');
        if (!list) return;
        list.innerHTML = '';

        ARTIFACTS.forEach(function (item) {
            var li = document.createElement('li');
            li.className = 'lab-item-chip';
            li.id = 'chip_' + item.id;
            li.innerHTML =
                '<span class="lab-item-icon">' + item.svg + '</span>' +
                '<span>' + item.label + '</span>';
            list.appendChild(li);
        });
    }

    function renderHotspots() {
        var scene = document.getElementById('labScene');
        if (!scene) return;
        scene.innerHTML = '';

        ARTIFACTS.forEach(function (item) {
            var btn = document.createElement('button');
            btn.type = 'button';
            btn.className = 'lab-hotspot';
            btn.id = 'spot_' + item.id;
            btn.style.left = item.x + '%';
            btn.style.top  = item.y + '%';
            btn.setAttribute('aria-label', 'Artefact : ' + item.label);
            btn.innerHTML = item.svg;

            btn.addEventListener('click', function (e) {
                e.stopPropagation();
                onArtifactFound(item, btn);
            });

            scene.appendChild(btn);
        });
    }

    function bindEvents() {
        var scene = document.getElementById('labScene');
        if (scene) {
            scene.addEventListener('click', function (e) {
                if (state.finished) return;
                onMissClick(e, scene);
            });
        }

        var hintBtn = document.getElementById('labHintBtn');
        if (hintBtn) hintBtn.addEventListener('click', useHint);

        var restartBtn = document.getElementById('labRestartBtn');
        if (restartBtn) restartBtn.addEventListener('click', resetGame);
    }

    function onArtifactFound(item, btn) {
        if (state.finished) return;
        if (state.foundIds.indexOf(item.id) !== -1) return;

        state.foundIds.push(item.id);
        btn.classList.remove('hint-pulse');
        btn.classList.add('found');

        var chip = document.getElementById('chip_' + item.id);
        if (chip) chip.classList.add('is-found');

        spawnFoundPop(item);
        MC.sound.play('correct');
        updateHud();

        if (state.foundIds.length === ARTIFACTS.length) {
            setTimeout(finishGame, 500);
        }
    }

    function onMissClick(e, scene) {
        state.wrongClicks++;
        MC.sound.play('wrong');
        updateHud();

        var rect = scene.getBoundingClientRect();
        var ping = document.createElement('div');
        ping.className = 'lab-miss-ping';
        ping.style.left = (e.clientX - rect.left) + 'px';
        ping.style.top  = (e.clientY - rect.top) + 'px';
        scene.appendChild(ping);
        setTimeout(function () {
            if (ping.parentNode) ping.parentNode.removeChild(ping);
        }, 520);
    }

    function spawnFoundPop(item) {
        var scene = document.getElementById('labScene');
        if (!scene) return;
        var pop = document.createElement('div');
        pop.className = 'lab-found-pop';
        pop.textContent = '✓ ' + item.label;
        pop.style.left = item.x + '%';
        pop.style.top  = item.y + '%';
        scene.appendChild(pop);
        setTimeout(function () {
            if (pop.parentNode) pop.parentNode.removeChild(pop);
        }, 950);
    }

    function useHint() {
        if (state.finished || state.hintsLeft <= 0) {
            MC.toast.info('Plus aucun indice disponible !', 1800);
            return;
        }
        var remaining = ARTIFACTS.filter(function (a) {
            return state.foundIds.indexOf(a.id) === -1;
        });
        if (!remaining.length) return;

        var target = remaining[Math.floor(Math.random() * remaining.length)];
        var spot = document.getElementById('spot_' + target.id);
        if (spot) {
            spot.classList.add('hint-pulse');
            setTimeout(function () { spot.classList.remove('hint-pulse'); }, 2200);
        }

        state.hintsLeft--;
        MC.sound.play('select');
        updateHud();
        MC.toast.info('Indice : cherchez « ' + target.label + ' » !', 2200);
    }

    function startTimer() {
        if (state.timerId) clearInterval(state.timerId);
        state.startTime = Date.now();
        state.timerId = setInterval(updateHud, 250);
    }

    function resetGame() {
        state.foundIds = [];
        state.wrongClicks = 0;
        state.hintsLeft = HINT_MAX;
        state.finished = false;

        MC.sound.play('flip');
        renderChecklist();
        renderHotspots();
        startTimer();
        updateHud();
    }

    function getElapsedSeconds() {
        return Math.max(1, Math.floor((Date.now() - state.startTime) / 1000));
    }

    function estimateScore(found, wrong, sec) {
        var obj = found * 12;
        var acc = found === 0 ? 0 : Math.max(0, 14 - wrong * 2);
        var timeBonus = 0;
        if (found === 6) {
            if (sec <= 30) timeBonus = 14;
            else if (sec < 120) timeBonus = Math.round(14 * (120 - sec) / 90);
        }
        return Math.min(100, obj + acc + timeBonus);
    }

    function updateHud() {
        var sec = getElapsedSeconds();
        var foundEl  = document.getElementById('labFoundCount');
        var errEl    = document.getElementById('labErrorsCount');
        var timeEl   = document.getElementById('labTimer');
        var scoreEl  = document.getElementById('labScoreEst');
        var hintEl   = document.getElementById('labHintCount');
        var hintBtn  = document.getElementById('labHintBtn');

        if (foundEl) foundEl.textContent = state.foundIds.length + '/6';
        if (errEl)   errEl.textContent   = state.wrongClicks;
        if (timeEl)  timeEl.textContent  = sec + 's';
        if (scoreEl) scoreEl.textContent = estimateScore(state.foundIds.length, state.wrongClicks, sec);
        if (hintEl)  hintEl.textContent  = state.hintsLeft;
        if (hintBtn) hintBtn.disabled    = state.hintsLeft <= 0 || state.finished;
    }

    function finishGame() {
        if (state.finished) return;
        state.finished = true;
        clearInterval(state.timerId);

        var sec = Math.max(3, getElapsedSeconds());
        var est = estimateScore(state.foundIds.length, state.wrongClicks, sec);

        var vFound = document.getElementById('labVFound');
        var vTime  = document.getElementById('labVTime');
        var vScore = document.getElementById('labVScore');
        if (vFound) vFound.textContent = state.foundIds.length + '/6';
        if (vTime)  vTime.textContent  = sec + 's';
        if (vScore) vScore.textContent = est + '/100';

        var overlay = document.getElementById('labVictoryOverlay');
        if (overlay) {
            overlay.hidden = false;
            requestAnimationFrame(function () { overlay.classList.add('show'); });
        }

        MC.sound.play('victory');
        MC.confetti.rain(2500);
        setTimeout(function () { MC.confetti.burst(); }, 200);

        submitToServer(sec);
    }

    function submitToServer(sec) {
        var wrap = document.getElementById('labGameWrap');
        var submitUrl = wrap.getAttribute('data-submit-url');
        var resultUrl = wrap.getAttribute('data-result-url');

        var body = new URLSearchParams();
        body.append('mode', 'hidden');
        body.append('responseType', 'json');
        body.append('found', String(state.foundIds.length));
        body.append('errors', String(state.wrongClicks));
        body.append('time', String(sec));

        fetch(submitUrl, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8',
                'Accept': 'application/json'
            },
            body: body.toString()
        })
        .then(function (r) { return r.json(); })
        .then(function (data) {
            if (data && data.id) {
                setTimeout(function () {
                    window.location.href = resultUrl + '?id=' + data.id;
                }, 1900);
            } else {
                fallbackSubmit(submitUrl, sec);
            }
        })
        .catch(function () {
            fallbackSubmit(submitUrl, sec);
        });
    }

    function fallbackSubmit(submitUrl, sec) {
        var form = document.createElement('form');
        form.method = 'POST';
        form.action = submitUrl;
        [
            ['mode', 'hidden'],
            ['found', state.foundIds.length],
            ['errors', state.wrongClicks],
            ['time', sec]
        ].forEach(function (pair) {
            var i = document.createElement('input');
            i.type = 'hidden';
            i.name = pair[0];
            i.value = pair[1];
            form.appendChild(i);
        });
        document.body.appendChild(form);
        form.submit();
    }
})();
