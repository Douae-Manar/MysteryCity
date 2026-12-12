/* ============================================================================
 * arena.js — L'Arène chronométrée (Réflexes & cibles célestes 30 s)
 * ============================================================================
 * Mini-jeu d'action/réflexe :
 *   - Durée : 30 secondes
 *   - Bouclier doré : +7 points
 *   - Cristal d'azur : +12 points
 *   - Piège cramoisi : -10 points
 *   - Réussite : >= 60/100 (score vérifié et recalculé par ArenaService)
 * ============================================================================ */

(function () {
    'use strict';

    var DURATION = 30;

    var TARGET_ICONS = {
        shield: '<svg viewBox="0 0 32 32" fill="none"><path d="M16 3L27 7v9c0 7-5 12-11 14C10 28 5 23 5 16V7l11-4z" fill="#F59E0B" stroke="#FFFBEB" stroke-width="1.8"/><circle cx="16" cy="15" r="4" fill="#FEF08A" stroke="#78350F" stroke-width="1"/><path d="M16 8v3M16 19v3M10 15h3M19 15h3" stroke="#B45309" stroke-width="1.4"/></svg>',
        crystal: '<svg viewBox="0 0 32 32" fill="none"><polygon points="16,2 26,9 21,27 11,27 6,9" fill="#0284C7" stroke="#BAE6FD" stroke-width="1.8"/><polygon points="16,2 21,9 16,27 11,9" fill="#38BDF8" opacity="0.8"/><polygon points="16,2 26,9 21,9" fill="#E0F2FE" opacity="0.6"/><circle cx="14" cy="14" r="1.5" fill="#FFFFFF"/></svg>',
        trap: '<svg viewBox="0 0 32 32" fill="none"><circle cx="16" cy="16" r="13" fill="#991B1B" stroke="#FCA5A5" stroke-width="2"/><polygon points="16,6 18,12 24,10 20,15 26,17 20,20 23,25 17,22 16,27 15,22 9,25 12,20 6,17 12,15 8,10 14,12" fill="#EF4444"/><circle cx="16" cy="16" r="4.5" fill="#18181B" stroke="#FEF2F2" stroke-width="1.2"/><circle cx="14.8" cy="14.8" r="1.2" fill="#FFFFFF"/></svg>'
    };

    var state = {
        running: false,
        submitting: false,
        timeLeft: DURATION,
        shields: 0,
        crystals: 0,
        traps: 0,
        combo: 0,
        countdownId: null,
        spawnId: null
    };

    document.addEventListener('DOMContentLoaded', init);

    function init() {
        var startBtn = document.getElementById('arenaStartBtn');
        var restartBtn = document.getElementById('arenaRestartBtn');
        if (startBtn) startBtn.addEventListener('click', startGame);
        if (restartBtn) restartBtn.addEventListener('click', startGame);
        updateHud();
    }

    function startGame() {
        if (state.submitting) return;
        clearTimers();
        clearTargets();

        state.running = true;
        state.timeLeft = DURATION;
        state.shields = 0;
        state.crystals = 0;
        state.traps = 0;
        state.combo = 0;

        var startScreen = document.getElementById('arenaStartScreen');
        if (startScreen) {
            startScreen.hidden = true;
            startScreen.classList.add('is-hidden');
            startScreen.style.display = 'none';
        }

        var overlay = document.getElementById('arenaVictoryOverlay');
        if (overlay) {
            overlay.hidden = true;
            overlay.classList.remove('show');
        }

        if (window.MC && MC.sound) MC.sound.play('select');
        updateHud();

        spawnTarget();
        spawnTarget();
        spawnTarget();

        state.spawnId = setInterval(function () {
            if (!state.running) return;
            var stage = document.getElementById('arenaStage');
            var activeCount = stage ? stage.querySelectorAll('.arena-target').length : 0;
            if (activeCount < 5) spawnTarget();
        }, 540);

        state.countdownId = setInterval(function () {
            state.timeLeft--;
            if (state.timeLeft <= 5 && state.timeLeft > 0 && window.MC && MC.sound) {
                MC.sound.play('tick');
            }
            updateHud();
            if (state.timeLeft <= 0) {
                finishGame();
            }
        }, 1000);
    }

    function spawnTarget() {
        var stage = document.getElementById('arenaStage');
        if (!stage || !state.running) return;

        var roll = Math.random();
        var kind, pts;
        if (roll < 0.56) {
            kind = 'shield';
            pts  = '+7';
        } else if (roll < 0.80) {
            kind = 'crystal';
            pts  = '+12';
        } else {
            kind = 'trap';
            pts  = '-10';
        }

        var x = 10 + Math.random() * 80;
        var y = 14 + Math.random() * 72;

        var btn = document.createElement('button');
        btn.type = 'button';
        btn.className = 'arena-target type-' + kind;
        btn.style.left = x + '%';
        btn.style.top  = y + '%';
        btn.innerHTML =
            '<span class="arena-target-svg" aria-hidden="true">' + TARGET_ICONS[kind] + '</span>' +
            '<span class="arena-target-pts">' + pts + '</span>';
        btn.setAttribute('aria-label', kind + ' ' + pts);

        var ttl = kind === 'crystal' ? 1500 : 1950;
        var removeTimer = setTimeout(function () {
            if (btn.parentNode) btn.parentNode.removeChild(btn);
        }, ttl);

        btn.addEventListener('click', function () {
            if (!state.running) return;
            clearTimeout(removeTimer);
            if (btn.parentNode) btn.parentNode.removeChild(btn);

            if (kind === 'shield') {
                state.shields++;
                state.combo++;
                if (window.MC && MC.sound) MC.sound.play('select');
                showPop(stage, x, y, pts, true);
            } else if (kind === 'crystal') {
                state.crystals++;
                state.combo++;
                if (window.MC && MC.sound) MC.sound.play('correct');
                showPop(stage, x, y, pts, true);
            } else {
                state.traps++;
                state.combo = 0;
                if (window.MC && MC.sound) MC.sound.play('wrong');
                showPop(stage, x, y, pts, false);
            }

            updateHud();
            spawnTarget();
        });

        stage.appendChild(btn);
    }

    function showPop(stage, x, y, label, positive) {
        var pop = document.createElement('div');
        pop.className = 'arena-hit-pop ' + (positive ? 'pos' : 'neg');
        pop.textContent = label;
        pop.style.left = x + '%';
        pop.style.top  = y + '%';
        stage.appendChild(pop);
        setTimeout(function () {
            if (pop.parentNode) pop.parentNode.removeChild(pop);
        }, 680);
    }

    function currentScore() {
        var raw = state.shields * 7 + state.crystals * 12 - state.traps * 10;
        return Math.max(0, Math.min(100, raw));
    }

    function formatTime(sec) {
        var s = Math.max(0, sec);
        return '00:' + (s < 10 ? '0' + s : String(s));
    }

    function updateHud() {
        var tEl = document.getElementById('arenaTimer');
        var tCard = document.getElementById('arenaTimerStat');
        var sEl = document.getElementById('arenaScore');
        var hEl = document.getElementById('arenaHits');
        var cEl = document.getElementById('arenaCombo');

        if (tEl) tEl.textContent = formatTime(state.timeLeft);
        if (tCard) tCard.classList.toggle('danger', state.running && state.timeLeft <= 5);
        if (sEl) sEl.textContent = currentScore() + '/100';
        if (hEl) hEl.textContent = (state.shields + state.crystals);
        if (cEl) cEl.textContent = '\u00D7' + Math.max(1, state.combo);
    }

    function finishGame() {
        if (!state.running || state.submitting) return;
        state.running = false;
        state.submitting = true;
        clearTimers();
        clearTargets();

        var score = currentScore();
        var vScore   = document.getElementById('arenaVScore');
        var vShields = document.getElementById('arenaVShields');
        var vCryst   = document.getElementById('arenaVCrystals');
        if (vScore)   vScore.textContent   = score + '/100';
        if (vShields) vShields.textContent = state.shields;
        if (vCryst)   vCryst.textContent   = state.crystals;

        var overlay = document.getElementById('arenaVictoryOverlay');
        if (overlay) {
            overlay.hidden = false;
            requestAnimationFrame(function () { overlay.classList.add('show'); });
        }

        if (score >= 60) {
            if (window.MC && MC.sound) MC.sound.play('victory');
            if (window.MC && MC.confetti) {
                MC.confetti.rain(2400);
                setTimeout(function () { MC.confetti.burst(); }, 200);
            }
        } else {
            if (window.MC && MC.sound) MC.sound.play('timeout');
        }

        submitToServer();
    }

    function submitToServer() {
        var wrap = document.getElementById('arenaWrap');
        var submitUrl = wrap.getAttribute('data-submit-url');
        var resultUrl = wrap.getAttribute('data-result-url');

        var body = new URLSearchParams();
        body.append('shields', String(state.shields));
        body.append('crystals', String(state.crystals));
        body.append('traps', String(state.traps));
        body.append('time', String(DURATION));

        fetch(submitUrl, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8',
                'Accept': 'application/json'
            },
            body: body.toString()
        })
        .then(function (r) {
            return r.json().then(function (data) {
                return { ok: r.ok, data: data };
            });
        })
        .then(function (res) {
            if (res.ok && res.data && Number(res.data.id) > 0) {
                setTimeout(function () {
                    window.location.href = resultUrl + '?id=' + encodeURIComponent(res.data.id);
                }, 1700);
            } else {
                state.submitting = false;
                var status = document.getElementById('arenaVictoryStatus');
                if (status) {
                    status.textContent = (res.data && res.data.message) ? res.data.message : 'Erreur de validation serveur';
                    status.style.color = 'var(--accent-red)';
                }
            }
        })
        .catch(function () {
            state.submitting = false;
            var status = document.getElementById('arenaVictoryStatus');
            if (status) {
                status.textContent = 'Erreur réseau lors de l\'enregistrement';
                status.style.color = 'var(--accent-red)';
            }
            if (window.MC && MC.toast) MC.toast.error('Erreur réseau lors de l\'enregistrement', 3000);
        });
    }

    function clearTimers() {
        if (state.countdownId) { clearInterval(state.countdownId); state.countdownId = null; }
        if (state.spawnId)     { clearInterval(state.spawnId); state.spawnId = null; }
    }

    function clearTargets() {
        var stage = document.getElementById('arenaStage');
        if (!stage) return;
        Array.prototype.slice.call(stage.querySelectorAll('.arena-target')).forEach(function (el) {
            el.parentNode.removeChild(el);
        });
    }
})();
