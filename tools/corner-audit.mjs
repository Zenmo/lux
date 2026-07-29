#!/usr/bin/env node
/**
 * corner-audit.mjs — guards the house corner shape: "hoek rechtsboven vierkant".
 *
 * Auke chose it on 26 Jul 2026 (card A-35, option B, out of four live try-outs — see
 * `lux-vault/Plans/POC - corner shapes.md`): every rounded rectangle in the interface keeps three
 * rounded corners and loses the TOP-RIGHT one. The shape lives in four tokens in
 * `frontend/src/lux/lux-tokens.css`, each a 4-value shorthand `<R> 0 <R> <R>` (order is TL TR BR BL).
 *
 * WHY A TOOL AND NOT JUST CARE. A 4-value custom property is only legal as the whole value of a
 * `border-radius:` shorthand. Nest it inside another shorthand —
 *     border-radius: var(--lux-radius-sm) var(--lux-radius-sm) 0 0;
 * — and it expands to TEN values, so the browser drops the entire declaration and the element goes
 * square on all four corners. That failure is invisible in code review, invisible to svelte-check
 * and invisible to `vite build`; it only shows on screen. One such site existed in EHubCard.svelte
 * when the style landed. This script resolves every border-radius in the source and fails on it.
 *
 * Run:  node tools/corner-audit.mjs
 * Exit: 0 = every rectangle carries the shape (or is a sanctioned exception below); 1 = a finding.
 */
import { readdirSync, readFileSync, statSync } from 'node:fs';
import { join, relative, resolve as resolvePath } from 'node:path';

const REPO = resolvePath(new URL('..', import.meta.url).pathname.replace(/^\/([A-Za-z]:)/, '$1'));
const SRC = join(REPO, 'frontend', 'src');

/* The radius tokens, resolved the way the browser resolves them. Kept in step with lux-tokens.css;
   a mismatch here shows up as a wrong slot count, not as a silent pass. */
const TOKENS = {
  '--lux-radius-sm': '6px 0 6px 6px',
  '--lux-radius-md': '10px 0 10px 10px',
  '--lux-radius-lg': '14px 0 14px 14px',
  '--lux-radius-brand': '10px 0 10px 20px',
  '--lux-radius-full': '999px',
};

/* Sanctioned exceptions. Two families:
     1. CIRCLES AND PILLS — a square corner on a circle is damage, not style. Matched by VALUE
        (999px / 50% / calc(infinity*1px)), so a new circle needs no bookkeeping.
     2. TINY MEANING-CARRYING MARKS — legend swatches and the scrollbar thumb, 9-16px across, where a
        1-3px notch reads as a rendering fault rather than as the house shape, and where shape
        carries information (Auke is colourblind; DESIGN.md 0.3) so it must not wobble per element.
   Family 2 is marked AT THE SITE with a comment containing `corner-audit: exempt`, on the same line
   as the declaration or on a line just above it. Marking at the site (rather than by line number in
   a table here) means the reason is in front of whoever reads the CSS, and nothing drifts when lines
   move. */
const EXEMPT_MARKER = /corner-audit:\s*exempt/i;

const files = [];
(function walk(dir) {
  for (const entry of readdirSync(dir)) {
    const p = join(dir, entry);
    if (statSync(p).isDirectory()) walk(p);
    else if (/\.(svelte|css)$/.test(p)) files.push(p);
  }
})(SRC);

/** Strip CSS and HTML comments so prose that mentions border-radius is not audited as code.
 *  Newlines are preserved so line numbers keep matching the file. */
function decomment(text) {
  return text.replace(/\/\*[\s\S]*?\*\/|<!--[\s\S]*?-->/g, (m) => m.replace(/[^\n]/g, ' '));
}

/** Every comment in the file as {from, to, text}, 0-based inclusive line numbers. */
function commentRanges(text) {
  const ranges = [];
  for (const m of text.matchAll(/\/\*[\s\S]*?\*\/|<!--[\s\S]*?-->/g)) {
    const from = text.slice(0, m.index).split(/\r?\n/).length - 1;
    ranges.push({ from, to: from + m[0].split(/\r?\n/).length - 1, text: m[0] });
  }
  return ranges;
}

/** Split a CSS value on top-level whitespace, so calc(a b) counts as one slot. */
function slots(value) {
  const out = [];
  let depth = 0, cur = '';
  for (const ch of value) {
    if (ch === '(') depth++;
    else if (ch === ')') depth--;
    if (/\s/.test(ch) && depth === 0) { if (cur) out.push(cur); cur = ''; }
    else cur += ch;
  }
  if (cur) out.push(cur);
  return out;
}

const isRound = (v) => /^(999px|50%|100%|calc\(infinity)/.test(v);

const findings = [];
let squared = 0, circles = 0, exempted = 0;

for (const file of files) {
  const rel = relative(SRC, file).replace(/\\/g, '/');
  const rawText = readFileSync(file, 'utf8');
  const rawLines = rawText.split(/\r?\n/);
  const lines = decomment(rawText).split(/\r?\n/);

  /* A site is exempt when a marker-carrying comment either covers the declaration's own line, or is
     the comment block attached directly above it (only blank lines may sit in between). Whole
     comments are matched, so the marker may be on any line of a multi-line block. */
  const comments = commentRanges(rawText);
  /* Lines allowed between the comment and the declaration: blanks, and the selector/opening-brace
     line of the rule the comment introduces. A `;` or `}` means we have passed another declaration
     or left that rule, so the comment no longer attaches. */
  const attaches = (a, b) =>
    rawLines.slice(a, b).every((l) => { const t = l.trim(); return t === '' || (!t.includes(';') && !t.includes('}')); });
  const isExempt = (i) =>
    comments.some(
      (c) => EXEMPT_MARKER.test(c.text) &&
        ((c.from <= i && i <= c.to) || (c.to < i && attaches(c.to + 1, i))),
    );

  lines.forEach((line, i) => {
    // `border-radius` only. Longhands are a separate, always-fatal finding (see below).
    for (const m of line.matchAll(/border-radius\s*:\s*([^;}]+)/g)) {
      const raw = m[1].trim();
      const key = `${rel}:${i + 1}`;
      let resolved = raw;
      for (const [tok, val] of Object.entries(TOKENS)) resolved = resolved.split(`var(${tok})`).join(val);
      const s = slots(resolved);
      const HOWTO = `add a \`corner-audit: exempt — <reason>\` comment at the site`;

      if (s.length > 4) {
        // Never exemptible: this is broken CSS, not a style choice.
        findings.push(`${key}\n    THE TRAP: \`${raw}\` resolves to ${s.length} values. A border-radius takes at\n    most 4, so the browser DROPS this declaration and the element goes square on all four\n    corners. Write the numbers out instead of nesting the token.`);
      } else if (s.length === 1) {
        if (isRound(s[0])) circles++;
        else if (isExempt(i)) exempted++;
        else findings.push(`${key}\n    \`border-radius: ${raw}\` is the same on all four corners, so this element does not\n    carry the house shape. Give it \`${s[0]} 0 ${s[0]} ${s[0]}\` (or a --lux-radius-* token), or\n    ${HOWTO}.`);
      } else {
        const tr = s[1];
        if (tr === '0' || tr === '0px') squared++;
        else if (isExempt(i)) exempted++;
        else findings.push(`${key}\n    \`border-radius: ${raw}\` has a ROUNDED top-right corner (${tr}). The house shape\n    squares it — or ${HOWTO}.`);
      }
    }

    for (const m of line.matchAll(/border-(top|bottom)-(left|right)-radius\s*:\s*([^;}]+)/g)) {
      findings.push(`${rel}:${i + 1}\n    Longhand \`${m[0].trim()}\`. A --lux-radius-* token is a 4-value shorthand and is\n    illegal in a longhand; and a per-corner longhand bypasses the house shape. Use the shorthand.`);
    }
  });

  // Per-corner Tailwind utilities read the same 4-value theme keys and hit the same trap.
  for (const m of decomment(readFileSync(file, 'utf8')).matchAll(/\brounded-(?:t|b|l|r|tl|tr|bl|br|s|e|ss|se|es|ee)-[a-z0-9]+/g)) {
    findings.push(`${rel}\n    Per-corner Tailwind utility \`${m[0]}\` resolves a 4-value theme key into a longhand,\n    which is invalid CSS. Write the border-radius out in the component's <style> block.`);
  }
}

const total = squared + circles + exempted + findings.length;
console.log(`corner-audit — house shape "hoek rechtsboven vierkant" (card A-35)`);
console.log(`  ${files.length} files scanned, ${total} border-radius declarations`);
console.log(`  ${squared} carry the square top-right corner`);
console.log(`  ${circles} circles/pills (exempt by value — a circle has no corners)`);
console.log(`  ${exempted} sanctioned exceptions (legend swatches, scrollbar thumb)`);

if (findings.length) {
  console.error(`\n${findings.length} finding(s):\n`);
  for (const f of findings) console.error(`  ${f}\n`);
  process.exit(1);
}
console.log(`  0 findings — every rectangle carries the shape.`);
