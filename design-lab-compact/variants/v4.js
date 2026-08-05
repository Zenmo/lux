/* ============================================================================
   VARIANT 4 — "Sentence"

   The round-2 status line ("Showing …") promoted from read-out to the entire
   control surface. One English sentence names every choice; its five
   underlined words are real buttons, and each opens a small popover in the
   Zenmo brand shape (6px 6px 6px 20px — the only element on this column that
   carries it). Everything the controls no longer occupy goes to the chart:
   viewBox 300, the largest plot of the lab, starting about 90 px down.

   Layout, top to bottom:
     header  ~28 px   logo left, three mode line-tabs right (words)
     sentence ~48 px   "Showing [Energy] — [Profiles], over a [full year],
                       for [electricity], per [hour]." + ⓘ
     chart   ~314 px   paintResult with res__head and res__kpis hidden
     legend   2 rows   the shared legend, untouched
     drawer  ~26 px    "Key figures ▸" — six stat rows, closed by default
     compute ~36 px    the column's single yellow surface

   Popover contract: click/Enter commits, arrows preview live, Escape restores
   the state as it was when the popover opened, focus returns to the token.
   The period popover holds the whole model year as a drag-brush (LAB.navSvg)
   with the four presets as a list below it — the keyboard path.

   Scope: everything under [data-var="v4"]; CSS in v4.css behind the same
   prefix. Nothing outside these two files.
   ============================================================================ */
(function () {
  'use strict';

  const CARRIER_WORD = { elec: 'electricity', heat: 'heat', all: 'all carriers' };
  const RES_WORD = { quarter: 'quarter hour', hour: 'hour', day: 'day' };
  const TOK_NAME = { mode: 'Mode', chart: 'Chart', period: 'Period', carrier: 'Carrier', resolution: 'Resolution' };
  const TOKS = ['mode', 'chart', 'period', 'carrier', 'resolution'];
  const CALC_TEXT = 'Calculate year — showing last calculated result';

  window.LAB_VAR = window.LAB_VAR || {};
  window.LAB_VAR['v4'] = {
    mount: function (root, ctx) {
      const LAB = ctx.LAB;

      /* The presentation field, set once before any listener exists:
         the tallest chart of the whole lab. */
      ctx.set({ chartH: 300 });

      let pop = null;              /* { kind, el, token, snapshot } */
      let calcTimer = 0;

      /* ------------------------------------------------------------- words */

      function periodWord(state) {
        /* windowLabel speaks whole phrases ("over a full year", "from 11
           April to 11 May"); the sentence supplies its own "over a", so the
           token carries only the noun part. */
        const s = LAB.windowLabel(LAB.winOf(state));
        if (s.lastIndexOf('over a ', 0) === 0) return s.slice(7);
        if (s.lastIndexOf('over one ', 0) === 0) return s.slice(9);
        if (s.lastIndexOf('from ', 0) === 0) return 'window ' + s;
        return s;
      }

      function wordFor(kind, state) {
        if (kind === 'mode') return LAB.mode(state.mode).label;
        if (kind === 'chart') return LAB.chart(state.chart).label;
        if (kind === 'period') return periodWord(state);
        if (kind === 'carrier') return CARRIER_WORD[state.carrier] || state.carrier;
        return RES_WORD[state.resolution] || state.resolution;
      }

      /* -------------------------------------------------------------- html */

      function tokHtml(kind, state) {
        const w = wordFor(kind, state);
        return '<button type="button" class="v4__tok" data-tok="' + kind + '"' +
          ' aria-haspopup="listbox" aria-expanded="false"' +
          ' aria-label="' + LAB.esc(TOK_NAME[kind] + ': ' + w + ' — change') + '">' +
          LAB.esc(w) + '</button>';
      }

      function optHtml(o, curId) {
        const on = o.id === curId;
        return '<button type="button" role="option" class="v4__opt' + (on ? ' is-on' : '') + '"' +
          ' data-opt="' + LAB.esc(o.id) + '" aria-selected="' + on + '" tabindex="' + (on ? 0 : -1) + '">' +
          '<span class="v4__opt-ic" aria-hidden="true">' + LAB.icon(o.icon, 16) + '</span>' +
          '<span class="v4__opt-t">' + LAB.esc(o.label) + '</span>' +
          '<span class="v4__opt-ck" aria-hidden="true">' + LAB.icon('check', 13) + '</span>' +
          '</button>';
      }

      function popHtml(kind, state) {
        if (kind === 'chart') {
          return '<div class="v4__pop-list" role="listbox" aria-label="Chart">' +
            LAB.MODES.map(function (m) {
              return '<div class="v4__pop-group" role="group" aria-label="' + LAB.esc(m.label) + ' charts">' +
                '<span class="v4__pop-h" aria-hidden="true">' + LAB.esc(m.label) + '</span>' +
                LAB.chartsOf(m.id).map(function (c) { return optHtml(c, state.chart); }).join('') +
                '</div>';
            }).join('') + '</div>';
        }
        if (kind === 'mode') {
          return '<div class="v4__pop-list" role="listbox" aria-label="Mode">' +
            LAB.MODES.map(function (m) { return optHtml(m, state.mode); }).join('') + '</div>';
        }
        if (kind === 'period') {
          const cur = state.win ? null : state.period;
          return '<div class="v4__brush" data-brush></div>' +
            '<p class="v4__pop-win" data-win>' + LAB.esc(LAB.windowLabel(LAB.winOf(state))) + '</p>' +
            '<div class="v4__pop-list" role="listbox" aria-label="Period presets">' +
            LAB.param('period').options.map(function (o) { return optHtml(o, cur); }).join('') + '</div>';
        }
        /* carrier / resolution: a short list */
        const p = LAB.param(kind);
        return '<div class="v4__pop-list" role="listbox" aria-label="' + LAB.esc(p.label) + '">' +
          p.options.map(function (o) { return optHtml(o, state[kind]); }).join('') + '</div>';
      }

      function infoHtml(state) {
        const c = LAB.chart(state.chart);
        const m = LAB.mode(state.mode);
        return '<p class="v4__pop-t"><span class="v4__opt-ic" aria-hidden="true">' + LAB.icon(c.icon, 16) + '</span>' +
          LAB.esc(c.label) + '</p>' +
          '<p class="v4__pop-b">' + LAB.esc(m.label) + ' · ' + LAB.esc(c.blurb) + '</p>' +
          '<p class="v4__pop-stub">Stub — the shipped app explains the chart and its assumptions here.</p>';
      }

      function figsHtml(state) {
        const f = LAB.factorOf(state);
        return (LAB.KPIS[state.mode] || LAB.KPIS.energy).map(function (k) {
          const v = k.scale ? k.base * f : k.base;
          const dec = k.scale && v < 100 ? 1 : k.dec;
          return '<div class="v4__fig">' +
            '<span class="v4__fig-l">' + LAB.esc(k.label) + '</span>' +
            '<span class="v4__fig-v">' + LAB.num(v, dec) + '<span class="v4__fig-u">' + LAB.esc(k.unit) + '</span></span>' +
            '<span class="v4__fig-d">' + LAB.esc(k.delta) + '</span></div>';
        }).join('');
      }

      /* ------------------------------------------------------------- mount */

      const st0 = ctx.state;
      root.innerHTML =
        '<div class="v4">' +
        '<header class="v4__top">' +
        '<img class="v4__logo" src="assets/lux-logo.svg" alt="LUX">' +
        '<div class="v4__modes" role="tablist" aria-label="Mode">' +
        LAB.MODES.map(function (m) {
          const on = m.id === st0.mode;
          return '<button type="button" role="tab" class="v4__mtab' + (on ? ' is-on' : '') + '"' +
            ' data-mode="' + m.id + '" aria-selected="' + on + '" tabindex="' + (on ? 0 : -1) + '">' +
            LAB.esc(m.label) + '</button>';
        }).join('') +
        '</div></header>' +
        '<p class="v4__line">Showing ' + tokHtml('mode', st0) +
        '<span> — </span>' + tokHtml('chart', st0) +
        '<span>, over a </span>' + tokHtml('period', st0) +
        '<span>, for </span>' + tokHtml('carrier', st0) +
        '<span>, per </span>' + tokHtml('resolution', st0) +
        '<span>.</span>' +
        '<button type="button" class="v4__info" aria-haspopup="dialog" aria-expanded="false"' +
        ' aria-label="About this chart">' + LAB.icon('info', 16) + '</button></p>' +
        '<div class="v4__result"></div>' +
        '<button type="button" class="v4__figrow" aria-expanded="false" aria-controls="v4-figs">' +
        '<span class="v4__figrow-ic" aria-hidden="true">' + LAB.icon('chevron-right', 14) + '</span>' +
        '<span>Key figures</span></button>' +
        '<div class="v4__figs" id="v4-figs" hidden></div>' +
        '<button type="button" class="v4__calc">' +
        '<span class="v4__calc-ic" aria-hidden="true">' + LAB.icon('play', 16) + '</span>' +
        '<span class="v4__calc-t">' + LAB.esc(CALC_TEXT) + '</span></button>' +
        '<span class="v4__live" aria-live="polite"></span>' +
        '</div>';

      const modesEl = root.querySelector('.v4__modes');
      const lineEl = root.querySelector('.v4__line');
      const resultEl = root.querySelector('.v4__result');
      const figBtn = root.querySelector('.v4__figrow');
      const figsEl = root.querySelector('.v4__figs');
      const calcBtn = root.querySelector('.v4__calc');
      const calcIc = root.querySelector('.v4__calc-ic');
      const calcT = root.querySelector('.v4__calc-t');
      const liveEl = root.querySelector('.v4__live');
      const infoBtn = root.querySelector('.v4__info');

      if (LAB.tip) LAB.tip.attach(infoBtn, 'About this chart');

      /* ----------------------------------------------------------- popover */

      function currentOf(kind, state) {
        if (kind === 'period') return state.win ? null : state.period;
        return state[kind];
      }

      function applyOpt(kind, id) {
        const patch = {};
        patch[kind] = id;
        ctx.set(patch);
      }

      function position(el, token) {
        const rr = root.getBoundingClientRect();
        const tr = token.getBoundingClientRect();
        el.style.top = Math.round(tr.bottom - rr.top + 6) + 'px';
        let left = Math.round(tr.left - rr.left);
        const maxLeft = Math.round(rr.width) - el.offsetWidth - 4;
        if (left > maxLeft) left = maxLeft;
        if (left < 4) left = 4;
        el.style.left = left + 'px';
      }

      function closePop(refocus) {
        if (!pop) return;
        const p = pop;
        pop = null;
        p.token.setAttribute('aria-expanded', 'false');
        if (p.el.parentNode) p.el.parentNode.removeChild(p.el);
        if (refocus) { try { p.token.focus(); } catch (e) { /* focus best effort */ } }
      }

      function onPopKey(e) {
        if (!pop) return;
        if (e.key === 'Escape') {
          const p = pop;
          closePop(true);
          if (p.kind !== 'info') ctx.set(p.snapshot);
          e.preventDefault();
          return;
        }
        if (e.key === 'Tab') { closePop(true); e.preventDefault(); return; }
        if (e.key === 'Enter' || e.key === ' ') {
          const b = document.activeElement;
          if (b && b.hasAttribute && b.hasAttribute('data-opt')) applyOpt(pop.kind, b.dataset.opt);
          closePop(true);
          e.preventDefault();
          return;
        }
        if (pop.kind === 'info') return;
        const opts = [].slice.call(pop.el.querySelectorAll('[data-opt]'));
        if (!opts.length) return;
        const i = opts.indexOf(document.activeElement);
        let n = null;
        if (e.key === 'ArrowDown' || e.key === 'ArrowRight') n = i < 0 ? 0 : (i + 1) % opts.length;
        else if (e.key === 'ArrowUp' || e.key === 'ArrowLeft') n = i < 0 ? opts.length - 1 : (i - 1 + opts.length) % opts.length;
        else if (e.key === 'Home') n = 0;
        else if (e.key === 'End') n = opts.length - 1;
        if (n === null) return;
        e.preventDefault();
        opts[n].focus();
        /* live preview: the chart follows the arrows; Escape puts it back */
        applyOpt(pop.kind, opts[n].dataset.opt);
      }

      function onPopClick(e) {
        if (!pop) return;
        const b = e.target.closest('[data-opt]');
        if (!b) return;
        applyOpt(pop.kind, b.dataset.opt);
        closePop(true);
      }

      function wireBrush(el) {
        const wrap = el.querySelector('[data-brush]');
        if (!wrap) return;
        wrap.innerHTML = LAB.navSvg(ctx.state, { h: 40 });
        let drag = null;
        wrap.addEventListener('pointerdown', function (e) {
          const svg = wrap.querySelector('svg');
          if (!svg) return;
          drag = { d0: LAB.navDayAt(svg, e.clientX), moved: false };
          try { wrap.setPointerCapture(e.pointerId); } catch (err) { /* capture best effort */ }
          e.preventDefault();
        });
        wrap.addEventListener('pointermove', function (e) {
          if (!drag) return;
          const svg = wrap.querySelector('svg');
          if (!svg) return;
          const d = LAB.navDayAt(svg, e.clientX);
          if (Math.abs(d - drag.d0) > 0.4) drag.moved = true;
          if (drag.moved) ctx.set({ win: { d0: Math.min(drag.d0, d), d1: Math.max(drag.d0, d) } });
        });
        wrap.addEventListener('pointerup', function (e) {
          if (!drag) return;
          if (!drag.moved) {
            /* a plain click parks a week around the day under the pointer */
            const svg = wrap.querySelector('svg');
            const c = svg ? LAB.navDayAt(svg, e.clientX) : drag.d0;
            ctx.set({ win: { d0: c - 3.5, d1: c + 3.5 } });
          }
          drag = null;
        });
        wrap.addEventListener('pointercancel', function () { drag = null; });
      }

      function openPop(kind, token) {
        closePop(false);
        const state = ctx.state;
        const el = document.createElement('div');
        el.className = 'v4__pop v4__pop--' + kind;
        if (kind === 'info') {
          el.setAttribute('role', 'dialog');
          el.setAttribute('aria-label', 'About this chart');
          el.tabIndex = -1;
          el.innerHTML = infoHtml(state);
        } else {
          el.innerHTML = popHtml(kind, state);
          if (!el.querySelector('[data-opt][tabindex="0"]')) {
            const f0 = el.querySelector('[data-opt]');
            if (f0) f0.tabIndex = 0;
          }
        }
        el.addEventListener('keydown', onPopKey);
        el.addEventListener('click', onPopClick);
        root.appendChild(el);
        position(el, token);
        pop = { kind: kind, el: el, token: token, snapshot: state };
        token.setAttribute('aria-expanded', 'true');
        if (kind === 'period') wireBrush(el);
        if (kind === 'info') { el.focus(); return; }
        const f = el.querySelector('[data-opt][tabindex="0"]') || el.querySelector('[data-opt]');
        if (f) f.focus();
      }

      function togglePop(kind, token) {
        if (pop && pop.kind === kind) { closePop(true); return; }
        openPop(kind, token);
      }

      /* commit-close on any pointerdown outside the popover and its token */
      function onDocDown(e) {
        if (!pop) return;
        if (pop.el.contains(e.target) || pop.token.contains(e.target)) return;
        closePop(false);
      }
      document.addEventListener('pointerdown', onDocDown, true);

      /* ------------------------------------------------------------ events */

      modesEl.addEventListener('click', function (e) {
        const b = e.target.closest('[data-mode]');
        if (b) ctx.set({ mode: b.dataset.mode });
      });
      modesEl.addEventListener('keydown', function (e) {
        if (e.key !== 'ArrowLeft' && e.key !== 'ArrowRight') return;
        const btns = [].slice.call(modesEl.querySelectorAll('[data-mode]'));
        const i = btns.indexOf(e.target.closest('[data-mode]'));
        if (i < 0) return;
        const nb = btns[(i + (e.key === 'ArrowRight' ? 1 : btns.length - 1)) % btns.length];
        nb.focus();
        ctx.set({ mode: nb.dataset.mode });
        e.preventDefault();
      });

      lineEl.addEventListener('click', function (e) {
        const t = e.target.closest('[data-tok]');
        if (t) { togglePop(t.dataset.tok, t); return; }
        const inf = e.target.closest('.v4__info');
        if (inf) togglePop('info', inf);
      });

      figBtn.addEventListener('click', function () {
        const open = figsEl.hidden;
        figsEl.hidden = !open;
        figBtn.setAttribute('aria-expanded', String(open));
      });

      calcBtn.addEventListener('click', function () {
        clearTimeout(calcTimer);
        calcBtn.classList.add('is-done');
        calcIc.innerHTML = LAB.icon('check', 16);
        calcT.textContent = 'Calculated — result is up to date';
        liveEl.textContent = 'Year calculated — the result on screen is up to date.';
        calcTimer = setTimeout(function () {
          calcBtn.classList.remove('is-done');
          calcIc.innerHTML = LAB.icon('play', 16);
          calcT.textContent = CALC_TEXT;
        }, 1600);
      });

      /* ------------------------------------------------------------- paint */

      function paintPop(state) {
        if (!pop || pop.kind === 'info') return;
        const cur = currentOf(pop.kind, state);
        const opts = [].slice.call(pop.el.querySelectorAll('[data-opt]'));
        let any = false;
        opts.forEach(function (b) {
          const on = b.dataset.opt === cur;
          if (on) any = true;
          b.classList.toggle('is-on', on);
          b.setAttribute('aria-selected', String(on));
          b.tabIndex = on ? 0 : -1;
        });
        if (!any && opts.length) opts[0].tabIndex = 0;
        if (pop.kind === 'period') {
          const wrap = pop.el.querySelector('[data-brush]');
          if (wrap) wrap.innerHTML = LAB.navSvg(state, { h: 40 });
          const winEl = pop.el.querySelector('[data-win]');
          if (winEl) winEl.textContent = LAB.windowLabel(LAB.winOf(state));
        }
      }

      function paint(state) {
        [].forEach.call(modesEl.querySelectorAll('[data-mode]'), function (b) {
          const on = b.dataset.mode === state.mode;
          b.classList.toggle('is-on', on);
          b.setAttribute('aria-selected', String(on));
          b.tabIndex = on ? 0 : -1;
        });
        TOKS.forEach(function (k) {
          const b = lineEl.querySelector('[data-tok="' + k + '"]');
          if (!b) return;
          const w = wordFor(k, state);
          b.textContent = w;
          b.setAttribute('aria-label', TOK_NAME[k] + ': ' + w + ' — change');
        });
        LAB.paintResult(resultEl, state);
        /* the numbers panel measures the chart top off this attribute */
        const chartBox = resultEl.querySelector('.res__chart');
        if (chartBox) chartBox.setAttribute('data-main-chart', '');
        figsEl.innerHTML = figsHtml(state);
        paintPop(state);
      }

      const off = ctx.on(paint);
      paint(ctx.state);

      return {
        destroy: function () {
          clearTimeout(calcTimer);
          document.removeEventListener('pointerdown', onDocDown, true);
          if (off) off();
          closePop(false);
          if (LAB.tip) LAB.tip.detach(infoBtn);
          root.innerHTML = '';
        },
      };
    },
  };

  /* --------------------------------------------------------------- meta -- */

  window.LAB_META = window.LAB_META || {};
  window.LAB_META['v4'] = {
    num: '4',
    name: 'Sentence',
    tagline: 'The clickable sentence is the whole control surface; everything it saves goes to the biggest chart of the lab.',
    drive: 'Read the sentence, then click any dotted-underlined word to change it: chart, period, carrier and resolution each open a small popover. Arrow keys preview live, Enter commits, Escape puts everything back and returns you to the word. The three tabs top right switch mode, "Key figures" folds out six numbers, and the yellow bar computes the year.',
    period: 'One underlined word in the sentence. Its popover shows the whole model year as a strip you drag a window on (a plain click parks a week around that day), with the four presets as a list below — that list is the keyboard path. A drawn window that lands on a preset becomes that preset, and the word in the sentence always says what you are looking at.',
    cost: { clicks: 6, keys: 16 },
    why: [
      'Round 2 already printed the selection as a sentence, but only as a read-out under the controls. This variant deletes the controls and keeps the sentence: reading what is on screen and changing what is on screen become the same act, mad-libs style. That folds two mandatory cargo items — "the current selection in words" and the pickers themselves — into one 48-pixel paragraph, and it is why the column can be the compactness champion among the speaking variants.',
      'The space the sentence frees is spent deliberately on the chart: viewBox 300, the largest plot of the whole lab, with its top around 90 px — the brief asks for 240. Closed, the column measures roughly 520 px against the 720 ceiling, and closed is the honest measuring stand: the six key figures sit in a drawer that costs one click and about 140 px only when someone actually wants them, exactly as the KPI block hides in the shipped app today.',
      'The popovers carry the Zenmo brand shape (6px 6px 6px 20px), and nothing else on the column does — one wide corner means "a place where you choose". Inside them the arrows preview against the live chart, Enter commits, Escape restores the state that was there when the popover opened, and focus lands back on the word. The declared errand is honest about the price of all this folding: three settings cost six clicks and sixteen keystrokes, over the panel floors of four and eight, because every choice pays its own open-pick toll. That toll buys a column where only twelve controls stand open at rest instead of the baseline twenty-one.',
      'The five underlined words are smaller targets than buttons, which is the real risk here; each is padded to the 24-px floor and the mode tabs stay as a big-target fast lane at the top. The single yellow surface is the compute bar at the bottom — yellow is scarce in this house, and spending its one allowance on the run semantics makes "nothing computes by itself" the loudest thing on the column.',
    ],
    changed: [
      'The baseline\'s 21 standing controls collapsed into one 14-px sentence with five underlined token-buttons; twelve controls stand open at rest.',
      'Chart viewBox raised to 300 (aspect 400/300), the largest of the lab; res__head and res__kpis are hidden — the chart title lives in the sentence (with the ⓘ beside it) and the key figures in a closed-by-default drawer.',
      'The period became one word whose popover holds the year strip as a drag-brush plus the four presets as a list; windows snap to presets when they land on one.',
      'The compute act became the column\'s only yellow surface: a full-width bar at the bottom with black text, confirming briefly when clicked.',
      'The popovers are the only element carrying the brand corner (6px 6px 6px 20px); every other corner on the column is the small radius.',
    ],
    source: 'The round-2 "Showing" status sentence, promoted from read-out to the control surface itself; the popover-per-phrase pattern from mad-libs form design.',
    link: { title: 'Luke Wroblewski — Mad Libs style form increases conversion', url: 'https://lukew.com/ff/entry.asp?1007=' },
  };
})();
