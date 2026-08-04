/* ============================================================================
   MECHANISM R — "Keys": the pointer is the slow path.

   Every other mechanism in this round asks where a thing IS. This one asks what
   a thing is CALLED in two keystrokes, and never asks you to aim. It is the
   Gmail/Vim bargain: a prefix key names a group, the next key names the value,
   and a hint bar tells you what the next key can be while you are typing it.

   Why it is built the way it is, rather than the obvious way:

   - The pad shows FIVE controls at rest, not twenty-two. Each one is a group,
     and each one wears the icon of the value currently chosen in that group, so
     the row is the status display and the entry point at the same time. The
     nine chart buttons only exist while the chart group is open — which is also
     how the 6+3 row split disappears: nine icons in one flat row fit easily
     inside 440 px once they are not competing with eighteen other controls.

   - The badge letter on every icon is the whole teaching mechanism. Nothing has
     to be memorised in advance: press `g`, the nine charts appear with their
     letters on them, and reading `s` off the Storage icon is the same effort as
     clicking it — except that the next time your fingers already know.

   - The chord line under the pad is emacs which-key: it says what you have
     typed, what it means, and that Escape gets you out. A half-typed chord that
     is never resolved times out after 1.5 s, so the pad cannot be left in a
     state the reader did not ask for.

   - The keyboard is claimed only while your focus is inside the pad, plus one
     global arming key (`;`). A mechanism that swallowed every keystroke on the
     page would break the ten cards next to it in the "all eleven" view.

   The honest cost is in `why` below: while you are inside the pad it eats the
   lab's own T/A/D/C/N shortcuts, and by mouse it is the slowest of the eleven —
   two clicks for every single change.

   Scope: everything is drawn under [data-mech="r"]; all CSS lives in r-keys.css
   behind that same selector; nothing outside these two files is written.
   ============================================================================ */
(function () {
  'use strict';

  const LAB = window.LAB;

  const ARM_KEY = ';';      // arms the pad from anywhere on the page
  const CHORD_MS = 1500;    // a half-typed chord expires, it does not linger
  const FLASH_MS = 1400;    // how long "g s -> Storage" stays on the chord line

  /* The letters. Kept as plain tables rather than derived from the label,
     because "Storage" and "Simultaneity" both start with s and a mechanism that
     silently reassigns a key when a chart is renamed is a mechanism nobody can
     trust with muscle memory. */
  const CHART_KEY = {
    profiles: 'p', totals: 't', grid: 'g', flows: 'f', storage: 's',
    balance: 'b', devices: 'd', simultaneity: 'i', duration: 'c',
  };
  const MODE_KEY = { energy: 'e', money: 'f', green: 's' };
  const OPT_KEY = {
    period: { year: 'y', summer: 's', winter: 'w', day: 'd' },
    carrier: { elec: 'e', heat: 'h', all: 'a' },
    resolution: { quarter: 'q', hour: 'h', day: 'd' },
  };
  const LEADER = { chart: 'g', mode: 'm', period: 'p', carrier: 'c', resolution: 'r' };

  /* One shape for all five groups, so the pad, the tray, the key map and the
     chord resolver are all driven by the same list and cannot disagree. */
  function buildGroups() {
    const out = [
      {
        id: 'chart', label: 'Chart', key: LEADER.chart,
        items: LAB.CHARTS.map(function (c) {
          return { id: c.id, label: c.label, icon: c.icon, key: CHART_KEY[c.id] };
        }),
      },
      {
        id: 'mode', label: 'Mode', key: LEADER.mode,
        items: LAB.MODES.map(function (m) {
          return { id: m.id, label: m.label, icon: m.icon, key: MODE_KEY[m.id] };
        }),
      },
    ];
    LAB.PARAMS.forEach(function (p) {
      out.push({
        id: p.id, label: p.label, key: LEADER[p.id],
        items: p.options.map(function (o) {
          return { id: o.id, label: o.label, icon: o.icon, key: OPT_KEY[p.id][o.id] };
        }),
      });
    });
    return out;
  }

  window.LAB_MECH = window.LAB_MECH || {};
  window.LAB_MECH['r'] = {
    mount: function (root, ctx) {
      const esc = LAB.esc;
      const GROUPS = buildGroups();
      const byId = {};
      GROUPS.forEach(function (g) { byId[g.id] = g; });

      /* ------------------------------------------------------------- markup */

      root.innerHTML =
        '<div class="r__pad">' +
        '<div class="r__leaders" role="toolbar" aria-label="Groups">' +
        GROUPS.map(function (g) {
          return '<button type="button" class="r__lead" data-lead="' + esc(g.id) + '" tabindex="-1">' +
            '<span class="r__ic" data-ic></span>' +
            '<span class="r__badge" aria-hidden="true">' + esc(g.key) + '</span>' +
            '</button>';
        }).join('') +
        '<button type="button" class="r__help" tabindex="0" aria-label="Key map" aria-expanded="false">' +
        LAB.icon('keyboard', 18) + '</button>' +
        '</div>' +
        GROUPS.map(function (g) {
          return '<div class="r__tray" data-tray="' + esc(g.id) + '" role="group" aria-label="' + esc(g.label) + '" hidden>' +
            g.items.map(function (it) {
              return '<button type="button" class="r__opt" data-opt="' + esc(it.id) + '"' +
                ' data-group="' + esc(g.id) + '" tabindex="-1">' +
                '<span class="r__ic">' + LAB.icon(it.icon, 20) + '</span>' +
                '<span class="r__badge" aria-hidden="true">' + esc(it.key) + '</span>' +
                '</button>';
            }).join('') + '</div>';
        }).join('') +
        '<p class="r__chord" aria-live="polite"></p>' +
        '</div>' +
        '<div class="r__map" role="dialog" aria-label="Key map" hidden>' +
        '<button type="button" class="r__mapclose" aria-label="Close key map">' + LAB.icon('close', 14) + '</button>' +
        '<p class="r__maplede">Two keys: the group, then the value. <b>Esc</b> clears a half-typed pair, ' +
        '<b>;</b> arms the pad from anywhere on the page.</p>' +
        GROUPS.map(function (g) {
          return '<div class="r__mapgroup">' +
            '<p class="r__maphead"><span class="r__cap">' + esc(g.key) + '</span>' + esc(g.label) + '</p>' +
            '<ul class="r__maplist">' + g.items.map(function (it) {
              return '<li class="r__maprow"><span class="r__cap">' + esc(it.key) + '</span>' +
                '<span class="r__mapic">' + LAB.icon(it.icon, 16) + '</span>' +
                '<span>' + esc(it.label) + '</span></li>';
            }).join('') + '</ul></div>';
        }).join('') +
        '</div>';

      const chordEl = root.querySelector('.r__chord');
      const helpBtn = root.querySelector('.r__help');
      const mapEl = root.querySelector('.r__map');
      const mapClose = root.querySelector('.r__mapclose');
      const leads = [].slice.call(root.querySelectorAll('.r__lead'));

      /* The word lives in the fast tooltip and in aria-label, never on the
         control. Leader tips are re-labelled on every paint, because a leader's
         meaning is "Chart: Storage", not "Chart". */
      LAB.tip.attach(helpBtn, 'Key map (?)');
      LAB.tip.attach(mapClose, 'Close key map');
      GROUPS.forEach(function (g) {
        g.items.forEach(function (it) {
          const b = root.querySelector('[data-tray="' + g.id + '"] [data-opt="' + it.id + '"]');
          b.setAttribute('aria-label', it.label);
          LAB.tip.attach(b, it.label + '  (' + g.key + ' ' + it.key + ')');
        });
      });

      /* --------------------------------------------------------------- state */

      let openId = null;        // which tray is showing
      let pending = null;       // group id of a half-typed chord (keyboard only)
      let chordTimer = 0;
      let flashTimer = 0;
      let flash = null;         // {keys:[], text:''} transient chord-line message
      let leadIx = 0;           // roving tabindex position in the leader row

      function currentOf(state, gid) {
        return gid === 'chart' ? state.chart : gid === 'mode' ? state.mode : state[gid];
      }

      /* ------------------------------------------------------- the chord line */

      function caps(keys) {
        return keys.map(function (k) { return '<span class="r__cap">' + esc(k) + '</span>'; }).join('');
      }

      function renderChord() {
        if (flash) {
          chordEl.innerHTML = caps(flash.keys) + '<span class="r__say">' + flash.text + '</span>';
          chordEl.dataset.tone = flash.tone || 'said';
          return;
        }
        if (pending) {
          const g = byId[pending];
          chordEl.innerHTML = caps([g.key, '?']) +
            '<span class="r__say"><b>' + esc(g.label) + '</b> — type a letter below, <b>Esc</b> cancels</span>';
          chordEl.dataset.tone = 'armed';
          return;
        }
        chordEl.innerHTML = '<span class="r__say">Type a badge letter · <b>?</b> key map · <b>;</b> arms from anywhere</span>';
        chordEl.dataset.tone = 'rest';
      }

      function say(keys, text, tone) {
        clearTimeout(flashTimer);
        flash = { keys: keys, text: text, tone: tone };
        renderChord();
        flashTimer = setTimeout(function () { flash = null; renderChord(); }, FLASH_MS);
      }

      /* ------------------------------------------------------------ the trays */

      function showTray(gid) {
        openId = gid;
        GROUPS.forEach(function (g) {
          root.querySelector('[data-tray="' + g.id + '"]').hidden = g.id !== gid;
        });
        leads.forEach(function (b) { b.classList.toggle('is-open', b.dataset.lead === gid); });
        if (gid) paint(ctx.state);
      }

      function closeTray(returnFocus) {
        if (!openId) return;
        const gid = openId;
        const tray = root.querySelector('[data-tray="' + gid + '"]');
        const had = tray.contains(document.activeElement);
        showTray(null);
        if (had || returnFocus) focusLead(GROUPS.map(function (g) { return g.id; }).indexOf(gid));
      }

      function clearChord() {
        clearTimeout(chordTimer);
        chordTimer = 0;
        pending = null;
      }

      function armChord(gid) {
        pending = gid;
        /* A leftover "Storage set" flash must not sit on top of the group you
           just opened — the chord line has to describe the newest thing. */
        clearTimeout(flashTimer);
        flash = null;
        showTray(gid);
        renderChord();
        clearTimeout(chordTimer);
        chordTimer = setTimeout(function () {
          const g = byId[pending];
          pending = null;
          showTray(null);
          if (g) say([g.key], 'timed out — nothing changed', 'gone');
          else renderChord();
        }, CHORD_MS);
      }

      /* ---------------------------------------------------------- the choosing */

      function choose(gid, optId, keys) {
        const g = byId[gid];
        const it = g.items.filter(function (x) { return x.id === optId; })[0];
        clearChord();
        closeTray(true);
        const patch = {};
        patch[gid === 'chart' ? 'chart' : gid === 'mode' ? 'mode' : gid] = optId;
        ctx.set(patch);
        if (it) say(keys || [], '<b>' + esc(it.label) + '</b> set', 'done');
      }

      /* ------------------------------------------------------------- focusing */

      function focusLead(i) {
        if (i < 0 || i >= leads.length) return;
        leadIx = i;
        leads.forEach(function (b, ix) { b.tabIndex = ix === i ? 0 : -1; });
        leads[i].focus();
      }

      function rove(list, from, dir) {
        if (!list.length) return;
        const i = (from + dir + list.length) % list.length;
        list.forEach(function (b, ix) { b.tabIndex = ix === i ? 0 : -1; });
        list[i].focus();
      }

      /* ---------------------------------------------------------- the key map */

      function toggleMap(on) {
        const next = on === undefined ? mapEl.hidden : on;
        mapEl.hidden = !next;
        helpBtn.setAttribute('aria-expanded', String(next));
        if (next) { mapClose.focus(); } else { helpBtn.focus(); }
      }

      /* -------------------------------------------------------------- painting */

      function paint(state) {
        leads.forEach(function (b) {
          const g = byId[b.dataset.lead];
          const cur = currentOf(state, g.id);
          const it = g.items.filter(function (x) { return x.id === cur; })[0] || g.items[0];
          b.querySelector('[data-ic]').innerHTML = LAB.icon(it.icon, 20);
          b.setAttribute('aria-label', g.label + ', currently ' + it.label + '. Press ' + g.key);
          LAB.tip.attach(b, g.label + ': ' + it.label + '  (' + g.key + ')');
        });
        GROUPS.forEach(function (g) {
          const cur = currentOf(state, g.id);
          [].forEach.call(root.querySelectorAll('[data-tray="' + g.id + '"] .r__opt'), function (b) {
            const on = b.dataset.opt === cur;
            b.classList.toggle('is-on', on);
            b.setAttribute('aria-pressed', String(on));
          });
        });
      }

      /* --------------------------------------------------------------- pointer */

      function onClick(e) {
        const lead = e.target.closest('.r__lead');
        if (lead && root.contains(lead)) {
          clearChord();
          const gid = lead.dataset.lead;
          if (openId === gid) { showTray(null); renderChord(); }
          else { showTray(gid); say([byId[gid].key], '<b>' + esc(byId[gid].label) + '</b> — pick one', 'armed'); }
          focusLead(leads.indexOf(lead));
          return;
        }
        const opt = e.target.closest('.r__opt');
        if (opt && root.contains(opt)) {
          const gid = opt.dataset.group;
          choose(gid, opt.dataset.opt, [byId[gid].key, opt.querySelector('.r__badge').textContent]);
          return;
        }
        if (e.target.closest('.r__help')) { toggleMap(); return; }
        if (e.target.closest('.r__mapclose')) { toggleMap(false); }
      }

      /* -------------------------------------------------------------- keyboard */

      function consume(e) { e.preventDefault(); e.stopPropagation(); }

      function insidePad() {
        return root.contains(document.activeElement);
      }

      function idleOutside() {
        const a = document.activeElement;
        return !a || a === document.body || a === document.documentElement;
      }

      /* Capture phase on purpose: the lab's own T/A/D/C/N handler sits on
         document in the bubble phase and was registered first, so the only way
         to keep `d` from toggling the tooltip delay mid-chord is to see the key
         before it and stop it there. */
      function onDocKey(e) {
        if (e.metaKey || e.ctrlKey || e.altKey) return;

        if (!insidePad()) {
          /* One global key, and only when nothing else on the page has focus —
             otherwise this card would steal `;` from a mechanism with a text
             box in the "all eleven" view. */
          if (e.key === ARM_KEY && idleOutside() && mapEl.hidden) {
            consume(e);
            focusLead(leadIx);
            say([ARM_KEY], 'pad armed — type a group letter', 'armed');
          }
          return;
        }

        const k = e.key;

        if (k === 'Escape') {
          consume(e);
          if (!mapEl.hidden) { toggleMap(false); return; }
          if (pending || openId) { clearChord(); closeTray(true); say([], 'cancelled', 'gone'); return; }
          renderChord();
          return;
        }
        if (k === 'Tab') { clearChord(); return; }          // never trap Tab
        if (k === 'Enter' || k === ' ') { return; }          // let the button click

        if (k === 'ArrowLeft' || k === 'ArrowRight') {
          const dir = k === 'ArrowRight' ? 1 : -1;
          const opt = document.activeElement.closest ? document.activeElement.closest('.r__opt') : null;
          if (opt) {
            const list = [].slice.call(opt.parentElement.querySelectorAll('.r__opt'));
            rove(list, list.indexOf(opt), dir);
          } else if (document.activeElement.classList.contains('r__lead')) {
            focusLead((leads.indexOf(document.activeElement) + dir + leads.length) % leads.length);
          } else { return; }
          consume(e);
          return;
        }
        if (k === 'ArrowDown' && openId) {
          const first = root.querySelector('[data-tray="' + openId + '"] .r__opt.is-on') ||
            root.querySelector('[data-tray="' + openId + '"] .r__opt');
          if (first) {
            const list = [].slice.call(first.parentElement.querySelectorAll('.r__opt'));
            list.forEach(function (b) { b.tabIndex = b === first ? 0 : -1; });
            first.focus();
            consume(e);
          }
          return;
        }
        if (k === 'ArrowUp') {
          const opt = document.activeElement.closest ? document.activeElement.closest('.r__opt') : null;
          if (opt) { focusLead(GROUPS.map(function (g) { return g.id; }).indexOf(opt.dataset.group)); consume(e); }
          return;
        }

        if (k.length !== 1) return;
        consume(e);                        // inside the pad, the pad owns the letters

        if (k === '?') { toggleMap(); return; }

        /* Start typing and the map gets out of the way, rather than the tray
           opening invisibly behind it. */
        if (!mapEl.hidden) toggleMap(false);

        const low = k.toLowerCase();

        /* Resolve in the narrowest scope first: a half-typed chord, then a tray
           the mouse opened, then the five group letters. */
        if (pending) {
          const g = byId[pending];
          const hit = g.items.filter(function (x) { return x.key === low; })[0];
          if (hit) { choose(g.id, hit.id, [g.key, low]); return; }
          say([g.key, low], 'no <b>' + esc(low) + '</b> under ' + esc(g.label), 'gone');
          clearChord();
          showTray(null);
          return;
        }
        if (openId) {
          const g = byId[openId];
          const hit = g.items.filter(function (x) { return x.key === low; })[0];
          if (hit) { choose(g.id, hit.id, [g.key, low]); return; }
        }
        const lead = GROUPS.filter(function (g) { return g.key === low; })[0];
        if (lead) { armChord(lead.id); return; }
        say([low], 'not a group letter', 'gone');
      }

      root.addEventListener('click', onClick);
      document.addEventListener('keydown', onDocKey, true);
      const off = ctx.on(paint);

      leads.forEach(function (b, i) { b.tabIndex = i === 0 ? 0 : -1; });
      paint(ctx.state);
      renderChord();

      return {
        destroy: function () {
          root.removeEventListener('click', onClick);
          document.removeEventListener('keydown', onDocKey, true);
          clearTimeout(chordTimer);
          clearTimeout(flashTimer);
          if (off) off();
          if (LAB.tip) LAB.tip.hide();
          root.innerHTML = '';
        },
      };
    },
  };

  window.LAB_META = window.LAB_META || {};
  window.LAB_META['r'] = {
    letter: 'R',
    name: 'Keys',
    tagline: 'Two keystrokes name a chart: the group, then the value.',
    drive: 'Press ; to wake the pad, then press the letter you see on an icon — g then s is Storage, p then w is the winter week. Escape cancels, ? shows the whole map, and the icons are clickable too.',
    cost: { clicks: 6, keys: 7 },
    why: [
      'It assumes the reader comes back. Someone who opens this screen once a quarter will click, and for them this is the slowest mechanism on the page: two clicks for every single change, six for the errand every card is measured on. Someone who is in here every day types seven keys and never moves a hand off the keyboard. The bet is that the second reader exists and that today nothing is built for them.',
      'Nothing has to be memorised first. The letter is printed on the icon it belongs to, so the first time you press g you read s off the Storage icon and pick it exactly as fast as you would have clicked it. The chord line underneath says what you have typed and what it means while you are typing it. That is the emacs which-key idea: the shortcut teaches itself in the place where you would have needed the reminder.',
      'It also buys quiet. Five controls stand open at rest instead of twenty-two, because a group only unfolds while it is being used, and each of the five wears the icon of what is currently chosen — so the row is the status display and the way in at the same time. That is how the second, indented row of three charts disappears without anything being hidden behind a menu.',
      'The costs are real and there are three. By mouse it is the worst of the eleven. While your focus is inside the pad it swallows the lab\'s own T/A/D/C/N shortcuts, because a mechanism that owns letters cannot share them. And the letters themselves are arbitrary once you get past the obvious ones — Storage is s, so Simultaneity has to be i, and no amount of design makes that guessable without reading the badge.',
    ],
    changed: [
      'Twenty-two controls at rest become five, plus a key-map button. A group only draws its options while it is open.',
      'The six-plus-three chart split is gone: all nine sit in one flat row inside 440 px, because they are the only thing on screen when the chart group is open.',
      'Every option carries its key on its face, so the shortcut is learned by using the mouse rather than by reading documentation.',
      'A half-typed pair expires after 1.5 seconds and Escape cancels it, so the pad cannot sit in a state the reader did not ask for.',
      'One global key (;) puts the keyboard in the pad from anywhere on the page, which is what makes the seven-keystroke errand possible at all.',
    ],
    source: 'Gmail\'s two-key shortcuts (g then i for the inbox), Vim and Vimium key chords, and the emacs which-key hint bar that lists the legal next keys the moment you press a prefix.',
    link: { title: 'which-key.el — the hint bar that shows the next legal key', url: 'https://github.com/justbur/emacs-which-key' },
  };
})();
