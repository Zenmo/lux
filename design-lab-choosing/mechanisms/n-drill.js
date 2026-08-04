/* ============================================================================
   MECHANISM N — "Drill": one question at a time.

   The bet: at rest a reader is not choosing, they are LOOKING. So at rest this
   panel shows no choices at all — only the five answers it is already using, as
   five icons. Choosing starts when you touch one of them, and from that moment
   the panel asks exactly one question, one row of icons wide, and slides on to
   the next question the instant you answer it.

   That is the opposite trade from every "everything visible" mechanism: it wins
   the smallest resting footprint of the eleven and it loses the ability to see
   what else you could have picked without opening the question.

   Two things are load-bearing and easy to get wrong, so they are stated here:

     - PICKING ADVANCES. Answering question i moves to question i+1; answering
       the last one collapses back to the summary. Coming in from a summary icon
       therefore does not "edit one field and stop", it re-enters the drill at
       that question and walks forward from there. Escape (or the back arrow at
       the first question) leaves at any point, and the state you have already
       set stays set — nothing here is "pending until you finish".

     - THE ROW IS ALWAYS ONE ROW. The widest question has four options
       (the charts of a mode, and the four periods), so four buttons share the
       440 px column. The six-plus-three split of the shipped panel cannot occur
       here, because nine things are never on screen together.

   Everything it draws lives under [data-mech="n"]; all of its CSS is in
   n-drill.css behind that same selector. It puts no listener on document or
   window, so destroy() only has to undo what it did to `root`.
   ============================================================================ */
(function () {
  'use strict';

  const LAB = window.LAB;

  /* The five questions, in the order they are asked. `word` is the noun used in
     the tooltip, the aria-label and the crumb; `question` is the crumb's line.
     The three parameters are read out of the model rather than typed again, so
     a new option or a renamed one arrives here on its own. */
  const STEPS = [
    {
      key: 'mode', word: 'Subject', question: 'Which subject?',
      options: function () { return LAB.MODES; },
      value: function (st) { return st.mode; },
    },
    {
      key: 'chart', word: 'Chart', question: 'Which chart?',
      /* Only the charts of the mode just chosen — that branch is what makes a
         nine-item row unnecessary. */
      options: function (st) { return LAB.chartsOf(st.mode); },
      value: function (st) { return st.chart; },
    },
  ].concat(LAB.PARAMS.map(function (p) {
    return {
      key: p.id,
      word: p.label,
      question: 'Which ' + p.label.toLowerCase() + '?',
      options: function () { return p.options; },
      value: function (st) { return st[p.id]; },
    };
  }));

  function optionsOf(s, st) { return s.options(st); }

  function currentOption(s, st) {
    const list = s.options(st);
    const id = s.value(st);
    for (let i = 0; i < list.length; i++) if (list[i].id === id) return list[i];
    return list[0];
  }

  function indexOfCurrent(s, st) {
    const list = s.options(st);
    const id = s.value(st);
    for (let i = 0; i < list.length; i++) if (list[i].id === id) return i;
    return 0;
  }

  window.LAB_MECH = window.LAB_MECH || {};
  window.LAB_MECH['n'] = {
    mount: function (root, ctx) {
      /* step === -1 is the resting summary; 0..4 is a question being asked. */
      let step = -1;
      let dir = 'none';        // which way the incoming panel slides
      let rowIx = 0;           // roving tabindex inside a question row
      let summaryIx = 0;       // roving tabindex inside the summary row
      let selfSet = false;     // so our own ctx.set does not bounce back as a redraw

      root.innerHTML =
        '<div class="n__box">' +
        '<div class="n__head"></div>' +
        /* tabindex="-1" so a mouse user's focus has somewhere to land that is not
           a control: Backspace and Escape need focus to still be inside root, but
           Tab must not stop here. */
        '<div class="n__stage" tabindex="-1"></div>' +
        '</div>';

      const head = root.querySelector('.n__head');
      const stage = root.querySelector('.n__stage');

      function panel() { return stage.firstElementChild; }
      function buttons() { return [].slice.call(stage.querySelectorAll('button')); }

      /* ------------------------------------------------------------- drawing */

      function draw(focusWhat) {
        const st = ctx.state;
        const drilling = step >= 0;
        if (LAB.tip) LAB.tip.hide();

        head.innerHTML =
          (drilling
            ? '<button type="button" class="n__back" data-back aria-label="Back one question">' +
              LAB.icon('back', 16) + '</button>'
            : '') +
          '<span class="n__crumb">' +
          LAB.esc(drilling
            ? (step + 1) + ' of ' + STEPS.length + ' · ' + STEPS[step].question
            : 'Chosen — click an icon to change that one.') +
          '</span>' +
          '<span class="n__dots" aria-hidden="true">' +
          STEPS.map(function (s, i) {
            const cls = !drilling ? 'is-done' : i === step ? 'is-on' : i < step ? 'is-done' : '';
            return '<i class="' + cls + '"></i>';
          }).join('') +
          '</span>';

        const back = head.querySelector('.n__back');
        if (back && LAB.tip) LAB.tip.attach(back, 'Back');

        if (drilling) {
          const s = STEPS[step];
          const opts = optionsOf(s, st);
          const cur = s.value(st);
          if (rowIx < 0 || rowIx >= opts.length) rowIx = 0;
          stage.innerHTML =
            '<div class="n__panel n__panel--ask" data-dir="' + dir + '" role="radiogroup" aria-label="' +
            LAB.esc(s.word) + '">' +
            opts.map(function (o, i) {
              const on = o.id === cur;
              return '<button type="button" class="n__opt' + (on ? ' is-on' : '') + '"' +
                ' role="radio" aria-checked="' + on + '"' +
                ' aria-label="' + LAB.esc(o.label) + '"' +
                ' data-opt="' + LAB.esc(o.id) + '"' +
                ' tabindex="' + (i === rowIx ? '0' : '-1') + '">' +
                LAB.icon(o.icon, 26) + '</button>';
            }).join('') + '</div>';
          if (LAB.tip) {
            buttons().forEach(function (b, i) { LAB.tip.attach(b, opts[i].label); });
          }
        } else {
          stage.innerHTML =
            '<div class="n__panel n__panel--sum" data-dir="' + dir + '" role="group" aria-label="Your five choices">' +
            STEPS.map(function (s, i) {
              const o = currentOption(s, st);
              return '<button type="button" class="n__seg" data-jump="' + i + '"' +
                ' aria-label="' + LAB.esc('Change ' + s.word.toLowerCase() + ', now ' + o.label) + '"' +
                ' tabindex="' + (i === summaryIx ? '0' : '-1') + '">' +
                LAB.icon(o.icon, 22) + '</button>';
            }).join('') + '</div>';
          if (LAB.tip) {
            buttons().forEach(function (b, i) {
              LAB.tip.attach(b, STEPS[i].word + ': ' + currentOption(STEPS[i], st).label);
            });
          }
        }

        /* 'item' = the keyboard is driving, so land on the option this question
           already holds; 'stage' = the mouse is driving, so park focus somewhere
           silent (focusing a control would pop its tooltip under the cursor). */
        if (focusWhat === 'item') {
          const list = buttons();
          const b = list[drilling ? rowIx : summaryIx];
          if (b) b.focus();
        } else if (focusWhat === 'stage') {
          stage.focus();
        }
      }

      /* ---------------------------------------------------------- navigating */

      function apply(patch) {
        selfSet = true;
        try { ctx.set(patch); } finally { selfSet = false; }
      }

      function pick(optId, viaKey) {
        if (step < 0) return;
        const s = STEPS[step];
        const patch = {};
        patch[s.key] = optId;
        apply(patch);                       // the result panel is already correct here
        const next = step + 1;
        if (next >= STEPS.length) {
          summaryIx = step;                 // collapse, pointing at what you just answered
          step = -1;
        } else {
          step = next;
          rowIx = indexOfCurrent(STEPS[next], ctx.state);
        }
        dir = 'fwd';
        draw(viaKey ? 'item' : 'stage');
      }

      function jump(i, viaKey) {
        step = i;
        dir = 'fwd';
        rowIx = indexOfCurrent(STEPS[i], ctx.state);
        draw(viaKey ? 'item' : 'stage');
      }

      function goBack(viaKey) {
        if (step < 0) return;
        step -= 1;
        dir = 'back';
        if (step >= 0) rowIx = indexOfCurrent(STEPS[step], ctx.state);
        else summaryIx = 0;
        draw(viaKey ? 'item' : 'stage');
      }

      function toSummary(viaKey) {
        if (step < 0) return;
        summaryIx = step;
        step = -1;
        dir = 'back';
        draw(viaKey ? 'item' : 'stage');
      }

      /* -------------------------------------------------------------- events */

      /* One place decides what a control does, whichever way it was pressed.
         `viaKey` only decides where focus lands afterwards. */
      function activate(el, viaKey) {
        if (el.closest('[data-back]')) { goBack(viaKey); return; }
        const seg = el.closest('[data-jump]');
        if (seg) {
          summaryIx = Number(seg.dataset.jump);
          jump(summaryIx, viaKey);
          return;
        }
        const opt = el.closest('[data-opt]');
        if (opt) {
          rowIx = [].indexOf.call(opt.parentElement.children, opt);
          pick(opt.dataset.opt, viaKey);
        }
      }

      /* detail 0 means the click came from Enter or Space rather than the mouse.
         Kept even though Enter is handled below, because a screen reader can
         activate a button without any key event at all. */
      function onClick(e) {
        const b = e.target.closest('button');
        if (b) activate(b, e.detail === 0);
      }

      function onKey(e) {
        /* Enter and Space are taken over rather than left to the button's own
           default: preventDefault then stops the browser firing a second
           activation, and it makes the keyboard path work identically in
           environments that dispatch raw key events without default handling. */
        if (e.key === 'Enter' || e.key === ' ' || e.key === 'Spacebar') {
          const b = e.target.closest ? e.target.closest('button') : null;
          if (!b || !root.contains(b)) return;
          e.preventDefault();
          activate(b, true);
          return;
        }
        if (e.key === 'Backspace') { goBack(true); e.preventDefault(); return; }
        if (e.key === 'Escape') { if (step >= 0) { toSummary(true); e.preventDefault(); } return; }
        if (e.key !== 'ArrowLeft' && e.key !== 'ArrowRight' && e.key !== 'Home' && e.key !== 'End') return;

        const list = buttons();
        if (!list.length) return;
        let i = list.indexOf(document.activeElement);
        if (i < 0) {
          /* focus was parked on the stage after a mouse pick: an arrow key means
             "get me into the row", not "move me along it". */
          i = step < 0 ? summaryIx : rowIx;
        } else if (e.key === 'ArrowRight') {
          i = (i + 1) % list.length;
        } else if (e.key === 'ArrowLeft') {
          i = (i + list.length - 1) % list.length;
        } else if (e.key === 'Home') {
          i = 0;
        } else {
          i = list.length - 1;
        }
        list.forEach(function (b, j) { b.tabIndex = j === i ? 0 : -1; });
        list[i].focus();
        if (step < 0) summaryIx = i; else rowIx = i;
        e.preventDefault();
      }

      /* Tabbing straight onto a button (rather than arrowing to it) must move the
         roving index too, or the next draw would put the Tab stop back where it
         was and the row would feel like it forgot you. */
      function onFocusIn(e) {
        const b = e.target && e.target.closest ? e.target.closest('button') : null;
        const p = panel();
        if (!b || !p || b.parentElement !== p) return;
        const i = [].indexOf.call(p.children, b);
        if (i < 0) return;
        if (step < 0) summaryIx = i; else rowIx = i;
      }

      root.addEventListener('click', onClick);
      root.addEventListener('keydown', onKey);
      root.addEventListener('focusin', onFocusIn);

      /* Only fires for a change we did not make ourselves; there is none in this
         lab, but a drill sitting on question 3 of a selection someone else moved
         would be lying, so it retreats to the summary. */
      const off = ctx.on(function () { if (!selfSet) { step = -1; dir = 'none'; draw(null); } });

      draw(null);

      return {
        destroy: function () {
          root.removeEventListener('click', onClick);
          root.removeEventListener('keydown', onKey);
          root.removeEventListener('focusin', onFocusIn);
          if (off) off();
          root.innerHTML = '';
        },
      };
    },
  };

  window.LAB_META = window.LAB_META || {};
  window.LAB_META['n'] = {
    letter: 'N',
    name: 'Drill',
    tagline: 'One question at a time; at rest just five icons saying what you chose.',
    drive: 'Click any icon in the row to open that question, then click an answer — it slides on to the next question by itself. The back arrow, Backspace or Escape steps out.',
    cost: { clicks: 4, keys: 11 },
    why: [
      'It assumes the reader spends far more time looking at the result than changing it. Under that assumption every control on screen is rent paid for a thing you use once a minute, so this one pays the least rent of the eleven: five icons at rest, and they are not a menu — they are the answer sheet, showing what is currently chosen.',
      'What it buys is that no question is ever crowded. The widest row it can draw is four buttons across 440 pixels, because the charts are asked about per subject rather than all nine at once. The six-plus-three split of the shipped panel is not solved here, it is made impossible.',
      'What it costs is peripheral vision. In the shipped panel you can see that a "Duration curve" exists without wanting it; here you cannot see the other eight charts until you have opened that question, and you cannot see them at all if you never open it. A first-time reader learns the vocabulary of this screen slower than in any always-open layout.',
      'The second cost is the walk. Answering advances, so changing one thing in the middle drops you into the questions after it. The four clicks in the table are the four that reach Storage, winter week and heat; the fifth question is still open when they are done, and Escape or the back arrow closes it. Everything picked is already applied at that moment — nothing is pending — but you have to know that, and a reader who does not will click on through questions they never wanted.',
    ],
    changed: [
      'At rest there are five controls instead of twenty-two, and none of them is a choice — each shows the answer that is currently in force.',
      'The nine charts are never in one row: the subject is asked first, so a chart row is at most four wide, and the second indented row of three disappears with the row limit that caused it.',
      'Choosing is a sequence rather than a surface. Each answer commits immediately and moves to the next question; there is no Apply and nothing to confirm.',
      'The summary is the navigation. Any of the five icons re-enters the drill at that question, so there is no separate "edit" mode and no second copy of the controls.',
      'Backspace and Escape are wired: one steps back a question, the other leaves the drill and keeps what you have already chosen.',
    ],
    source: 'Column view in the macOS Finder and the drill-in/back stack of iOS Settings — one list at a time, the path always visible — crossed with the classic step wizard, where answering a step is what moves you to the next.',
    link: {
      title: 'Nielsen Norman Group — Wizards: definition and design recommendations',
      url: 'https://www.nngroup.com/articles/wizards/',
    },
  };
})();
