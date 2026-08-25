<script lang="ts">
  // Splash / welkomstscherm bij elke start (en via de ?-knop). Showcase van wat met Svelte/SVG kan en in
  // AnyLogic lastig is: het beeldmerk TEKENT ZICHZELF (SVG stroke-animatie op de exacte paden uit LUX-logo.svg —
  // verbatim, niet nagetekend), daarna verschijnt het woordmerk + de tekst gefaseerd, op een levende gloed-
  // achtergrond. Respecteert prefers-reduced-motion. Toegankelijk: role=dialog, Escape/knop sluit.
  import { tick } from 'svelte'
  import { t, tf } from '../../i18n/labels'
  let { open = false, onclose }: { open?: boolean; onclose?: () => void } = $props()
  let primary = $state<HTMLButtonElement | undefined>(undefined)
  $effect(() => { if (open) tick().then(() => primary?.focus()) })
  function onKey(e: KeyboardEvent) { if (e.key === 'Escape') { e.stopPropagation(); onclose?.() } }
</script>

{#if open}
  <div class="splash" role="dialog" aria-modal="true" tabindex="-1" aria-label={t('onboarding.aria')} onkeydown={onKey}>
    <div class="glow" aria-hidden="true"></div>
    <button class="close" type="button" onclick={() => onclose?.()} aria-label={t('common.close')}>
      <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><path d="M6 6l12 12M18 6L6 18"/></svg>
    </button>

    <div class="content">
      <!-- Beeldmerk dat zichzelf tekent (exacte paden uit het officiele logo) -->
      <svg class="mark" viewBox="338 30 300 212" fill="none" stroke="currentColor" stroke-width="4" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
        <path pathLength="1" d="M487.238,156.723c0,38.369,31.104,69.473,69.473,69.473s69.473-31.104,69.473-69.473l-.012-60.44h-33.62v-45.5c0-4.412-3.576-7.988-7.988-7.988s-7.988,3.576-7.988,7.988v45.5h-39.793v-45.5c0-4.412-3.576-7.988-7.988-7.988s-7.988,3.576-7.988,7.988v45.5l-25.826-.383"/>
        <path pathLength="1" d="M556.711,171.281h-20.038c8.902-20.458,8.902-34.032,8.902-34.032"/>
        <path pathLength="1" d="M510.357,137.25s7.884-5.845,17.609-5.845,17.609,5.845,17.609,5.845"/>
        <path pathLength="1" d="M569.627,137.25s7.294-5.845,16.293-5.845,16.293,5.845,16.293,5.845"/>
        <path pathLength="1" d="M540.418,193.11s5.973,4.911,16.293,4.911c10.137,0,16.293-4.911,16.293-4.911"/>
        <path pathLength="1" d="M487.188,156.723c0-38.369-31.104-69.473-69.473-69.473s-69.473,31.104-69.473,69.473,31.104,69.473,69.473,69.473c20.638,0,39.175-8.999,51.899-23.288"/>
        <path pathLength="1" d="M398.375,223.479c-28.953-8.387-50.121-35.1-50.121-66.756"/>
        <path pathLength="1" d="M417.715,171.301h20.038c-8.902-20.458-8.902-34.032-8.902-34.032"/>
        <path pathLength="1" d="M464.069,137.269s-7.884-5.845-17.609-5.845-17.609,5.845-17.609,5.845"/>
        <path pathLength="1" d="M404.799,137.269s-7.294-5.845-16.293-5.845-16.293,5.845-16.293,5.845"/>
        <path pathLength="1" d="M434.008,193.129s-5.973,4.911-16.293,4.911c-10.137,0-16.293-4.911-16.293-4.911"/>
      </svg>

      <div class="word">
        <span class="lux">LUX</span>
        <span class="tag">energy twin</span>
      </div>

      <p class="pitch">{t('onboarding.pitch.a')}<strong>{t('onboarding.wholeYear')}</strong>{t('onboarding.pitch.b')}</p>

      <ul class="steps">
        <li style="--i:0"><b>{t('onboarding.left')}</b>{t('onboarding.step1.b')}</li>
        <li style="--i:1"><b>{t('onboarding.right')}</b>{t('onboarding.step2.b')}</li>
        <li style="--i:2">{t('onboarding.step3.a')}<b>{t('onboarding.map')}</b>{t('onboarding.step3.b')}</li>
      </ul>

      <button bind:this={primary} class="cta" type="button" onclick={() => onclose?.()}>{t('onboarding.cta')}</button>
      <div class="hint">{t('onboarding.hint.a')}<b>?</b>{t('onboarding.hint.b')}</div>
    </div>
  </div>
{/if}

<style>
  /* E2 re-tokenise: this file held 26 of the app's colour literals (17 hex + 9 rgba) and was the only
     screen that ignored data-theme — the splash stayed dark in light mode. Every colour below now comes
     from lux-tokens.css, so the welcome screen flips with the rest of the app. The teal wash is built by
     mixing --lux-accent-fill into --lux-bg instead of naming two dark hexes, which keeps the remake's
     teal-over-near-black look in dark and gives a pale teal-over-cream in light. */
  .splash {
    position: fixed; inset: 0; z-index: var(--lux-z-drawer);
    display: grid; place-items: center; padding: var(--lux-space-5);
    background:
      radial-gradient(120% 90% at 70% 15%, color-mix(in srgb, var(--lux-accent-fill) 24%, transparent), transparent 60%),
      linear-gradient(160deg, color-mix(in srgb, var(--lux-accent-fill) 18%, var(--lux-bg)) 0%, var(--lux-bg) 58%);
    color: var(--lux-text);
    animation: fade 0.4s ease both;
  }
  .glow {
    position: absolute; inset: -20%;
    background: radial-gradient(closest-side, color-mix(in srgb, var(--lux-accent) 20%, transparent), transparent 70%);
    filter: blur(20px);
    animation: drift 9s ease-in-out infinite alternate;
    pointer-events: none;
  }
  /* Same size and shape as the header's round icon buttons (h-8 w-8 = 32px), so the splash's close
     reads as the same control family. Was a one-off 34px. */
  .close {
    position: absolute; top: var(--lux-space-4); right: var(--lux-space-4); z-index: 2;
    display: grid; place-items: center; width: 32px; height: 32px;
    border-radius: var(--lux-radius-full); border: 1px solid var(--lux-border);
    background: transparent; color: var(--lux-text-muted); cursor: pointer;
    transition: color var(--lux-transition), border-color var(--lux-transition);
  }
  .close:hover { color: var(--lux-accent); border-color: var(--lux-accent-border); }
  .content { position: relative; z-index: 1; width: min(520px, 92vw); text-align: center; }

  /* display:block + margin-inline:auto so the mark is centred by its own box, not only by the inherited
     text-align:center on .content — it has to land squarely above the LUX wordmark (Auke, 27 juli). */
  .mark { display: block; margin-inline: auto; width: 132px; height: auto; color: var(--lux-text); filter: drop-shadow(0 0 10px color-mix(in srgb, var(--lux-accent) 45%, transparent)); }
  .mark path {
    stroke-dasharray: 1; stroke-dashoffset: 1;
    animation: draw 1.7s cubic-bezier(.6,.05,.3,1) forwards;
  }
  /* de twee grote omtrekken eerst, de gezichtjes iets later */
  .mark path:nth-child(n+2):nth-child(-n+5) { animation-delay: 0.5s; }
  .mark path:nth-child(n+7) { animation-delay: 0.5s; }

  /* Type ladder on the token scale (was 3.2rem / 1rem / 0.95rem / 0.9rem / 0.75rem = 51.2 / 16 / 15.2 /
     14.4 / 12 px, five values off the scale): 48 (3xl display) - 15 (base) - 13 (sm) - 12 (xs floor).
     Colour of the wordmark: --lux-brand-yellow (#fcc200) in BOTH themes. This overrides the earlier
     contrast reasoning that put --lux-highlight here (which resolves to the dark ochre #856200 in the
     light theme, so the word did not read as yellow at all). Auke's explicit choice, 27 juli: "LUX text
     on starting page in yellow" — yellow or black, no new colour introduced. Defensible because this is
     a brand mark at 48px on the teal-washed splash, not body text, so the text-contrast token does not
     apply to it; every other string on this screen keeps its per-theme text token. */
  .word { margin-top: var(--lux-space-3); opacity: 0; animation: rise 0.7s ease forwards; animation-delay: 1.15s; }
  .lux { font-family: var(--lux-font-display, sans-serif); font-size: var(--lux-text-3xl); line-height: 1; color: var(--lux-brand-yellow); letter-spacing: 0.02em; }
  .tag { display: block; margin-top: var(--lux-space-1); font-family: var(--lux-font-heading, sans-serif); font-size: var(--lux-text-base); letter-spacing: 0.16em; color: var(--lux-text); }

  .pitch { margin: var(--lux-space-4) auto 0; max-width: 40ch; font-size: var(--lux-text-base); line-height: 1.5; color: var(--lux-text-muted); opacity: 0; animation: rise 0.6s ease forwards; animation-delay: 1.5s; }
  .pitch strong { color: var(--lux-text); }

  .steps { list-style: none; margin: var(--lux-space-4) auto 0; padding: 0; max-width: 34ch; display: flex; flex-direction: column; gap: var(--lux-space-2); text-align: left; }
  .steps li { font-size: var(--lux-text-sm); color: var(--lux-text-muted); padding-left: var(--lux-space-4); position: relative; opacity: 0; animation: rise 0.5s ease forwards; animation-delay: calc(1.7s + var(--i) * 0.15s); }
  .steps li::before { content: ""; position: absolute; left: 0; top: 0.55em; width: 8px; height: 8px; border-radius: var(--lux-radius-full); background: var(--lux-accent); box-shadow: 0 0 8px color-mix(in srgb, var(--lux-accent) 70%, transparent); }
  .steps b { color: var(--lux-text); font-weight: 600; }

  /* Same recipe as .lux-btn--primary in lux-components.css: accent fill + --lux-on-accent (4.86:1),
     the token E1 added exactly so "white on the accent" stops being written out by hand. */
  .cta { margin-top: var(--lux-space-5); padding: var(--lux-space-3) var(--lux-space-5); border: none; border-radius: var(--lux-radius-md); cursor: pointer;
    font: 600 var(--lux-text-base) var(--lux-font-body, sans-serif); color: var(--lux-on-accent); background: var(--lux-accent-fill);
    box-shadow: 0 6px 20px color-mix(in srgb, var(--lux-accent-fill) 32%, transparent); opacity: 0; animation: rise 0.5s ease forwards; animation-delay: 2.1s; transition: transform var(--lux-transition), box-shadow var(--lux-transition), background var(--lux-transition); }
  .cta:hover { transform: translateY(-1px); background: var(--lux-accent-fill-hover); box-shadow: 0 8px 26px color-mix(in srgb, var(--lux-accent-fill) 45%, transparent); }
  .hint { margin-top: var(--lux-space-3); font-size: var(--lux-text-xs); color: var(--lux-text-faint); opacity: 0; animation: rise 0.5s ease forwards; animation-delay: 2.3s; }
  .hint b { color: var(--lux-text-muted); }

  @keyframes draw { to { stroke-dashoffset: 0; } }
  @keyframes rise { from { opacity: 0; transform: translateY(12px); } to { opacity: 1; transform: none; } }
  @keyframes fade { from { opacity: 0; } to { opacity: 1; } }
  @keyframes drift { from { transform: translate(-4%, -3%) scale(1); } to { transform: translate(5%, 4%) scale(1.12); } }

  @media (prefers-reduced-motion: reduce) {
    .splash, .glow, .word, .pitch, .steps li, .cta, .hint { animation: none !important; }
    .word, .pitch, .steps li, .cta, .hint { opacity: 1; }

    /* ONE deliberate exception to reduced motion, and only this one: the self-drawing beeldmerk keeps
       animating. Auke asked in so many words (27 juli) to SEE the logo "drawn as an animation"; with
       animations switched off in Windows he never saw it, because two rules killed it — the line above
       in this file, and the global kill in lux-tokens.css (`.lux-root *, [data-theme] * {
       animation-duration: 0.01ms !important }`). Re-asserting the draw here wins deterministically:
       both declarations are !important, and the scoped `.mark path` out-specifies that universal
       selector, so it does not depend on stylesheet order. The delays need !important too, because the
       shorthand on the next line resets animation-delay to 0 at !important weight. Everything else on
       this screen still honours reduced motion exactly as before: texts appear instantly, the
       background glow and its drift stay off. */
    .mark path { animation: draw 1.7s cubic-bezier(.6,.05,.3,1) forwards !important; }
    .mark path:nth-child(n+2):nth-child(-n+5) { animation-delay: 0.5s !important; }
    .mark path:nth-child(n+7) { animation-delay: 0.5s !important; }
  }
</style>
