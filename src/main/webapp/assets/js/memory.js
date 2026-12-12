/* ============================================================================
 * memory.js — Memory de la Forêt mystérieuse (BF07)
 * ============================================================================
 * Flip 3D CSS, 6 paires d'emblèmes vectoriels SVG, système de combo,
 * bouton Indice (3 max) et validation serveur (MemoryService).
 * ============================================================================ */

(function () {
    'use strict';

    var COMPASS_BACK_SVG =
        '<svg viewBox="0 0 54 54" fill="none" aria-hidden="true">' +
            '<defs>' +
                '<linearGradient id="backGoldRim" x1="27" y1="2" x2="27" y2="52" gradientUnits="userSpaceOnUse">' +
                    '<stop offset="0%" stop-color="#FFFBEB"/>' +
                    '<stop offset="40%" stop-color="#F59E0B"/>' +
                    '<stop offset="100%" stop-color="#78350F"/>' +
                '</linearGradient>' +
                '<radialGradient id="backEmeraldCenter" cx="27" cy="27" r="22" gradientUnits="userSpaceOnUse">' +
                    '<stop offset="0%" stop-color="#047857"/>' +
                    '<stop offset="70%" stop-color="#064E3B"/>' +
                    '<stop offset="100%" stop-color="#022C22"/>' +
                '</radialGradient>' +
            '</defs>' +
            '<circle cx="27" cy="27" r="24" fill="url(#backEmeraldCenter)" stroke="url(#backGoldRim)" stroke-width="2.2"/>' +
            '<circle cx="27" cy="27" r="18" fill="none" stroke="#FDE68A" stroke-width="1" stroke-dasharray="2 1.5"/>' +
            '<polygon points="27,6 31,27 27,24 23,27" fill="#FDE68A"/>' +
            '<polygon points="27,48 31,27 27,30 23,27" fill="#F59E0B"/>' +
            '<polygon points="6,27 27,23 24,27 27,31" fill="#D97706"/>' +
            '<polygon points="48,27 27,23 30,27 27,31" fill="#FDE68A"/>' +
            '<polygon points="27,14 36,27 27,40 18,27" fill="none" stroke="url(#backGoldRim)" stroke-width="1.2"/>' +
            '<circle cx="27" cy="27" r="4.2" fill="#DC2626" stroke="#FEF08A" stroke-width="1.2"/>' +
            '<circle cx="25.8" cy="25.8" r="1" fill="#FFFFFF"/>' +
        '</svg>';

    var SYMBOLS = [
        {
            id: 'wolf',
            label: 'Loup Ardent',
            svg: '<svg viewBox="0 0 64 64" fill="none" aria-hidden="true">' +
                 '<defs>' +
                     '<linearGradient id="wolfGold" x1="32" y1="8" x2="32" y2="56" gradientUnits="userSpaceOnUse">' +
                         '<stop offset="0%" stop-color="#FFFBEB"/><stop offset="50%" stop-color="#F59E0B"/><stop offset="100%" stop-color="#78350F"/>' +
                     '</linearGradient>' +
                     '<linearGradient id="wolfFire" x1="32" y1="12" x2="32" y2="52" gradientUnits="userSpaceOnUse">' +
                         '<stop offset="0%" stop-color="#F97316"/><stop offset="60%" stop-color="#EA580C"/><stop offset="100%" stop-color="#991B1B"/>' +
                     '</linearGradient>' +
                 '</defs>' +
                 '<circle cx="32" cy="32" r="29" fill="#451A03" stroke="url(#wolfGold)" stroke-width="2.5"/>' +
                 '<polygon points="14,14 26,27 12,32" fill="url(#wolfFire)" stroke="#78350F" stroke-width="2"/>' +
                 '<polygon points="50,14 38,27 52,32" fill="url(#wolfFire)" stroke="#78350F" stroke-width="2"/>' +
                 '<path d="M14 30c0-8 8-14 18-14s18 6 18 14c0 14-9 24-18 26-9-2-18-12-18-26z" fill="url(#wolfFire)" stroke="url(#wolfGold)" stroke-width="2"/>' +
                 '<path d="M17 37c5 0 10 4 15 13-8-2-14-7-15-13zm30 0c-5 0-10 4-15 13 8-2 14-7 15-13z" fill="#FFFBEB"/>' +
                 '<polygon points="26,32 30,35 24,36" fill="#FEF08A"/>' +
                 '<polygon points="38,32 34,35 40,36" fill="#FEF08A"/>' +
                 '<polygon points="32,46 29,43 35,43" fill="#1E293B"/>' +
                 '</svg>'
        },
        {
            id: 'owl',
            label: 'Chouette Solaire',
            svg: '<svg viewBox="0 0 64 64" fill="none" aria-hidden="true">' +
                 '<defs>' +
                     '<linearGradient id="owlGold" x1="32" y1="8" x2="32" y2="56" gradientUnits="userSpaceOnUse">' +
                         '<stop offset="0%" stop-color="#FEF08A"/><stop offset="100%" stop-color="#B45309"/>' +
                     '</linearGradient>' +
                 '</defs>' +
                 '<circle cx="32" cy="32" r="29" fill="#1E1B4B" stroke="url(#owlGold)" stroke-width="2.5"/>' +
                 '<path d="M18 14l8 7h12l8-7v14c4 4 4 19-4 25-4 3-8 4-10 4s-6-1-10-4c-8-6-8-21-4-25V14z" fill="#78350F" stroke="url(#owlGold)" stroke-width="2"/>' +
                 '<circle cx="25" cy="30" r="7.5" fill="#FEF3C7" stroke="#78350F" stroke-width="2"/>' +
                 '<circle cx="39" cy="30" r="7.5" fill="#FEF3C7" stroke="#78350F" stroke-width="2"/>' +
                 '<circle cx="25" cy="30" r="3.2" fill="#0284C7"/>' +
                 '<circle cx="39" cy="30" r="3.2" fill="#0284C7"/>' +
                 '<circle cx="24" cy="29" r="1" fill="#FFFFFF"/>' +
                 '<circle cx="38" cy="29" r="1" fill="#FFFFFF"/>' +
                 '<polygon points="32,32 28,39 36,39" fill="#F59E0B" stroke="#78350F" stroke-width="1.5"/>' +
                 '<polygon points="32,16 34,22 30,22" fill="#FDE68A"/>' +
                 '</svg>'
        },
        {
            id: 'tree',
            label: 'Arbre Sylvestre',
            svg: '<svg viewBox="0 0 64 64" fill="none" aria-hidden="true">' +
                 '<defs>' +
                     '<linearGradient id="treeGrad" x1="32" y1="8" x2="32" y2="56" gradientUnits="userSpaceOnUse">' +
                         '<stop offset="0%" stop-color="#34D399"/><stop offset="50%" stop-color="#059669"/><stop offset="100%" stop-color="#064E3B"/>' +
                     '</linearGradient>' +
                 '</defs>' +
                 '<circle cx="32" cy="32" r="29" fill="#064E3B" stroke="#34D399" stroke-width="2.5"/>' +
                 '<rect x="28" y="46" width="8" height="10" rx="2" fill="#78350F" stroke="#451A03" stroke-width="1.8"/>' +
                 '<polygon points="32,10 46,24 18,24" fill="url(#treeGrad)" stroke="#A7F3D0" stroke-width="1.8"/>' +
                 '<polygon points="32,20 50,36 14,36" fill="url(#treeGrad)" stroke="#A7F3D0" stroke-width="1.8"/>' +
                 '<polygon points="32,30 54,47 10,47" fill="url(#treeGrad)" stroke="#A7F3D0" stroke-width="1.8"/>' +
                 '<circle cx="32" cy="18" r="2.2" fill="#FEF08A"/>' +
                 '<circle cx="26" cy="30" r="1.8" fill="#FDE68A"/>' +
                 '<circle cx="38" cy="30" r="1.8" fill="#FDE68A"/>' +
                 '</svg>'
        },
        {
            id: 'relic',
            label: 'Calice Rubis',
            svg: '<svg viewBox="0 0 64 64" fill="none" aria-hidden="true">' +
                 '<defs>' +
                     '<linearGradient id="grailGold" x1="32" y1="10" x2="32" y2="54" gradientUnits="userSpaceOnUse">' +
                         '<stop offset="0%" stop-color="#FFFBEB"/><stop offset="50%" stop-color="#F59E0B"/><stop offset="100%" stop-color="#9A3412"/>' +
                     '</linearGradient>' +
                 '</defs>' +
                 '<circle cx="32" cy="32" r="29" fill="#450A0A" stroke="url(#grailGold)" stroke-width="2.5"/>' +
                 '<path d="M20 18h24v10c0 7-5 12-12 12s-12-5-12-12V18z" fill="url(#grailGold)" stroke="#78350F" stroke-width="2"/>' +
                 '<rect x="30" y="40" width="4" height="8" fill="url(#grailGold)"/>' +
                 '<rect x="22" y="48" width="20" height="4" rx="2" fill="url(#grailGold)" stroke="#78350F" stroke-width="1.5"/>' +
                 '<polygon points="32,22 37,27 32,34 27,27" fill="#EF4444" stroke="#FFF" stroke-width="1"/>' +
                 '<circle cx="31" cy="25" r="1" fill="#FFFFFF"/>' +
                 '</svg>'
        },
        {
            id: 'eclipse',
            label: 'Éclipse Royale',
            svg: '<svg viewBox="0 0 64 64" fill="none" aria-hidden="true">' +
                 '<circle cx="32" cy="32" r="29" fill="#0F172A" stroke="#FBBF24" stroke-width="2.5"/>' +
                 '<circle cx="32" cy="32" r="17" fill="#F59E0B" opacity="0.3"/>' +
                 '<path d="M40 15a19 19 0 1 0 10 32 15 15 0 1 1-10-32z" fill="#FBBF24" stroke="#78350F" stroke-width="2"/>' +
                 '<polygon points="44,20 46,25 51,25 47,28 48,33 44,30 40,33 41,28 37,25 42,25" fill="#FFFBEB"/>' +
                 '<circle cx="22" cy="26" r="1.5" fill="#38BDF8"/>' +
                 '<circle cx="20" cy="38" r="1.2" fill="#818CF8"/>' +
                 '</svg>'
        },
        {
            id: 'gem',
            label: 'Gemme Astrale',
            svg: '<svg viewBox="0 0 64 64" fill="none" aria-hidden="true">' +
                 '<defs>' +
                     '<linearGradient id="gemGrad" x1="32" y1="10" x2="32" y2="54" gradientUnits="userSpaceOnUse">' +
                         '<stop offset="0%" stop-color="#C084FC"/><stop offset="50%" stop-color="#9333EA"/><stop offset="100%" stop-color="#3B0764"/>' +
                     '</linearGradient>' +
                 '</defs>' +
                 '<circle cx="32" cy="32" r="29" fill="#1E1B4B" stroke="#A855F7" stroke-width="2.5"/>' +
                 '<polygon points="32,10 50,23 44,52 20,52 14,23" fill="url(#gemGrad)" stroke="#E9D5FF" stroke-width="2"/>' +
                 '<polygon points="32,10 50,23 32,30 14,23" fill="#DDD6FE" opacity="0.75"/>' +
                 '<polygon points="32,30 44,52 20,52" fill="#6B21A8" opacity="0.6"/>' +
                 '<circle cx="26" cy="22" r="2" fill="#FFFFFF"/>' +
                 '<circle cx="38" cy="40" r="1.5" fill="#FDE68A"/>' +
                 '</svg>'
        }
    ];

    var HINT_MAX = 3;

    var game = {
        cards: [],
        flipped: [],
        matched: 0,
        attempts: 0,
        combo: 0,
        maxCombo: 0,
        hintsLeft: HINT_MAX,
        startTime: null,
        timerInterval: null,
        locked: false,
        submitting: false,
        gridEl: null,
        victoryOverlay: null
    };

    document.addEventListener('DOMContentLoaded', init);

    function init() {
        game.gridEl = document.getElementById('memoryGrid');
        game.victoryOverlay = document.getElementById('victoryOverlay');
        if (!game.gridEl) return;

        var restartBtn = document.getElementById('restartBtn');
        if (restartBtn) restartBtn.addEventListener('click', function () {
            if (window.MC && MC.sound) MC.sound.play('flip');
            startGame();
        });

        var hintBtn = document.getElementById('hintBtn');
        if (hintBtn) hintBtn.addEventListener('click', useHint);

        startGame();
    }

    function startGame() {
        game.cards      = buildDeck();
        game.flipped    = [];
        game.matched    = 0;
        game.attempts   = 0;
        game.combo      = 0;
        game.maxCombo   = 0;
        game.hintsLeft  = HINT_MAX;
        game.locked     = false;
        game.submitting = false;
        game.startTime  = Date.now();

        updateStats();
        updateCombo(0);
        updateHintButton();
        game.gridEl.innerHTML = '';

        game.cards.forEach(function (card, index) {
            var el = MC.create('button', {
                type: 'button',
                class: 'memory-card',
                'data-index': index,
                'aria-label': 'Carte ' + (index + 1) + ' (' + card.label + ')'
            });
            el.innerHTML =
                '<div class="face face-back" aria-hidden="true">' +
                    '<span class="face-back-emblem">' + COMPASS_BACK_SVG + '</span>' +
                '</div>' +
                '<div class="face face-front" aria-hidden="true">' + card.svg + '</div>';
            el.addEventListener('click', function () { onCardClick(index, el); });
            game.gridEl.appendChild(el);
        });

        if (game.timerInterval) clearInterval(game.timerInterval);
        game.timerInterval = setInterval(updateTimer, 200);

        if (game.victoryOverlay) {
            game.victoryOverlay.classList.remove('show');
            game.victoryOverlay.hidden = true;
        }
    }

    function buildDeck() {
        var deck = [];
        SYMBOLS.forEach(function (s) {
            deck.push({ id: s.id, label: s.label, svg: s.svg, matched: false });
            deck.push({ id: s.id, label: s.label, svg: s.svg, matched: false });
        });
        return shuffle(deck);
    }

    function shuffle(arr) {
        for (var i = arr.length - 1; i > 0; i--) {
            var j = Math.floor(Math.random() * (i + 1));
            var tmp = arr[i]; arr[i] = arr[j]; arr[j] = tmp;
        }
        return arr;
    }

    function onCardClick(index) {
        if (game.locked || game.submitting) return;
        var card = game.cards[index];
        if (!card || card.matched) return;
        if (game.flipped.indexOf(index) !== -1) return;

        flip(index, true);
        if (window.MC && MC.sound) MC.sound.play('flip');
        game.flipped.push(index);

        if (game.flipped.length === 2) {
            game.attempts++;
            updateStats();
            checkPair();
        }
    }

    function flip(index, showFace, el) {
        el = el || game.gridEl.children[index];
        if (!el) return;
        if (showFace) el.classList.add('flipped');
        else          el.classList.remove('flipped');
    }

    function checkPair() {
        var a = game.cards[game.flipped[0]];
        var b = game.cards[game.flipped[1]];
        game.locked = true;

        if (a.id === b.id) {
            a.matched = b.matched = true;
            game.matched++;
            game.combo++;
            if (game.combo > game.maxCombo) game.maxCombo = game.combo;

            markMatched(game.flipped[0]);
            markMatched(game.flipped[1]);

            if (window.MC && MC.sound) MC.sound.play('correct');
            showComboPop();

            game.flipped = [];
            game.locked = false;
            updateStats();
            updateCombo(game.combo);

            if (game.matched === SYMBOLS.length) {
                setTimeout(endGame, 600);
            }
        } else {
            game.combo = 0;
            updateCombo(0);
            if (window.MC && MC.sound) MC.sound.play('wrong');

            var toHide = game.flipped.slice();
            setTimeout(function () {
                toHide.forEach(function (i) { flip(i, false); });
                game.flipped = [];
                game.locked = false;
            }, 900);
        }
    }

    function markMatched(index) {
        var el = game.gridEl.children[index];
        if (el) el.classList.add('matched');
    }

    function showComboPop() {
        if (game.combo < 2) return;
        var lastEl = game.gridEl.children[game.flipped[1] || 0];
        if (!lastEl) return;
        var rect = lastEl.getBoundingClientRect();

        var pop = MC.create('div', {
            class: 'combo-pop',
            text: 'Combo x' + game.combo + ' !'
        });
        pop.style.left = (rect.left + rect.width / 2 - 60) + 'px';
        pop.style.top  = (rect.top + rect.height / 2) + 'px';
        document.body.appendChild(pop);
        setTimeout(function () { if (pop.parentNode) pop.parentNode.removeChild(pop); }, 1000);

        if (game.combo >= 2 && window.MC && MC.sound) MC.sound.play('combo', game.combo);
    }

    function useHint() {
        if (game.submitting) return;
        if (game.hintsLeft <= 0) {
            MC.toast.info('Plus aucun indice disponible !', 2000);
            return;
        }
        var candidates = [];
        for (var i = 0; i < game.cards.length; i++) {
            if (!game.cards[i].matched && game.flipped.indexOf(i) === -1) {
                candidates.push(i);
            }
        }
        if (!candidates.length) return;

        var idx = candidates[Math.floor(Math.random() * candidates.length)];
        var el = game.gridEl.children[idx];
        el.classList.add('hint', 'flipped');
        if (window.MC && MC.sound) MC.sound.play('select');

        setTimeout(function () {
            el.classList.remove('hint', 'flipped');
        }, 1500);

        game.hintsLeft--;
        updateHintButton();
        MC.toast.info('Indice utilisé !', 1500);
    }

    function updateHintButton() {
        var btn = document.getElementById('hintBtn');
        var countEl = document.getElementById('hintCount');
        if (countEl) countEl.textContent = game.hintsLeft;
        if (btn) btn.disabled = game.hintsLeft <= 0;
    }

    function updateStats() {
        var a = document.getElementById('attemptsCount');
        var p = document.getElementById('pairsFound');
        if (a) a.textContent = game.attempts;
        if (p) p.textContent = game.matched;
    }

    function updateCombo(value) {
        var comboEl = document.getElementById('comboValue');
        var statCombo = document.getElementById('statCombo');
        var bar = document.getElementById('comboBar');
        var barFill = document.getElementById('comboBarFill');

        if (comboEl) comboEl.textContent = 'x' + Math.max(1, value);

        if (statCombo) {
            if (value >= 2) statCombo.classList.add('combo-active');
            else            statCombo.classList.remove('combo-active');
        }
        if (bar && barFill) {
            if (value >= 2) {
                bar.classList.add('active');
                barFill.style.width = Math.min(100, value * 25) + '%';
            } else {
                bar.classList.remove('active');
                barFill.style.width = '0%';
            }
        }
    }

    function updateTimer() {
        var elapsed = Math.floor((Date.now() - game.startTime) / 1000);
        var el = document.getElementById('timer');
        if (el) el.textContent = elapsed + 's';
    }

    function endGame() {
        if (game.submitting) return;
        game.submitting = true;
        clearInterval(game.timerInterval);
        var elapsedSeconds = Math.floor((Date.now() - game.startTime) / 1000);

        var vAttempts = document.getElementById('vAttempts');
        var vTime     = document.getElementById('vTime');
        var vCombo    = document.getElementById('vCombo');
        if (vAttempts) vAttempts.textContent = game.attempts;
        if (vTime)     vTime.textContent     = elapsedSeconds + 's';
        if (vCombo)    vCombo.textContent    = 'x' + Math.max(1, game.maxCombo);

        if (game.victoryOverlay) {
            game.victoryOverlay.hidden = false;
            requestAnimationFrame(function () {
                game.victoryOverlay.classList.add('show');
            });
        }

        if (window.MC && MC.sound) MC.sound.play('victory');
        if (window.MC && MC.confetti) {
            MC.confetti.rain(3000);
            setTimeout(function () { MC.confetti.burst(); }, 200);
        }

        submitScore(elapsedSeconds);
    }

    function submitScore(elapsedSeconds) {
        var wrap = document.getElementById('memoryGame');
        var submitUrl = wrap.getAttribute('data-submit-url');
        var resultUrl = wrap.getAttribute('data-result-url');

        var body = new URLSearchParams();
        body.append('attempts', String(game.attempts));
        body.append('time', String(Math.max(1, elapsedSeconds)));
        body.append('pairs', String(game.matched));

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
                        window.location.href = resultUrl + '?id=' + res.data.id;
                    }, 2100);
                } else {
                    showError(res.data && res.data.error ? res.data.error : 'Erreur serveur lors de l\'enregistrement.');
                }
            })
            .catch(function () {
                var form = document.createElement('form');
                form.method = 'POST';
                form.action = submitUrl;
                addHidden(form, 'attempts', game.attempts);
                addHidden(form, 'time', Math.max(1, elapsedSeconds));
                addHidden(form, 'pairs', game.matched);
                document.body.appendChild(form);
                form.submit();
            });
    }

    function showError(msg) {
        var loading = document.getElementById('victoryLoading');
        if (loading) {
            loading.textContent = 'Erreur : ' + msg;
            loading.style.color = 'var(--accent-red)';
        }
    }

    function addHidden(form, name, value) {
        var input = document.createElement('input');
        input.type = 'hidden';
        input.name = name;
        input.value = value;
        form.appendChild(input);
    }
})();
