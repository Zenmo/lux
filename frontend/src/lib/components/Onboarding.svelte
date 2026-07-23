<script lang="ts">
  // Splash / welkomstscherm bij elke start (en via de ?-knop). Showcase van wat met Svelte/SVG kan en in
  // AnyLogic lastig is: het beeldmerk TEKENT ZICHZELF (SVG stroke-animatie op de exacte paden uit LUX-logo.svg —
  // verbatim, niet nagetekend), daarna verschijnt het woordmerk + de tekst gefaseerd, op een levende gloed-
  // achtergrond. Respecteert prefers-reduced-motion. Toegankelijk: role=dialog, Escape/knop sluit.
  import { tick } from 'svelte'
  let { open = false, onclose }: { open?: boolean; onclose?: () => void } = $props()
  let primary = $state<HTMLButtonElement | undefined>(undefined)
  $effect(() => { if (open) tick().then(() => primary?.focus()) })
  function onKey(e: KeyboardEvent) { if (e.key === 'Escape') { e.stopPropagation(); onclose?.() } }
</script>

{#if open}
  <div class="splash" role="dialog" aria-modal="true" tabindex="-1" aria-label="Welkom bij LUX energy twin" onkeydown={onKey}>
    <div class="glow" aria-hidden="true"></div>
    <button class="close" type="button" onclick={() => onclose?.()} aria-label="Sluiten">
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

      <p class="pitch">Sleep aan zon, wind, batterijen en vraag — en zie een <strong>heel jaar</strong> in seconden herrekenen. Volledig in de browser, zonder AnyLogic.</p>

      <ul class="steps">
        <li style="--i:0"><b>Links</b> stel je het scenario in.</li>
        <li style="--i:1"><b>Rechts</b> lezen de kengetallen en grafieken mee.</li>
        <li style="--i:2">De <b>kaart</b> toont de netinfrastructuur.</li>
      </ul>

      <button bind:this={primary} class="cta" type="button" onclick={() => onclose?.()}>Aan de slag</button>
      <div class="hint">Later terugzien? Klik op <b>?</b> rechtsboven.</div>
    </div>
  </div>
{/if}

<style>
  .splash {
    position: fixed; inset: 0; z-index: 60;
    display: grid; place-items: center; padding: 24px;
    background:
      radial-gradient(120% 90% at 70% 15%, rgba(0,126,132,0.30), transparent 60%),
      linear-gradient(160deg, #0b3538 0%, #0c0e11 58%);
    color: #eef3f3;
    animation: fade 0.4s ease both;
  }
  .glow {
    position: absolute; inset: -20%;
    background: radial-gradient(closest-side, rgba(0,180,190,0.20), transparent 70%);
    filter: blur(20px);
    animation: drift 9s ease-in-out infinite alternate;
    pointer-events: none;
  }
  .close {
    position: absolute; top: 16px; right: 16px; z-index: 2;
    display: grid; place-items: center; width: 34px; height: 34px;
    border-radius: 9999px; border: 1px solid rgba(255,255,255,0.18);
    background: rgba(255,255,255,0.04); color: #cfe0e0; cursor: pointer;
  }
  .close:hover { color: #fff; border-color: rgba(255,255,255,0.4); }
  .content { position: relative; z-index: 1; width: min(520px, 92vw); text-align: center; }

  .mark { width: 132px; height: auto; color: #fff; filter: drop-shadow(0 0 10px rgba(0,180,190,0.55)); }
  .mark path {
    stroke-dasharray: 1; stroke-dashoffset: 1;
    animation: draw 1.7s cubic-bezier(.6,.05,.3,1) forwards;
  }
  /* de twee grote omtrekken eerst, de gezichtjes iets later */
  .mark path:nth-child(n+2):nth-child(-n+5) { animation-delay: 0.5s; }
  .mark path:nth-child(n+7) { animation-delay: 0.5s; }

  .word { margin-top: 10px; opacity: 0; animation: rise 0.7s ease forwards; animation-delay: 1.15s; }
  .lux { font-family: var(--lux-font-display, sans-serif); font-size: 3.2rem; line-height: 1; color: #ffd23f; letter-spacing: 0.02em; }
  .tag { display: block; margin-top: 4px; font-family: var(--lux-font-heading, sans-serif); font-size: 1rem; letter-spacing: 0.16em; color: #eef3f3; }

  .pitch { margin: 18px auto 0; max-width: 40ch; font-size: 0.95rem; line-height: 1.5; color: #c4d4d4; opacity: 0; animation: rise 0.6s ease forwards; animation-delay: 1.5s; }
  .pitch strong { color: #fff; }

  .steps { list-style: none; margin: 18px auto 0; padding: 0; max-width: 34ch; display: flex; flex-direction: column; gap: 8px; text-align: left; }
  .steps li { font-size: 0.9rem; color: #cfe0e0; padding-left: 20px; position: relative; opacity: 0; animation: rise 0.5s ease forwards; animation-delay: calc(1.7s + var(--i) * 0.15s); }
  .steps li::before { content: ""; position: absolute; left: 0; top: 0.55em; width: 8px; height: 8px; border-radius: 9999px; background: #00b4be; box-shadow: 0 0 8px rgba(0,180,190,0.8); }
  .steps b { color: #fff; font-weight: 600; }

  .cta { margin-top: 24px; padding: 11px 26px; border: none; border-radius: 10px; cursor: pointer;
    font: 600 1rem var(--lux-font-body, sans-serif); color: #06231f; background: #ffd23f;
    box-shadow: 0 6px 20px rgba(255,210,63,0.28); opacity: 0; animation: rise 0.5s ease forwards; animation-delay: 2.1s; transition: transform 0.15s, box-shadow 0.15s; }
  .cta:hover { transform: translateY(-1px); box-shadow: 0 8px 26px rgba(255,210,63,0.4); }
  .hint { margin-top: 14px; font-size: 0.75rem; color: #8fa6a6; opacity: 0; animation: rise 0.5s ease forwards; animation-delay: 2.3s; }
  .hint b { color: #c4d4d4; }

  @keyframes draw { to { stroke-dashoffset: 0; } }
  @keyframes rise { from { opacity: 0; transform: translateY(12px); } to { opacity: 1; transform: none; } }
  @keyframes fade { from { opacity: 0; } to { opacity: 1; } }
  @keyframes drift { from { transform: translate(-4%, -3%) scale(1); } to { transform: translate(5%, 4%) scale(1.12); } }

  @media (prefers-reduced-motion: reduce) {
    .splash, .glow, .mark path, .word, .pitch, .steps li, .cta, .hint { animation: none !important; }
    .mark path { stroke-dashoffset: 0; }
    .word, .pitch, .steps li, .cta, .hint { opacity: 1; }
  }
</style>
