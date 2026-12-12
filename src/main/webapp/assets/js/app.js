/* ============================================================================
 * app.js — Utilitaires partagés de Mystery City
 * ============================================================================
 * Bibliothèque de fonctions utilisées par tous les mini-jeux :
 *   - MC.sound  : effets sonores générés en Web Audio (zéro fichier audio)
 *   - MC.confetti : pluie de confettis sur canvas (victoire)
 *   - MC.toast    : notifications éphémères (succès, erreur, info)
 *   - MC.$ / MC.$$ : sélecteurs DOM raccourcis
 *   - MC.debounce / MC.throttle : optimisation des événements
 *   - MC.reduceMotion : respecte prefers-reduced-motion
 *
 * Pas de framework externe. Tout est en vanilla JS ES2020+.
 *
 * Usage :
 *   <script src="/mysterycity/assets/js/app.js" defer></script>
 *   <script>
 *     MC.sound.play('success');
 *     MC.confetti.burst();
 *     MC.toast.show('Bravo !', 'success');
 *   </script>
 * ============================================================================
 */

(function (global) {
    'use strict';

    var MC = global.MC || (global.MC = {});

    /* ========================================================================
     * 1. Helpers DOM
     * ====================================================================== */
    MC.$  = function (sel, ctx) { return (ctx || document).querySelector(sel); };
    MC.$$ = function (sel, ctx) {
        return Array.prototype.slice.call((ctx || document).querySelectorAll(sel));
    };

    MC.on = function (el, evt, handler) {
        if (el) el.addEventListener(evt, handler);
    };

    MC.create = function (tag, attrs, children) {
        var el = document.createElement(tag);
        if (attrs) {
            for (var k in attrs) {
                if (attrs.hasOwnProperty(k)) {
                    if (k === 'class')    el.className = attrs[k];
                    else if (k === 'text') el.textContent = attrs[k];
                    else if (k === 'html') el.innerHTML = attrs[k];
                    else el.setAttribute(k, attrs[k]);
                }
            }
        }
        if (children) {
            if (!Array.isArray(children)) children = [children];
            children.forEach(function (c) {
                if (typeof c === 'string') el.appendChild(document.createTextNode(c));
                else if (c) el.appendChild(c);
            });
        }
        return el;
    };

    /* ========================================================================
     * 2. Utilitaires de performance
     * ====================================================================== */
    MC.debounce = function (fn, wait) {
        var t;
        return function () {
            var ctx = this, args = arguments;
            clearTimeout(t);
            t = setTimeout(function () { fn.apply(ctx, args); }, wait);
        };
    };

    MC.throttle = function (fn, wait) {
        var last = 0, t;
        return function () {
            var now = Date.now();
            var remaining = wait - (now - last);
            var ctx = this, args = arguments;
            if (remaining <= 0) {
                last = now;
                fn.apply(ctx, args);
            } else {
                clearTimeout(t);
                t = setTimeout(function () {
                    last = Date.now();
                    fn.apply(ctx, args);
                }, remaining);
            }
        };
    };

    /* ========================================================================
     * 3. Préférence utilisateur (accessibilité)
     * ====================================================================== */
    MC.reduceMotion = function () {
        return global.matchMedia &&
               global.matchMedia('(prefers-reduced-motion: reduce)').matches;
    };

    /* ========================================================================
     * 4. Sons — Web Audio API (zéro fichier audio, synthèse en temps réel)
     * ====================================================================== */
    var Sound = (function () {
        var ctx = null;
        var enabled = true;

        function ensureCtx() {
            if (!ctx) {
                try {
                    var AC = global.AudioContext || global.webkitAudioContext;
                    if (AC) ctx = new AC();
                } catch (e) { ctx = null; }
            }
            // Safari : le contexte démarre en "suspended" tant que l'utilisateur
            // n'a pas interagi avec la page. On le réveille au premier appel.
            if (ctx && ctx.state === 'suspended') {
                ctx.resume().catch(function () {});
            }
            return ctx;
        }

        function tone(freq, duration, type, gain) {
            if (!enabled || MC.reduceMotion()) return;
            var c = ensureCtx();
            if (!c) return;
            type = type || 'sine';
            gain = (gain == null) ? 0.15 : gain;
            duration = duration || 0.15;

            var osc = c.createOscillator();
            var g   = c.createGain();
            osc.type = type;
            osc.frequency.value = freq;

            // Enveloppe ADSR simplifiée pour éviter le "clic" numérique
            var now = c.currentTime;
            g.gain.setValueAtTime(0, now);
            g.gain.linearRampToValueAtTime(gain, now + 0.005);   // attaque
            g.gain.exponentialRampToValueAtTime(0.0001, now + duration);

            osc.connect(g).connect(c.destination);
            osc.start(now);
            osc.stop(now + duration + 0.05);
        }

        function chord(freqs, duration, type) {
            freqs.forEach(function (f) { tone(f, duration, type, 0.08); });
        }

        // Bibliothèque d'effets prédéfinis
        var presets = {
            click:    function () { tone(440, 0.05, 'square', 0.05); },
            flip:     function () { tone(660, 0.08, 'triangle', 0.1); },
            select:   function () { tone(880, 0.08, 'sine', 0.12); },
            correct:  function () { chord([523.25, 659.25, 783.99], 0.25, 'sine'); },
            wrong:    function () {
                tone(220, 0.15, 'sawtooth', 0.15);
                setTimeout(function () { tone(180, 0.2, 'sawtooth', 0.12); }, 100);
            },
            success:  function () {
                chord([523.25, 659.25, 783.99, 1046.5], 0.6, 'sine');
            },
            victory:  function () {
                var notes = [523.25, 659.25, 783.99, 1046.5, 1318.51];
                notes.forEach(function (n, i) {
                    setTimeout(function () { tone(n, 0.4, 'triangle', 0.18); }, i * 120);
                });
            },
            tick:     function () { tone(1200, 0.02, 'square', 0.03); },
            timeout:  function () {
                tone(150, 0.6, 'sawtooth', 0.2);
                setTimeout(function () { tone(100, 0.8, 'sawtooth', 0.2); }, 150);
            },
            combo:    function (level) {
                // Plus le combo est élevé, plus la note est aiguë
                var base = 440 + (level - 1) * 80;
                tone(base, 0.1, 'triangle', 0.12);
                setTimeout(function () { tone(base * 1.5, 0.12, 'triangle', 0.1); }, 60);
            }
        };

        return {
            play: function (name) {
                var fn = presets[name];
                if (fn) {
                    try { fn.apply(null, Array.prototype.slice.call(arguments, 1)); } catch (e) {}
                } else if (typeof name === 'number') {
                    tone(name, 0.15);
                }
            },
            enable:  function () { enabled = true; },
            disable: function () { enabled = false; },
            isEnabled: function () { return enabled; }
        };
    })();
    MC.sound = Sound;

    /* ========================================================================
     * 5. Confettis — canvas temporaire (victoire / réussite)
     * ====================================================================== */
    var Confetti = (function () {
        var canvas = null;
        var ctx = null;
        var particles = [];
        var rafId = null;

        var COLORS = [
            '#fbbf24', '#a78bfa', '#22d3ee', '#34d399',
            '#f472b6', '#f87171', '#ffffff'
        ];

        function ensureCanvas() {
            if (canvas) return;
            canvas = document.createElement('canvas');
            canvas.style.cssText =
                'position:fixed;inset:0;pointer-events:none;z-index:9999;';
            document.body.appendChild(canvas);
            ctx = canvas.getContext('2d');
            resize();
            window.addEventListener('resize', resize);
        }

        function resize() {
            if (!canvas) return;
            var dpr = window.devicePixelRatio || 1;
            canvas.width = window.innerWidth * dpr;
            canvas.height = window.innerHeight * dpr;
            canvas.style.width = window.innerWidth + 'px';
            canvas.style.height = window.innerHeight + 'px';
            ctx.scale(dpr, dpr);
        }

        function spawnParticle(x, y, angle, speed) {
            return {
                x: x, y: y,
                vx: Math.cos(angle) * speed,
                vy: Math.sin(angle) * speed - 2,
                size: 4 + Math.random() * 6,
                color: COLORS[Math.floor(Math.random() * COLORS.length)],
                rotation: Math.random() * Math.PI * 2,
                vRotation: (Math.random() - 0.5) * 0.3,
                life: 1.0,
                shape: Math.random() > 0.5 ? 'rect' : 'circle'
            };
        }

        function burst(originX, originY, count) {
            if (MC.reduceMotion()) return;
            ensureCanvas();
            count = count || 80;
            var x = originX != null ? originX : window.innerWidth / 2;
            var y = originY != null ? originY : window.innerHeight / 3;

            for (var i = 0; i < count; i++) {
                var angle = (i / count) * Math.PI * 2 + Math.random() * 0.5;
                var speed = 4 + Math.random() * 6;
                particles.push(spawnParticle(x, y, angle, speed));
            }
            if (!rafId) animate();
        }

        function rain(duration) {
            if (MC.reduceMotion()) return;
            ensureCanvas();
            duration = duration || 3000;
            var start = Date.now();
            var interval = setInterval(function () {
                if (Date.now() - start > duration) {
                    clearInterval(interval);
                    return;
                }
                for (var i = 0; i < 3; i++) {
                    var x = Math.random() * window.innerWidth;
                    particles.push(spawnParticle(x, -10, Math.PI / 2, 2 + Math.random() * 2));
                }
            }, 50);
            if (!rafId) animate();
        }

        function animate() {
            ctx.clearRect(0, 0, canvas.width, canvas.height);

            particles = particles.filter(function (p) {
                // Physique : gravité + frottement
                p.vy += 0.15;
                p.vx *= 0.99;
                p.x += p.vx;
                p.y += p.vy;
                p.rotation += p.vRotation;
                p.life -= 0.008;

                if (p.life <= 0 || p.y > window.innerHeight + 30) return false;

                ctx.save();
                ctx.translate(p.x, p.y);
                ctx.rotate(p.rotation);
                ctx.globalAlpha = Math.max(0, p.life);
                ctx.fillStyle = p.color;
                if (p.shape === 'rect') {
                    ctx.fillRect(-p.size / 2, -p.size / 2, p.size, p.size * 0.6);
                } else {
                    ctx.beginPath();
                    ctx.arc(0, 0, p.size / 2, 0, Math.PI * 2);
                    ctx.fill();
                }
                ctx.restore();
                return true;
            });

            if (particles.length > 0) {
                rafId = requestAnimationFrame(animate);
            } else {
                cancelAnimationFrame(rafId);
                rafId = null;
                if (canvas) {
                    ctx.clearRect(0, 0, canvas.width, canvas.height);
                }
            }
        }

        return { burst: burst, rain: rain };
    })();
    MC.confetti = Confetti;

    /* ========================================================================
     * 6. Toasts — notifications éphémères
     * ====================================================================== */
    var Toast = (function () {
        var container = null;

        function ensureContainer() {
            if (container) return;
            container = MC.create('div', { class: 'toast-container' });
            document.body.appendChild(container);
        }

        function show(message, type, duration) {
            ensureContainer();
            type = type || 'info';
            duration = duration || 3000;

            var icons = {
                success: '\u2713', error: '\u2717', info: 'i', warning: '!'
            };
            var toast = MC.create('div', {
                class: 'toast toast-' + type,
                role: 'status', 'aria-live': 'polite'
            }, [
                MC.create('span', { class: 'toast-icon', text: icons[type] || '' }),
                MC.create('span', { class: 'toast-text', text: message })
            ]);
            container.appendChild(toast);

            // Animation d'entrée
            requestAnimationFrame(function () { toast.classList.add('show'); });

            setTimeout(function () {
                toast.classList.remove('show');
                setTimeout(function () {
                    if (toast.parentNode) toast.parentNode.removeChild(toast);
                }, 300);
            }, duration);
        }

        return {
            show: show,
            success: function (m, d) { show(m, 'success', d); },
            error:   function (m, d) { show(m, 'error', d); },
            info:    function (m, d) { show(m, 'info', d); },
            warning: function (m, d) { show(m, 'warning', d); }
        };
    })();
    MC.toast = Toast;

    /* ========================================================================
     * 7. Animations de transition
     * ====================================================================== */
    MC.fadeOut = function (el, cb) {
        if (!el) { if (cb) cb(); return; }
        el.style.transition = 'opacity 200ms ease-out';
        el.style.opacity = '0';
        setTimeout(function () {
            el.style.display = 'none';
            if (cb) cb();
        }, 200);
    };

    MC.fadeIn = function (el, cb) {
        if (!el) { if (cb) cb(); return; }
        el.style.opacity = '0';
        el.style.display = '';
        requestAnimationFrame(function () {
            el.style.transition = 'opacity 250ms ease-out';
            el.style.opacity = '1';
            if (cb) setTimeout(cb, 250);
        });
    };

    /* ========================================================================
     * 8. Préférence sonore persistée (localStorage)
     * ====================================================================== */
    MC.soundPref = {
        get: function () {
            try { return localStorage.getItem('mc_sound') !== 'off'; }
            catch (e) { return true; }
        },
        set: function (on) {
            try { localStorage.setItem('mc_sound', on ? 'on' : 'off'); } catch (e) {}
            if (on) Sound.enable(); else Sound.disable();
        },
        toggle: function () {
            var now = !this.get();
            this.set(now);
            return now;
        }
    };

    // Applique la préférence au chargement
    if (!MC.soundPref.get()) Sound.disable();

    /* ========================================================================
     * 9. Countdown / timer
     * ====================================================================== */
    MC.timer = function (opts) {
        opts = opts || {};
        var duration = opts.duration || 30;
        var onTick = opts.onTick || function () {};
        var onEnd  = opts.onEnd  || function () {};
        var remaining = duration;
        var interval = null;
        var lastTickSecond = -1;

        function start() {
            stop();
            remaining = duration;
            onTick(remaining, 1);
            interval = setInterval(function () {
                remaining -= 0.1;
                var ratio = remaining / duration;
                var wholeSec = Math.ceil(remaining);
                if (wholeSec !== lastTickSecond && wholeSec <= 5 && wholeSec > 0) {
                    Sound.play('tick');
                    lastTickSecond = wholeSec;
                }
                onTick(remaining, ratio);
                if (remaining <= 0) {
                    stop();
                    onEnd();
                }
            }, 100);
        }

        function stop() {
            if (interval) { clearInterval(interval); interval = null; }
        }

        return { start: start, stop: stop };
    };

    /* ========================================================================
     * 10. Chargement différé des images (lazy)
     * ====================================================================== */
    MC.lazyLoad = function () {
        if (!('IntersectionObserver' in global)) return;
        var io = new IntersectionObserver(function (entries) {
            entries.forEach(function (e) {
                if (e.isIntersecting) {
                    var img = e.target;
                    if (img.dataset.src) {
                        img.src = img.dataset.src;
                        img.removeAttribute('data-src');
                    }
                    io.unobserve(img);
                }
            });
        }, { rootMargin: '50px' });
        MC.$$('img[data-src]').forEach(function (img) { io.observe(img); });
    };

    // Au chargement de la page : active le lazy load
    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', MC.lazyLoad);
    } else {
        MC.lazyLoad();
    }

    /* ========================================================================
     * 11. Toggle de visibilité du mot de passe (login / register)
     * ====================================================================== */
    var EYE_OPEN_SVG =
        '<svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">' +
            '<path d="M1 12s4-7 11-7 11 7 11 7-4 7-11 7-11-7-11-7z"/><circle cx="12" cy="12" r="3"/>' +
        '</svg>';
    var EYE_CLOSED_SVG =
        '<svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">' +
            '<path d="M17.94 17.94A10.9 10.9 0 0 1 12 19c-7 0-11-7-11-7a21.8 21.8 0 0 1 5.06-5.94"/>' +
            '<path d="M9.9 4.24A9.1 9.1 0 0 1 12 4c7 0 11 7 11 7a21.8 21.8 0 0 1-2.16 3.19"/>' +
            '<line x1="1" y1="1" x2="23" y2="23"/>' +
        '</svg>';

    MC.togglePassword = function (inputId, btn) {
        var input = document.getElementById(inputId);
        if (!input) return;
        if (input.type === 'password') {
            input.type = 'text';
            if (btn) btn.innerHTML = EYE_CLOSED_SVG;
        } else {
            input.type = 'password';
            if (btn) btn.innerHTML = EYE_OPEN_SVG;
        }
        input.focus();
    };

    /* ========================================================================
     * 12. Indicateur de robustesse du mot de passe (register)
     * ====================================================================== */
    MC.passwordStrength = function (inputId, indicatorId) {
        var input = document.getElementById(inputId);
        var out   = document.getElementById(indicatorId);
        if (!input || !out) return;

        function score(pw) {
            var s = 0;
            if (pw.length >= 6)  s += 1;
            if (pw.length >= 10) s += 1;
            if (/[A-Z]/.test(pw) && /[a-z]/.test(pw)) s += 1;
            if (/\d/.test(pw))   s += 1;
            if (/[^A-Za-z0-9]/.test(pw)) s += 1;
            return s;
        }

        var labels = ['Très faible', 'Faible', 'Moyen', 'Bon', 'Fort', 'Excellent'];
        var colors = ['var(--accent-red)', 'var(--accent-red)', 'var(--accent-gold)',
                      'var(--accent-cyan)', 'var(--accent-green)', 'var(--accent-green)'];

        input.addEventListener('input', function () {
            var v = input.value;
            if (!v) { out.textContent = ''; out.className = 'password-strength'; return; }
            var n = score(v);
            out.textContent = 'Robustesse : ' + labels[n];
            out.className = 'password-strength level-' + n;
            out.style.color = colors[n];
        });
    };

    /* ========================================================================
     * 13. Bouton Son dans le header (persistance localStorage)
     * ====================================================================== */
    var SOUND_ON_SVG =
        '<svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="#7A3E02" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">' +
            '<polygon points="11 5 6 9 2 9 2 15 6 15 11 19 11 5"/>' +
            '<path d="M15.54 8.46a5 5 0 0 1 0 7.07"/>' +
            '<path d="M19.07 4.93a10 10 0 0 1 0 14.14"/>' +
        '</svg>';
    var SOUND_OFF_SVG =
        '<svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="#64748B" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">' +
            '<polygon points="11 5 6 9 2 9 2 15 6 15 11 19 11 5"/>' +
            '<line x1="23" y1="9" x2="17" y2="15"/><line x1="17" y1="9" x2="23" y2="15"/>' +
        '</svg>';

    function initSoundToggle() {
        var btn = document.getElementById('soundToggleBtn');
        if (!btn) return;
        function render() {
            var on = MC.soundPref.get();
            btn.innerHTML = on ? SOUND_ON_SVG : SOUND_OFF_SVG;
            btn.setAttribute('aria-pressed', on ? 'true' : 'false');
            btn.setAttribute('title', on ? 'Couper les effets sonores' : 'Activer les effets sonores');
        }
        render();
        btn.addEventListener('click', function () {
            var now = MC.soundPref.toggle();
            render();
            if (now) Sound.play('select');
        });
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', initSoundToggle);
    } else {
        initSoundToggle();
    }

})(typeof window !== 'undefined' ? window : this);
