/* ============================================================================
   MECHANISM K — "Palette": you type at it, you do not point at it.

   The bet: the reason the shipped panel needs twenty-one visible controls is
   that pointing needs a target for every choice. Typing does not. So the whole
   control block collapses to ONE field, and every choice there is — nine
   charts, three modes, ten parameter values — lives on a single ranked plane
   behind it. Twenty-two targets become one.

   Three consequences that shape everything below:

   1. THE PLANE IS FLAT. A chart, a mode and a period sit in the same list and
      compete on the same score. "wi" reaches Winter week without you first
      knowing that Winter week is a "period"; the plane is what removes the
      six-plus-three row split, because a list has no row limit.
   2. WORDS ARE ALLOWED IN THE LIST, AND NOWHERE ELSE. Typing is the point, so
      the list must show what you are typing at. Everything OUTSIDE the list —
      the resting field, the state strip under it — is icon only, which is the
      round's rule and also the honest picture of what you look at 95 % of the
      time: a field and five icons.
   3. APPLY DOES NOT CLOSE. Enter (or a click) applies the row, clears the
      field and leaves the palette standing, because the errand this lab
      measures is three choices, not one. Closing after each would triple the
      cost of the thing it is meant to be good at.

   Scope: everything is drawn inside [data-mech="k"], all CSS is in
   k-palette.css behind that same selector, and the only listener outside this
   root is the document-level "/" key, removed again in destroy().
   ============================================================================ */
(function () {
  'use strict';

  const LAB = window.LAB;

  /* The order the empty palette shows its groups in. Charts first: it is the
     choice a reader comes here to make, the other four only qualify it. */
  const GROUPS = ['Charts', 'View', 'Period', 'Carrier', 'Resolution'];

  /* What "most used" is seeded with before the reader has used anything. These
     are the DEFAULT selection's neighbours on purpose — seeding it with the
     errand this lab measures would have flattered the click count. */
  const SEED = ['chart:profiles', 'chart:totals', 'chart:grid', 'period:year', 'carrier:elec'];

  const RECENT_MAX = 5;

  /* ---------------------------------------------------------------- the plane */
  /* Every choice in the model as one flat row: same shape, same fields, so the
     ranker never has to know whether it is looking at a chart or a resolution. */
  function buildPlane() {
    const out = [];
    LAB.CHARTS.forEach(function (c) {
      out.push({
        key: 'chart:' + c.id, group: 'Charts', kind: 'Chart',
        label: c.label, icon: c.icon, patch: { chart: c.id },
        isOn: function (s) { return s.chart === c.id; },
      });
    });
    LAB.MODES.forEach(function (m) {
      out.push({
        key: 'mode:' + m.id, group: 'View', kind: 'View',
        label: m.label, icon: m.icon, patch: { mode: m.id },
        isOn: function (s) { return s.mode === m.id; },
      });
    });
    LAB.PARAMS.forEach(function (p) {
      p.options.forEach(function (o) {
        const patch = {};
        patch[p.id] = o.id;
        out.push({
          key: p.id + ':' + o.id, group: p.label, kind: p.label,
          label: o.label, icon: o.icon, patch: patch,
          isOn: function (s) { return s[p.id] === o.id; },
        });
      });
    });
    return out;
  }

  /* ---------------------------------------------------------------- the rank */
  /* A subsequence match, scored the way a command palette has to score to feel
     right: the start of the word beats the middle of it, letters that follow
     each other beat letters scattered through the label, and a short label
     beats a long one at equal quality. That is the whole reason "st" puts
     Storage above Sustainability and Simultaneity, which all three contain it. */
  function score(hay, needle) {
    const h = hay.toLowerCase();
    const n = needle.toLowerCase();
    let from = 0, prev = -2, total = 0;
    for (let i = 0; i < n.length; i++) {
      const c = n.charAt(i);
      let at = -1;
      for (let j = from; j < h.length; j++) {
        if (h.charAt(j) === c) { at = j; break; }
      }
      if (at < 0) return -1;                       // a letter missing = no match at all
      let pt = 10;
      if (at === prev + 1) pt += 14;               // ran on from the previous letter
      if (at === 0) pt += 22;                      // the very first letter of the label
      else if (/[\s\-]/.test(h.charAt(at - 1))) pt += 12;   // the start of a later word
      pt -= Math.min(8, at - prev - 1);            // every skipped letter costs
      total += pt;
      prev = at;
      from = at + 1;
    }
    return total - h.length * 0.15;
  }

  /* One token scores an item against its own word first; only if that fails
     does the group name count, at a discount. So "period" lists all four
     periods, but never outranks a real hit on a word. */
  function scoreItem(item, token) {
    const direct = score(item.label, token);
    if (direct >= 0) return direct;
    const viaGroup = score(item.group + ' ' + item.label, token);
    return viaGroup < 0 ? -1 : viaGroup * 0.55;
  }

  /* Several tokens are OR, not AND, and each item keeps its best one. That is
     what makes "wi he" return Winter week AND Heat in one list instead of
     returning nothing, which an AND filter would. */
  function rank(plane, query) {
    const tokens = query.trim().split(/\s+/).filter(Boolean);
    if (!tokens.length) return null;
    const hits = [];
    plane.forEach(function (item, ix) {
      let best = -1;
      tokens.forEach(function (t) {
        const s = scoreItem(item, t);
        if (s > best) best = s;
      });
      if (best >= 0) hits.push({ item: item, s: best, ix: ix });
    });
    hits.sort(function (a, b) { return b.s - a.s || a.ix - b.ix; });
    return hits.map(function (h) { return h.item; });
  }

  window.LAB_MECH = window.LAB_MECH || {};
  window.LAB_MECH['k'] = {
    mount: function (root, ctx) {
      const plane = buildPlane();
      const byKey = {};
      plane.forEach(function (it) { byKey[it.key] = it; });

      const recent = SEED.slice();
      let open = false;
      let rows = [];          // the <li role="option"> nodes currently drawn
      let active = 0;
      const tipped = [];      // everything LAB.tip is attached to, for destroy()

      root.innerHTML =
        '<div class="k__wrap">' +
        '<div class="k__field">' +
        '<span class="k__field-ic" aria-hidden="true">' + LAB.icon('search', 20) + '</span>' +
        '<input class="k__input" id="k-input" type="text" autocomplete="off" spellcheck="false"' +
        ' role="combobox" aria-expanded="false" aria-controls="k-list" aria-haspopup="listbox"' +
        ' aria-autocomplete="list"' +
        ' aria-label="Type to choose a chart, a view, a period, a carrier or a resolution">' +
        '<span class="k__key" aria-hidden="true">/</span>' +
        '</div>' +
        '<div class="k__pop" hidden>' +
        '<ul class="k__list" id="k-list" role="listbox"' +
        ' aria-label="Everything you can choose"></ul>' +
        '<div class="k__foot" aria-hidden="true">' +
        '<span><b>↑↓</b> move</span><span><b>⏎</b> apply</span><span><b>esc</b> close</span>' +
        '</div>' +
        '</div>' +
        '<div class="k__now" aria-hidden="true"></div>' +
        '</div>';

      const input = root.querySelector('.k__input');
      const pop = root.querySelector('.k__pop');
      const list = root.querySelector('.k__list');
      const now = root.querySelector('.k__now');

      /* The field is an icon control like any other, so it carries the fast
         tooltip. It is attached BEFORE the focus handler below on purpose:
         listeners fire in the order they were added, so the tooltip's
         show-on-focus runs first and the handler can hide it again — otherwise
         the word would land on top of the list it just opened. */
      LAB.tip.attach(input, 'Type to choose — or press /');
      tipped.push(input);

      /* ------------------------------------------------------------ drawing */

      function rowHtml(item, state, i) {
        const on = item.isOn(state);
        return '<li class="k__row' + (on ? ' is-on' : '') + '" role="option" id="k-o' + i + '"' +
          ' data-key="' + LAB.esc(item.key) + '" aria-selected="false"' +
          ' aria-label="' + LAB.esc(item.label + ', ' + item.kind + (on ? ', current' : '')) + '">' +
          '<span class="k__row-ic" aria-hidden="true">' + LAB.icon(item.icon, 18) + '</span>' +
          '<span class="k__row-label">' + LAB.esc(item.label) + '</span>' +
          '<span class="k__row-kind">' + LAB.esc(item.kind) + '</span>' +
          '<span class="k__row-check" aria-hidden="true">' + (on ? LAB.icon('check', 14) : '') + '</span>' +
          '</li>';
      }

      function headHtml(text) {
        return '<li class="k__head" role="presentation">' + LAB.esc(text) + '</li>';
      }

      function drawList() {
        const state = ctx.state;
        const q = input.value;
        const ranked = rank(plane, q);
        let html = '';
        let i = 0;

        if (ranked === null) {
          /* Empty and untouched: the shortlist first, then everything else,
             grouped. Both are needed — the shortlist is what a returning
             reader wants, the full plane is what a first-time reader needs to
             discover that the field even has an inventory. */
          const short = recent.map(function (k) { return byKey[k]; }).filter(Boolean).slice(0, RECENT_MAX);
          if (short.length) {
            html += headHtml('Most used');
            short.forEach(function (it) { html += rowHtml(it, state, i++); });
          }
          GROUPS.forEach(function (g) {
            const items = plane.filter(function (it) { return it.group === g; });
            if (!items.length) return;
            html += headHtml(g);
            items.forEach(function (it) { html += rowHtml(it, state, i++); });
          });
        } else if (!ranked.length) {
          html = '<li class="k__none" role="presentation">Nothing matches that.</li>';
        } else {
          ranked.forEach(function (it) { html += rowHtml(it, state, i++); });
        }

        list.innerHTML = html;
        rows = [].slice.call(list.querySelectorAll('.k__row'));
        setActive(0);
      }

      /* The state strip: what is selected right now, in icons, permanently
         under the field. Not controls — the lab already prints the sentence in
         words below, and these carry the fast tooltip for the hover reading.
         They are what keeps an icon-only field from being a black box. */
      function drawNow(state) {
        tipped.slice(1).forEach(function (el) { LAB.tip.detach(el); });
        tipped.length = 1;
        const parts = [
          { icon: LAB.mode(state.mode).icon, word: LAB.mode(state.mode).label },
          { icon: LAB.chart(state.chart).icon, word: LAB.chart(state.chart).label },
          { sep: true },
        ];
        LAB.PARAMS.forEach(function (p) {
          const o = LAB.option(p.id, state[p.id]);
          parts.push({ icon: o.icon, word: p.label + ': ' + o.label });
        });
        now.innerHTML = parts.map(function (p) {
          if (p.sep) return '<span class="k__now-sep"></span>';
          return '<span class="k__now-ic">' + LAB.icon(p.icon, 18) + '</span>';
        }).join('');
        const icons = [].slice.call(now.querySelectorAll('.k__now-ic'));
        const words = parts.filter(function (p) { return !p.sep; });
        icons.forEach(function (el, ix) {
          LAB.tip.attach(el, words[ix].word);
          tipped.push(el);
        });
      }

      /* --------------------------------------------------------- the cursor */

      function setActive(i) {
        if (!rows.length) { active = 0; input.removeAttribute('aria-activedescendant'); return; }
        active = (i + rows.length) % rows.length;
        rows.forEach(function (r, ix) {
          const on = ix === active;
          r.classList.toggle('is-active', on);
          r.setAttribute('aria-selected', String(on));
        });
        input.setAttribute('aria-activedescendant', rows[active].id);
        /* Scrolled by hand rather than by scrollIntoView: that method scrolls
           the PAGE as well when the palette sits low in the column. */
        const el = rows[active];
        const top = el.offsetTop;
        const bottom = top + el.offsetHeight;
        if (top < list.scrollTop) list.scrollTop = top;
        else if (bottom > list.scrollTop + list.clientHeight) list.scrollTop = bottom - list.clientHeight;
      }

      /* ------------------------------------------------------ open and close */

      function openPop() {
        if (open) return;
        open = true;
        pop.hidden = false;
        input.setAttribute('aria-expanded', 'true');
        drawList();
      }

      function closePop() {
        if (!open) return;
        open = false;
        pop.hidden = true;
        input.setAttribute('aria-expanded', 'false');
        input.removeAttribute('aria-activedescendant');
        rows = [];
      }

      function apply(key) {
        const item = byKey[key];
        if (!item) return;
        const i = recent.indexOf(key);
        if (i >= 0) recent.splice(i, 1);
        recent.unshift(key);
        if (recent.length > RECENT_MAX + 3) recent.length = RECENT_MAX + 3;
        input.value = '';
        ctx.set(item.patch);      // paint() below redraws the list and the strip
        input.focus();
      }

      /* ------------------------------------------------------------ handlers */

      function onFocus() {
        openPop();
        /* See the attach() comment: kill the focus tooltip so the word does not
           sit on top of the first two rows. Hover still shows it. */
        LAB.tip.hide();
      }

      function onBlur() { closePop(); }

      function onInput() {
        if (!open) openPop();
        else drawList();
      }

      function onKey(e) {
        if (e.key === 'ArrowDown') {
          if (!open) { openPop(); } else { setActive(active + 1); }
          e.preventDefault();
        } else if (e.key === 'ArrowUp') {
          if (!open) { openPop(); } else { setActive(active - 1); }
          e.preventDefault();
        } else if (e.key === 'Enter') {
          if (open && rows[active]) apply(rows[active].dataset.key);
          e.preventDefault();
        } else if (e.key === 'Escape') {
          if (open) { closePop(); e.preventDefault(); }
        }
      }

      /* mousedown, not click: the default action of pressing on a list row is
         to take focus off the input, which would close the palette before the
         click ever arrives. */
      function onListDown(e) {
        const row = e.target.closest('.k__row');
        if (row) e.preventDefault();
      }
      function onListClick(e) {
        const row = e.target.closest('.k__row');
        if (row) apply(row.dataset.key);
      }
      function onListOver(e) {
        const row = e.target.closest('.k__row');
        if (row) setActive(rows.indexOf(row));
      }

      /* The one listener outside this root. "/" is the palette convention and
         the only thing that makes the keyboard cost bearable — without it a
         cold keyboard needs a run of Tabs through the lab chrome first.
         It only claims the key when no OTHER mechanism has the focus: in the
         "all eleven" view every card is mounted at once, so an unguarded "/"
         would yank a reader out of L or T and into this search field. */
      function onDocKey(e) {
        if (e.key !== '/' || e.metaKey || e.ctrlKey || e.altKey) return;
        const t = e.target;
        if (t && (/^(INPUT|TEXTAREA|SELECT)$/.test(t.tagName) || t.isContentEditable)) return;
        const dlg = document.getElementById('lab-pop');
        if (dlg && !dlg.hidden) return;            // the why popup owns the keyboard
        const a = document.activeElement;
        if (a && a.closest && a.closest('[data-mech]') && !root.contains(a)) return;
        input.focus();
        e.preventDefault();
      }

      function paint(state) {
        drawNow(state);
        if (open) drawList();
      }

      input.addEventListener('focus', onFocus);
      input.addEventListener('blur', onBlur);
      input.addEventListener('input', onInput);
      input.addEventListener('keydown', onKey);
      list.addEventListener('mousedown', onListDown);
      list.addEventListener('click', onListClick);
      list.addEventListener('mousemove', onListOver);
      document.addEventListener('keydown', onDocKey);

      const off = ctx.on(paint);
      paint(ctx.state);

      return {
        destroy: function () {
          document.removeEventListener('keydown', onDocKey);
          input.removeEventListener('focus', onFocus);
          input.removeEventListener('blur', onBlur);
          input.removeEventListener('input', onInput);
          input.removeEventListener('keydown', onKey);
          list.removeEventListener('mousedown', onListDown);
          list.removeEventListener('click', onListClick);
          list.removeEventListener('mousemove', onListOver);
          tipped.forEach(function (el) { LAB.tip.detach(el); });
          tipped.length = 0;
          LAB.tip.hide();
          if (off) off();
          root.innerHTML = '';
        },
      };
    },
  };

  window.LAB_META = window.LAB_META || {};
  window.LAB_META['k'] = {
    letter: 'K',
    name: 'Palette',
    tagline: 'One field. Type two letters, press Enter, and the choice is made.',
    drive: 'Click the field, or press the slash key, and type a few letters of what you want — "st" for Storage, "wi" for Winter week. The arrow keys move through the list, Enter picks the highlighted line, and Escape closes it. The field empties itself after every pick, so you can type the next one straight away.',
    cost: { clicks: 4, keys: 10 },
    why: [
      'It assumes the reader can spell what they are after. That is a real assumption, and it is the one thing this mechanism stands or falls on: someone who knows they want the winter week gets there in three keystrokes, and someone who does not yet know what a "duration curve" is gets nothing from a search box until they open it and read the list.',
      'What it buys is the disappearance of the control block. At rest there is one field and five small icons instead of twenty-two live buttons, so the results themselves get the column back. It also deletes the six-plus-three row split for free: a ranked list has no row limit, so nothing has to be demoted to a second row ever again.',
      'What it costs is pointing. Every other mechanism here lets you find a chart by looking; this one asks you to remember it, or to open the list and scroll. The mouse path is genuinely the worst of the eleven — four clicks with a scroll-hunt inside a 300-pixel window, against three clicks on visible buttons today. It is fast only for the reader who already knows the names, and it is slow the first ten times.',
      'The second cost is that nothing is visible when you are not using it. A reader who has never seen this screen cannot learn what it can show them by looking at it; the state strip under the field tells them what is on, but not what else is available. That is why the empty palette lists the whole inventory rather than only the shortlist.',
    ],
    changed: [
      'Twenty-two controls at rest become one: a single field, plus five icons that report the current selection and pick nothing.',
      'Charts, modes and parameter values are one flat ranked list instead of five separate control groups — you no longer have to know that "winter week" is a "period" before you can choose it.',
      'The second, indented row of three charts is gone. It only ever existed because a row can hold six buttons; a list cannot run out of room.',
      'Several tokens work as OR, so "wi he" shows Winter week and Heat together in one list rather than filtering to nothing.',
      'Applying a choice does not close the palette: the field clears and stays open, so three choices cost three Enters rather than three round trips.',
    ],
    source: 'The command palette as it works in VS Code (Ctrl+Shift+P), Linear (Cmd+K), Superhuman and Raycast: one input, a fuzzy-ranked list of every command in the product, and the keyboard as the primary way in.',
    link: {
      title: 'Visual Studio Code — the Command Palette',
      url: 'https://code.visualstudio.com/docs/getstarted/userinterface#_command-palette',
    },
  };
})();
