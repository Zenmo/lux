/* ============================================================================
   MECHANISM 0 — "Now": the way the app picks a chart today.

   The control group. Every icon mechanism (K–T) is judged against this, so it is
   reproduced faithfully rather than improved:

     - three MODE tabs, in words
     - a row of SIX chart buttons, with the remaining THREE pushed onto a second,
       indented row. That split is not a design idea: it is a leftover from the
       tool this screen replaces, which could not fit more than six in a row.
       Getting rid of it is part of why this page exists.
     - three rows of PARAMETER radios, in words, each row with its name in front

   Words, not icons — deliberately. This file is the thing icons are being
   judged against, so putting icons in it would delete the comparison.

   Scope: everything it draws lives under [data-mech="now"]; all of its CSS is in
   now.css behind that same selector. It writes nothing outside these two files.
   ============================================================================ */
(function () {
  'use strict';

  const LAB = window.LAB;
  const SLOT_ORDER = ['profiles', 'totals', 'grid', 'flows', 'storage', 'balance',
    'devices', 'simultaneity', 'duration'];

  function chartsInShippedOrder() {
    return SLOT_ORDER.map(function (id) { return LAB.chart(id); });
  }

  function segHtml(name, items, currentId, small) {
    return '<div class="now__seg' + (small ? ' now__seg--sm' : '') + '" role="tablist" aria-label="' + LAB.esc(name) + '">' +
      items.map(function (it) {
        const on = it.id === currentId;
        return '<button type="button" role="tab" class="now__seg-btn' + (on ? ' is-on' : '') + '"' +
          ' data-pick="' + LAB.esc(it.id) + '" aria-selected="' + on + '" tabindex="' + (on ? '0' : '-1') + '">' +
          '<span class="now__seg-label">' + LAB.esc(it.label) + '</span></button>';
      }).join('') + '</div>';
  }

  window.LAB_MECH = window.LAB_MECH || {};
  window.LAB_MECH['now'] = {
    mount: function (root, ctx) {
      const charts = chartsInShippedOrder();
      const firstSix = charts.slice(0, 6);
      const lastThree = charts.slice(6);
      const st = ctx.state;

      root.innerHTML =
        '<div class="now__tabbar" role="tablist" aria-label="Result group">' +
        LAB.MODES.map(function (m) {
          const on = m.id === st.mode;
          return '<button type="button" role="tab" class="now__tab' + (on ? ' is-on' : '') + '"' +
            ' data-mode="' + m.id + '" aria-selected="' + on + '" tabindex="' + (on ? '0' : '-1') + '">' +
            '<span class="now__tab-label">' + LAB.esc(m.label) + '</span></button>';
        }).join('') +
        '</div>' +
        '<div class="now__card">' +
        '<div class="now__band" data-group="chart">' + segHtml('Chart', firstSix, st.chart) + '</div>' +
        '<div class="now__band now__band--overflow" data-group="chart">' + segHtml('More charts', lastThree, st.chart, true) + '</div>' +
        '<div class="now__radios">' +
        LAB.PARAMS.map(function (p) {
          return '<div class="now__radiorow" data-group="' + p.id + '">' +
            '<span class="now__radiolabel" id="now-lbl-' + p.id + '">' + LAB.esc(p.label) + '</span>' +
            segHtml(p.label, p.options, st[p.id], true) + '</div>';
        }).join('') +
        '</div></div>';

      function onClick(e) {
        const modeBtn = e.target.closest('button[data-mode]');
        if (modeBtn) { ctx.set({ mode: modeBtn.dataset.mode }); return; }
        const btn = e.target.closest('button[data-pick]');
        if (!btn) return;
        const group = btn.closest('[data-group]').dataset.group;
        const patch = {};
        patch[group] = btn.dataset.pick;
        ctx.set(patch);
      }

      /* Arrow keys inside one row, the way a tablist is supposed to behave. */
      function onKey(e) {
        if (e.key !== 'ArrowLeft' && e.key !== 'ArrowRight') return;
        const btn = e.target.closest('button[data-pick], button[data-mode]');
        if (!btn) return;
        const row = [].slice.call(btn.parentElement.querySelectorAll('button'));
        const i = row.indexOf(btn);
        const next = row[(i + (e.key === 'ArrowRight' ? 1 : row.length - 1)) % row.length];
        if (next) { next.focus(); next.click(); }
        e.preventDefault();
      }

      function paint(state) {
        [].forEach.call(root.querySelectorAll('button[data-mode]'), function (b) {
          const on = b.dataset.mode === state.mode;
          b.classList.toggle('is-on', on);
          b.setAttribute('aria-selected', String(on));
          b.tabIndex = on ? 0 : -1;
        });
        [].forEach.call(root.querySelectorAll('[data-group]'), function (g) {
          const key = g.dataset.group;
          [].forEach.call(g.querySelectorAll('button[data-pick]'), function (b) {
            const on = b.dataset.pick === state[key];
            b.classList.toggle('is-on', on);
            b.setAttribute('aria-selected', String(on));
            b.tabIndex = on ? 0 : -1;
          });
        });
      }

      root.addEventListener('click', onClick);
      root.addEventListener('keydown', onKey);
      const off = ctx.on(paint);
      paint(ctx.state);

      return {
        destroy: function () {
          root.removeEventListener('click', onClick);
          root.removeEventListener('keydown', onKey);
          if (off) off();
          root.innerHTML = '';
        },
      };
    },
  };

  window.LAB_META = window.LAB_META || {};
  window.LAB_META['now'] = {
    letter: '0',
    name: 'Now',
    tagline: 'The screen as it is today: words, a row of six, and a second row for the leftovers.',
    drive: 'Click a word. Every choice is already on screen; nothing opens, nothing hides.',
    cost: { clicks: 3, keys: 21 },
    why: [
      'It is here so that "leave it alone" can win. For a block that keeps being argued about, a live baseline is the cheapest honest answer, and it costs nothing to keep.',
      'It is also the only one of the eleven that uses words on every control. That is the whole comparison: everything K–T asks you to read a shape instead, and the price of that is a tooltip you have to wait for.',
      'Its weakness is not ugliness, it is volume: 21 controls stand open at once, and the eye has to scan a paragraph of nouns to find one word.',
    ],
    changed: [
      'Nothing. This is a transcription of the shipped control block, mapped onto the lab classes.',
      'One honest difference: here the mode tabs and the chart buttons are wired to the same state, so switching mode moves the chart to that mode\'s first chart. The shipped screen keeps all nine visible under every mode.',
      'The second, indented row of three is reproduced on purpose — it is the leftover row limit from the tool this screen replaces.',
    ],
    source: 'The LUX2 results panel as it ships today (frontend/src/lib/components/ResultsPanel.svelte), plus the segmented control from lux-components.css.',
    link: { title: 'Nielsen Norman Group — visible controls versus hidden ones', url: 'https://www.nngroup.com/articles/visibility-system-status/' },
  };
})();
