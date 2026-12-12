/* ============================================================================
 * quiz.js — Quiz interactif (Bibliothèque) — BF06 refondu
 * ============================================================================
 * UX moderne :
 *   - Une seule question visible à la fois (transitions slide)
 *   - Timer 30 s par question (warning à 10 s, danger à 5 s)
 *   - Raccourcis clavier : 1-4 = répondre, <-/-> = navigation, Entrée = valider
 *   - Barre de progression globale + points (dots) par question
 *   - Auto-passage à la question suivante quand le timer expire (réponse = vide)
 *   - Sons Web Audio (clic, sélection, timeout)
 *   - Accessibilité : navigation clavier, ARIA, focus visible
 *
 * Sans JS, le formulaire reste fonctionnel (tous les inputs radio sont
 * présents dans le DOM, soumis en POST classique).
 * ============================================================================ */

(function () {
    'use strict';

    var TIME_PER_QUESTION = 30;  // secondes

    var state = {
        slides: [],
        current: 0,
        total: 0,
        timer: null,
        timeLeft: TIME_PER_QUESTION,
        answered: {}  // { questionId: 'A' | 'B' | ... }
    };

    function init() {
        state.slides = Array.prototype.slice.call(
            document.querySelectorAll('.question-slide'));
        if (!state.slides.length) return;
        state.total = state.slides.length;

        buildDots();
        showSlide(0);
        bindEvents();
        startTimer();
        showHint();
    }

    /* ===================================================================
     * Affichage / transition entre questions
     * =================================================================== */
    function showSlide(index) {
        if (index < 0 || index >= state.total) return;

        state.slides.forEach(function (slide, i) {
            slide.classList.toggle('is-active', i === index);
        });

        state.current = index;

        updateHud();
        updateNavButtons();
        updateDots();
        updateProgressBar();
        resetTimer();
    }

    function next() {
        if (state.current < state.total - 1) {
            showSlide(state.current + 1, 'right');
            MC.sound.play('flip');
        }
    }
    function prev() {
        if (state.current > 0) {
            showSlide(state.current - 1, 'left');
            MC.sound.play('flip');
        }
    }

    /* ===================================================================
     * HUD
     * =================================================================== */
    function updateHud() {
        var numEl = document.getElementById('quizCurrentNum');
        if (numEl) numEl.textContent = state.current + 1;

        var answeredCount = Object.keys(state.answered).length;
        var answeredEl = document.getElementById('quizAnsweredCount');
        if (answeredEl) answeredEl.textContent = answeredCount;
    }

    function updateProgressBar() {
        var fill = document.getElementById('quizProgressFill');
        if (!fill) return;
        var pct = ((state.current + 1) / state.total) * 100;
        fill.style.width = pct + '%';
    }

    /* ===================================================================
     * Timer 30 s par question
     * =================================================================== */
    function startTimer() { resetTimer(); }

    function resetTimer() {
        if (state.timer) state.timer.stop();

        var display = document.getElementById('quizTimer');
        var wrap    = document.getElementById('quizTimerWrap');
        var ring    = document.getElementById('timerRing');
        if (!display) return;

        state.timeLeft = TIME_PER_QUESTION;
        state.timer = MC.timer({
            duration: TIME_PER_QUESTION,
            onTick: function (remaining, ratio) {
                display.textContent = Math.ceil(remaining) + 's';
                if (ring) {
                    ring.style.strokeDashoffset = (100 * (1 - ratio)).toFixed(2);
                }
                wrap.classList.remove('warning', 'danger');
                if (remaining <= 5)       wrap.classList.add('danger');
                else if (remaining <= 10)  wrap.classList.add('warning');
            },
            onEnd: function () {
                MC.sound.play('timeout');
                MC.toast.warning('Temps ecoule ! Question suivante...', 2000);
                setTimeout(function () {
                    if (state.current < state.total - 1) {
                        next();
                    } else {
                        submitQuiz();
                    }
                }, 400);
            }
        });
        state.timer.start();
    }

    /* ===================================================================
     * Dots de navigation
     * =================================================================== */
    function buildDots() {
        var container = document.getElementById('quizDots');
        if (!container) return;
        container.innerHTML = '';
        for (var i = 0; i < state.total; i++) {
            var dot = MC.create('button', {
                type: 'button',
                class: 'dot',
                'aria-label': 'Aller a la question ' + (i + 1),
                'data-index': i
            });
            dot.addEventListener('click', function (e) {
                var idx = parseInt(e.currentTarget.getAttribute('data-index'), 10);
                showSlide(idx, idx > state.current ? 'right' : 'left');
            });
            container.appendChild(dot);
        }
    }

    function updateDots() {
        var dots = document.querySelectorAll('.quiz-nav-dots .dot');
        dots.forEach(function (d, i) {
            d.classList.toggle('is-current', i === state.current);
            var slide = state.slides[i];
            var radio = slide && slide.querySelector('input[type="radio"]:checked');
            d.classList.toggle('is-answered', !!radio);
        });
    }

    /* ===================================================================
     * Boutons
     * =================================================================== */
    function updateNavButtons() {
        var prevBtn   = document.getElementById('quizPrev');
        var nextBtn   = document.getElementById('quizNext');
        var submitBtn = document.getElementById('quizSubmit');
        if (prevBtn)   prevBtn.disabled   = state.current === 0;
        if (nextBtn)   nextBtn.hidden      = state.current === state.total - 1;
        if (submitBtn) submitBtn.hidden    = state.current !== state.total - 1;
    }

    /* ===================================================================
     * Events
     * =================================================================== */
    function bindEvents() {
        document.getElementById('quizPrev').addEventListener('click', prev);
        document.getElementById('quizNext').addEventListener('click', next);
        var submit = document.getElementById('quizSubmit');
        if (submit) submit.addEventListener('click', function (e) {
            e.preventDefault();
            submitQuiz();
        });

        document.querySelectorAll('.quiz-option input[type="radio"]').forEach(function (radio) {
            radio.addEventListener('change', function () {
                var slide = radio.closest('.question-slide');
                var qid = slide.getAttribute('data-question-id');
                slide.querySelectorAll('.quiz-option').forEach(function (opt) {
                    opt.classList.remove('is-selected');
                });
                var label = radio.closest('.quiz-option');
                if (label) label.classList.add('is-selected');

                state.answered[qid] = radio.value;
                MC.sound.play('select');
                updateDots();
                updateHud();

                if (state.current < state.total - 1) {
                    setTimeout(next, 250);
                }
            });
        });

        document.addEventListener('keydown', onKeydown);

        var form = document.getElementById('quizForm');
        if (form) {
            form.addEventListener('submit', function () {
                var btn = document.getElementById('quizSubmit');
                if (btn) {
                    btn.disabled = true;
                    btn.innerHTML = '<span class="spinner"></span> Envoi...';
                }
            });
        }
    }

    function onKeydown(e) {
        var tag = (e.target.tagName || '').toLowerCase();
        if (tag === 'input' || tag === 'textarea') return;

        if (e.key >= '1' && e.key <= '4') {
            var idx = parseInt(e.key, 10) - 1;
            var slide = state.slides[state.current];
            var radios = slide ? slide.querySelectorAll('input[type="radio"]') : [];
            if (radios[idx]) {
                radios[idx].checked = true;
                radios[idx].dispatchEvent(new Event('change'));
                e.preventDefault();
            }
            return;
        }

        switch (e.key) {
            case 'ArrowRight':
            case 'Enter':
                if (state.current === state.total - 1) submitQuiz();
                else next();
                e.preventDefault();
                break;
            case 'ArrowLeft':
                prev();
                e.preventDefault();
                break;
        }
    }

    function submitQuiz() {
        var answered = Object.keys(state.answered).length;
        if (answered < state.total) {
            var missing = state.total - answered;
            MC.toast.warning(
                'Il vous manque ' + missing + ' reponse(s). Soumission quand meme...',
                2500
            );
            setTimeout(function () {
                var form = document.getElementById('quizForm');
                if (form) form.submit();
            }, 1200);
        } else {
            MC.sound.play('correct');
            var form = document.getElementById('quizForm');
            if (form) form.submit();
        }
    }

    function showHint() {
        var hint = document.getElementById('quizHint');
        if (!hint) return;
        hint.hidden = false;
        setTimeout(function () {
            hint.style.transition = 'opacity 1s';
            hint.style.opacity = '0';
            setTimeout(function () { hint.hidden = true; }, 1000);
        }, 6000);
    }

    document.addEventListener('DOMContentLoaded', init);
})();
