/* ============================================================================
   MECHANISM S — "Facets": you BUILD the view, you do not pick it.

   Every other mechanism in this lab is a set of separate one-of-N pickers: a
   chart picker, a period picker, a carrier picker. This one is a single query
   line. The bar holds chips; the chips ARE the selection; a facet you have not
   touched sits in the bar as a ghost showing the default it is falling back to.
   Nothing is hidden and nothing has to be remembered — the whole question the
   result panel is answering is on one line, and every part of it is editable
   where it stands.

   Three decisions worth defending:

   1. MODE IS NOT A FACET. LAB.reconcile ties mode to chart, so a mode chip and
      a chart chip could contradict each other and one of them would silently
      lose. Instead the mode rides along as a read-only marker at the head of
      the bar: pick a chart and watch it follow. One less control, no conflict.

   2. THE SHEET WALKS FORWARD. After a value is chosen the sheet moves itself to
      the next facet you have NOT set yet. That is what makes the errand four
      clicks instead of eight — and it is also this mechanism's rudest habit,
      because the pane under your cursor changes without you asking. Named in
      `why`, not hidden.

   3. THE SHEET IS IN FLOW, NOT OVER THE RESULT. In a 440 px rail an overlay
      would cover the very chart you are composing. It pushes instead of covers.

   Scope: everything is drawn inside [data-mech="s"]; all styling lives behind
   that selector in s-facets.css. The only thing put on `document` is one
   pointerdown listener, and destroy() takes it back off.
   ============================================================================ */
(function () {
  'use strict';

  const LAB = window.LAB;

  /* The shared set has no plus, and "add a facet" is this mechanism's primary
     verb — so it is drawn here in model.js's family (24 box, 1.6 stroke, round
     caps, currentColor and nothing else) rather than borrowed from a glyph that
     means something different. */
  function plusSvg(px) {
    return '<svg class="lab-ic" viewBox="0 0 24 24" width="' + px + '" height="' + px + '"' +
      ' fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round"' +
      ' stroke-linejoin="round" aria-hidden="true" focusable="false">' +
      '<path d="M12 5.2v13.6M5.2 12h13.6"/></svg>';
  }

  /* Built from LAB rather than typed out, so a renamed icon or a fourth period
     option cannot leave this file quietly wrong. Chart first: it is the facet
     people change most, and the one the mode hangs off. */
  function facetList() {
    const out = [{
      id: 'chart', label: 'Chart', icon: 'grid4',
      values: LAB.CHARTS.map(function (c) {
        return { id: c.id, label: c.label, icon: c.icon, mode: c.mode };
      }),
    }];
    LAB.PARAMS.forEach(function (p) {
      out.push({
        id: p.id, label: p.label, icon: p.icon,
        values: p.options.map(function (o) { return { id: o.id, label: o.label, icon: o.icon }; }),
      });
    });
    return out;
  }

  window.LAB_MECH = window.LAB_MECH || {};
  window.LAB_MECH['s'] = {
    mount: function (root, ctx) {
      const FACETS = facetList();
      const byFacet = {};
      FACETS.forEach(function (f) { byFacet[f.id] = f; });

      /* A chip exists when the reader put it there — even if the value they put
         there happens to equal the default. `added` is that intent; the value
         test next to it catches a state arriving from anywhere else. */
      const added = Object.create(null);

      let openFacet = null;        // null = the sheet is shut
      let barIx = 0;               // roving tabindex: the bar is ONE tab stop
      let paneOpts = [];
      let paneIx = 0;
      let typeBuf = '';
      let typeTimer = 0;
      const tipped = [];           // everything handed to LAB.tip, for destroy()
      const paneTipped = [];

      function esc(s) { return LAB.esc(s); }
      function tip(el, text) {
        if (!el) return;
        if (tipped.indexOf(el) < 0) tipped.push(el);
        LAB.tip.attach(el, text);   // never `title`: its delay is the thing being beaten
      }
      function stop(e) { e.preventDefault(); e.stopPropagation(); }

      root.innerHTML =
        '<div class="s__bar" role="toolbar" aria-label="Facets">' +
        '<span class="s__mode" role="img"></span>' +
        '<button type="button" class="s__add" aria-expanded="false" aria-controls="s-sheet"' +
        ' aria-label="Add a facet"></button>' +
        FACETS.map(function (f) {
          return '<span class="s__chip" data-facet="' + f.id + '">' +
            '<button type="button" class="s__chip-main" data-facet="' + f.id + '" tabindex="-1"></button>' +
            '<button type="button" class="s__chip-x" data-remove="' + f.id + '" tabindex="-1" hidden></button>' +
            '</span>';
        }).join('') +
        '</div>' +
        '<div class="s__sheet" id="s-sheet" hidden>' +
        '<div class="s__rail" role="tablist" aria-orientation="vertical" aria-label="Which facet">' +
        FACETS.map(function (f) {
          return '<button type="button" role="tab" class="s__rail-btn" id="s-rail-' + f.id + '"' +
            ' data-rail="' + f.id + '" aria-selected="false" tabindex="-1"' +
            ' aria-label="' + esc(f.label) + '">' + LAB.icon(f.icon, 20) + '</button>';
        }).join('') +
        '</div>' +
        '<div class="s__pane" role="tabpanel"></div>' +
        '<button type="button" class="s__close" aria-label="Close"></button>' +
        '</div>';

      const bar = root.querySelector('.s__bar');
      const modeMark = root.querySelector('.s__mode');
      const addBtn = root.querySelector('.s__add');
      const sheet = root.querySelector('.s__sheet');
      const rail = root.querySelector('.s__rail');
      const pane = root.querySelector('.s__pane');
      const closeBtn = root.querySelector('.s__close');

      addBtn.innerHTML = plusSvg(20);
      tip(addBtn, 'Add a facet');
      closeBtn.innerHTML = LAB.icon('close', 16);
      tip(closeBtn, 'Close');
      FACETS.forEach(function (f) { tip(rail.querySelector('#s-rail-' + f.id), f.label); });

      /* ------------------------------------------------------------ reading */

      function valueById(f, id) {
        for (let i = 0; i < f.values.length; i++) if (f.values[i].id === id) return f.values[i];
        return f.values[0];
      }
      function isSet(f, state) {
        return added[f.id] === true || state[f.id] !== LAB.DEFAULT[f.id];
      }
      /* null when every facet has a chip: then there is nowhere left to walk to
         and the sheet must stay where it is instead of jumping back to Chart. */
      function nextUnset() {
        const st = ctx.state;
        for (let i = 0; i < FACETS.length; i++) if (!isSet(FACETS[i], st)) return FACETS[i];
        return null;
      }
      function openTarget() {
        return (nextUnset() || byFacet[(openFacet || 'chart')] || FACETS[0]).id;
      }

      /* --------------------------------------------------------- the bar --- */

      function barItems() {
        return [].slice.call(bar.querySelectorAll('button')).filter(function (b) { return !b.hidden; });
      }
      /* One tab stop for the whole bar, arrows inside it — otherwise a reader
         with nine chips would Tab nine times to reach the result below. */
      function roveBar(ix, focusIt) {
        const items = barItems();
        if (!items.length) return;
        barIx = Math.max(0, Math.min(ix, items.length - 1));
        items.forEach(function (b, i) { b.tabIndex = i === barIx ? 0 : -1; });
        if (focusIt) items[barIx].focus();
      }

      function paint(state) {
        const m = LAB.mode(state.mode);
        modeMark.innerHTML = LAB.icon(m.icon, 18);
        modeMark.setAttribute('aria-label', m.label);
        tip(modeMark, m.label + ' — follows the chart');

        FACETS.forEach(function (f) {
          const wrap = root.querySelector('.s__chip[data-facet="' + f.id + '"]');
          const main = wrap.querySelector('.s__chip-main');
          const x = wrap.querySelector('.s__chip-x');
          const on = isSet(f, state);
          const v = valueById(f, state[f.id]);
          const word = f.label + ': ' + v.label + (on ? '' : ' (default)');

          main.innerHTML = LAB.icon(v.icon, 20);
          main.setAttribute('aria-label', word);
          tip(main, word);
          wrap.classList.toggle('is-ghost', !on);

          x.innerHTML = LAB.icon('close', 14);
          x.setAttribute('aria-label', 'Remove ' + f.label);
          tip(x, 'Remove ' + f.label + ', back to ' + valueById(f, LAB.DEFAULT[f.id]).label);
          x.hidden = !on;

          const railBtn = rail.querySelector('#s-rail-' + f.id);
          const sel = f.id === openFacet;
          railBtn.classList.toggle('is-set', on);
          railBtn.classList.toggle('is-on', sel);
          railBtn.setAttribute('aria-selected', String(sel));
          railBtn.tabIndex = sel ? 0 : -1;
        });

        [].forEach.call(pane.querySelectorAll('button[data-val]'), function (b) {
          const on = b.dataset.val === state[b.dataset.facet];
          b.classList.toggle('is-on', on);
          b.setAttribute('aria-selected', String(on));
        });

        roveBar(barIx, false);      // a chip's ✕ appearing must not leave two tab stops
      }

      /* -------------------------------------------------------- the sheet --- */

      function buildPane() {
        /* A new list starts a new search. Without this the buffer leaks across
           the sheet's own walk forward: type "s" for Storage, then "w" for
           Winter week in the pane that opens next, and the search is for "sw". */
        clearTimeout(typeTimer);
        typeBuf = '';
        paneTipped.forEach(function (el) { LAB.tip.detach(el); });
        paneTipped.length = 0;
        const f = byFacet[openFacet];
        if (!f) { pane.innerHTML = ''; paneOpts = []; return; }

        /* The nine charts are laid out in their three mode groups, each row led
           by that mode's icon. It is the only place the mode structure is shown
           at all, and it costs no control to show it. */
        const rows = f.id === 'chart'
          ? LAB.MODES.map(function (m) {
            return { mark: m, items: f.values.filter(function (v) { return v.mode === m.id; }) };
          })
          : [{ mark: null, items: f.values }];

        pane.setAttribute('aria-labelledby', 's-rail-' + f.id);
        pane.innerHTML = '<div class="s__list" role="listbox" aria-label="' + esc(f.label) + '">' +
          rows.map(function (r) {
            return '<div class="s__row" role="presentation">' +
              (r.mark ? '<span class="s__rowmark" aria-hidden="true">' + LAB.icon(r.mark.icon, 16) + '</span>' : '') +
              r.items.map(function (v) {
                return '<button type="button" role="option" class="s__opt" tabindex="-1"' +
                  ' data-facet="' + f.id + '" data-val="' + esc(v.id) + '" aria-selected="false"' +
                  ' aria-label="' + esc(v.label) + '">' + LAB.icon(v.icon, 20) + '</button>';
              }).join('') + '</div>';
          }).join('') + '</div>';

        paneOpts = [].slice.call(pane.querySelectorAll('button[data-val]'));
        paneOpts.forEach(function (b) {
          const v = valueById(f, b.dataset.val);
          LAB.tip.attach(b, v.label);
          paneTipped.push(b);
        });
      }

      function rovePane(ix, focusIt) {
        if (!paneOpts.length) return;
        const n = paneOpts.length;
        paneIx = ((ix % n) + n) % n;
        paneOpts.forEach(function (b, i) { b.tabIndex = i === paneIx ? 0 : -1; });
        if (focusIt) paneOpts[paneIx].focus();
      }

      function showPane(facetId, focusValue) {
        openFacet = facetId;
        sheet.hidden = false;
        addBtn.setAttribute('aria-expanded', 'true');
        buildPane();
        paint(ctx.state);
        const st = ctx.state;
        let ix = 0;
        paneOpts.forEach(function (b, i) { if (b.dataset.val === st[facetId]) ix = i; });
        rovePane(ix, !!focusValue);
      }

      function closeSheet(focusAdd) {
        openFacet = null;
        sheet.hidden = true;
        addBtn.setAttribute('aria-expanded', 'false');
        paint(ctx.state);
        if (focusAdd) roveBar(0, true);      // the + is always bar item 0
      }

      /* ------------------------------------------------------- the actions --- */

      function choose(facetId, valId) {
        added[facetId] = true;
        const patch = {};
        patch[facetId] = valId;
        ctx.set(patch);                       // paint() runs from ctx.on, synchronously
        const nxt = nextUnset();
        if (nxt && nxt.id !== facetId) {
          showPane(nxt.id, true);             // walk on to what has not been said yet
        } else {
          let ix = paneIx;
          paneOpts.forEach(function (b, i) { if (b.dataset.val === valId) ix = i; });
          rovePane(ix, true);
        }
      }

      function removeFacet(facetId) {
        delete added[facetId];
        const patch = {};
        patch[facetId] = LAB.DEFAULT[facetId];
        ctx.set(patch);
        /* The ✕ that was just pressed no longer exists, so focus would fall to
           <body>. Put it on the ghost that took its place. */
        const main = root.querySelector('.s__chip-main[data-facet="' + facetId + '"]');
        const ix = barItems().indexOf(main);
        if (ix >= 0) roveBar(ix, true);
      }

      function typeAhead(ch) {
        const f = byFacet[openFacet];
        if (!f || !paneOpts.length) return;
        clearTimeout(typeTimer);
        typeBuf += ch.toLowerCase();
        typeTimer = setTimeout(function () { typeBuf = ''; }, 700);
        /* A single letter walks through the matches; two or more letters filter
           from where you stand, the way any listbox does. */
        const start = typeBuf.length === 1 ? paneIx + 1 : paneIx;
        for (let k = 0; k < paneOpts.length; k++) {
          const i = (start + k) % paneOpts.length;
          const v = valueById(f, paneOpts[i].dataset.val);
          if (v && v.label.toLowerCase().indexOf(typeBuf) === 0) { rovePane(i, true); return; }
        }
      }

      /* -------------------------------------------------------- the wiring --- */

      function onClick(e) {
        const x = e.target.closest('.s__chip-x');
        if (x) { removeFacet(x.dataset.remove); return; }

        const main = e.target.closest('.s__chip-main');
        if (main) {
          if (openFacet === main.dataset.facet) closeSheet(false);
          else showPane(main.dataset.facet, true);
          return;
        }
        if (e.target.closest('.s__add')) {
          if (openFacet) closeSheet(true);
          else showPane(openTarget(), true);
          return;
        }
        const railBtn = e.target.closest('.s__rail-btn');
        if (railBtn) { showPane(railBtn.dataset.rail, false); railBtn.focus(); return; }

        const opt = e.target.closest('button[data-val]');
        if (opt) { choose(opt.dataset.facet, opt.dataset.val); return; }

        if (e.target.closest('.s__close')) { closeSheet(true); }
      }

      function onKey(e) {
        if (e.metaKey || e.ctrlKey || e.altKey) return;

        if (e.key === 'Escape') {
          if (openFacet) { closeSheet(true); stop(e); }
          return;
        }

        /* Enter and Space are deliberately not handled anywhere below: these are
           real <button>s, so the browser turns both into a click and onClick
           does the work once. Handling them here too would set twice. */

        if (pane.contains(e.target)) {
          if (e.key === 'ArrowRight' || e.key === 'ArrowDown') { rovePane(paneIx + 1, true); stop(e); return; }
          if (e.key === 'ArrowLeft' || e.key === 'ArrowUp') { rovePane(paneIx - 1, true); stop(e); return; }
          if (e.key === 'Home') { rovePane(0, true); stop(e); return; }
          if (e.key === 'End') { rovePane(paneOpts.length - 1, true); stop(e); return; }
          /* Every printable key is swallowed while the sheet has focus, matched
             or not: the lab's own T/A/D/C/N shortcuts live on `document`, and
             typing "d" for Duration curve would otherwise re-render the whole
             card out from under the reader. A focused widget owns its letters. */
          if (e.key.length === 1 && e.key !== ' ') { typeAhead(e.key); stop(e); return; }
          return;
        }

        if (rail.contains(e.target)) {
          const btns = [].slice.call(rail.querySelectorAll('button'));
          const cur = btns.indexOf(e.target.closest('button'));
          if (cur < 0) return;
          if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
            const nx = e.key === 'ArrowDown' ? (cur + 1) % btns.length : (cur - 1 + btns.length) % btns.length;
            showPane(btns[nx].dataset.rail, false);
            rail.querySelector('#s-rail-' + btns[nx].dataset.rail).focus();
            stop(e); return;
          }
          if (e.key === 'ArrowRight') { rovePane(paneIx, true); stop(e); return; }
          return;
        }

        if (bar.contains(e.target)) {
          const items = barItems();
          const cur = items.indexOf(e.target.closest('button'));
          if (cur < 0) return;
          if (e.key === 'ArrowRight' || e.key === 'ArrowDown') { roveBar((cur + 1) % items.length, true); stop(e); return; }
          if (e.key === 'ArrowLeft' || e.key === 'ArrowUp') { roveBar((cur - 1 + items.length) % items.length, true); stop(e); return; }
          if (e.key === 'Home') { roveBar(0, true); stop(e); return; }
          if (e.key === 'End') { roveBar(items.length - 1, true); stop(e); return; }
          /* Delete on a chip is how every filter bar in the world drops one. */
          if (e.key === 'Delete' || e.key === 'Backspace') {
            /* Anywhere on the chip, not only on the ✕: by the time a reader
               reaches for Delete they mean the chip, not one half of it. */
            const wrap = e.target.closest('.s__chip');
            if (wrap && !wrap.classList.contains('is-ghost')) { removeFacet(wrap.dataset.facet); stop(e); }
          }
        }
      }

      /* Clicking away shuts the sheet — the one listener this mechanism puts
         outside its own root, and destroy() takes it back off. */
      function onDocDown(e) {
        if (!openFacet) return;
        if (root.contains(e.target)) return;
        closeSheet(false);
      }

      root.addEventListener('click', onClick);
      root.addEventListener('keydown', onKey);
      document.addEventListener('pointerdown', onDocDown);
      const off = ctx.on(paint);
      paint(ctx.state);
      roveBar(0, false);

      return {
        destroy: function () {
          root.removeEventListener('click', onClick);
          root.removeEventListener('keydown', onKey);
          document.removeEventListener('pointerdown', onDocDown);
          clearTimeout(typeTimer);
          if (off) off();
          tipped.forEach(function (el) { LAB.tip.detach(el); });
          paneTipped.forEach(function (el) { LAB.tip.detach(el); });
          tipped.length = 0;
          paneTipped.length = 0;
          paneOpts = [];
          root.innerHTML = '';
        },
      };
    },
  };

  window.LAB_META = window.LAB_META || {};
  window.LAB_META['s'] = {
    letter: 'S',
    name: 'Facets',
    tagline: 'A chip bar you add to: the chips are the query, and each ghost shows its default.',
    drive: 'Press + and pick an icon and it becomes a chip in the bar; press a chip to change it, ' +
      'press its ✕ to drop that facet back to the default its ghost was showing.',
    cost: { clicks: 4, keys: 8 },
    why: [
      'This is the only one of the eleven where the selection is put together rather than picked. ' +
      'Everywhere else you visit three separate one-of-N controls and each of them forgets the other two. ' +
      'Here there is one line, it holds the whole question, and order does not matter: a chart chip, a ' +
      'period chip and a carrier chip sit side by side and any of them can be changed or thrown away ' +
      'where it stands.',

      'It bets on a reader who already knows this pattern from somewhere else — the filter bar in Jira, ' +
      'Linear, GitHub search, or any web shop with facets down the left. That reader gets three things ' +
      'the row of buttons cannot give: a query that is visible in one glance, a way to see what is still ' +
      'at its default without clicking anything (the ghost chips), and one undo per facet that never ' +
      'touches the rest.',

      'The price is a step of indirection. Nothing is one click away any more — every change goes ' +
      'through the sheet, so where the baseline reaches Storage in one click, this needs two. The ' +
      'sheet also walks itself forward to the next facet you have not set, which is what keeps the ' +
      'errand down to four clicks but means the pane under your cursor changes without being asked. ' +
      'And the whole idea leans on a reader understanding that an empty bar is not "nothing selected" ' +
      'but "everything at its default" — the ghosts are there to say so, and they may not be enough.',

      'It is also the mechanism that fails worst if the icons fail. A chip is nothing but an icon, so a ' +
      'reader who cannot tell the snowflake from the sun is reading a query they cannot check.',
    ],
    changed: [
      'The six-plus-three chart split is gone: all nine live in one sheet, grouped into their three modes ' +
      'by a small mode icon at the head of each row rather than by a row limit inherited from the old tool.',
      'The mode tabs are gone as a control. Mode follows the chart, so it rides at the head of the bar as a ' +
      'read-only marker that visibly moves when the chart chip changes.',
      'At rest exactly 5 controls stand open — the + and four ghost chips — against the baseline\'s 22, ' +
      'and every one of the five is an icon.',
      'Every facet has an explicit undo: a ✕ on its chip returns exactly that one facet to its default and ' +
      'leaves the other three alone. The row of buttons has no way to say "never mind this one".',
      'Keyboard: the whole bar is a single Tab stop with arrows inside it, and inside the sheet a letter ' +
      'jumps to the value that starts with it — s for Storage, w for Winter week.',
    ],
    source: 'Filter bars as they work in Jira, Linear and GitHub search, where a query is assembled out of ' +
      'removable chips rather than chosen from a fixed set of dropdowns, plus the faceted-search literature ' +
      'behind them (Hearst and others), which is about narrowing a result set along several independent ' +
      'dimensions at once.',
    link: {
      title: 'Nielsen Norman Group — Filters vs. facets: definitions',
      url: 'https://www.nngroup.com/articles/filters-vs-facets/',
    },
  };
})();
