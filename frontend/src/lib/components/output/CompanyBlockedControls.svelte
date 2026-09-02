<script lang="ts">
  import Slider from '../input/Slider.svelte'
  import Checkbox from '../common/Checkbox.svelte'
  import SegmentedControl from '../common/SegmentedControl.svelte'
  import { t, tf } from '../../i18n/labels'
  import type { CompanyControl, CompanyDoc } from '../../company'

  let { blocked, doc, showSources = false, ontoggleSources }: {
    blocked: readonly CompanyControl[]
    doc: CompanyDoc
    showSources?: boolean
    ontoggleSources: () => void
  } = $props()
</script>

<!-- Blocked controls stay visible, switched off, with their reason — never colour alone. -->
<section class="lux-panel stack">
  <h3 class="stack__title stack__title--plain">{t('company.blockedHeading')}</h3>
  <p class="mb-2 text-xs text-faint">
    {tf('company.coverage', { live: doc.coverage.live, total: doc.coverage.total, blocked: doc.coverage.blocked })}
  </p>
  <ul class="space-y-2" data-testid="company-blocked-list">
    {#each blocked as control (control.id)}
      <li class="rounded-md border border-border px-2.5 py-2">
        <!-- Each blocked control keeps its own shape (a switched-off slider still reads as a slider). -->
        <div class="flex items-start gap-2">
          <svg viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="2" class="mt-1 shrink-0 text-faint" aria-hidden="true"><rect x="3" y="11" width="18" height="11" rx="2"/><path d="M7 11V7a5 5 0 0 1 10 0v4"/></svg>
          <div class="min-w-0 flex-1">
            {#if control.kind === 'slider'}
              <Slider def={{ id: `blocked-${control.id}`, label: control.label, unit: control.unit ?? '', min: control.min ?? 0, max: control.max ?? 1, step: control.step ?? 1 }}
                      value={control.value ?? control.min ?? 0} oninput={() => {}} disabled />
            {:else if control.kind === 'checkbox'}
              <Checkbox def={{ id: `blocked-${control.id}`, label: control.label }} value={control.value ?? 0} oninput={() => {}} disabled />
            {:else if control.kind === 'radio'}
              <div class="text-xs font-semibold text-text">{control.label}</div>
              <div class="mt-1">
                <SegmentedControl
                  as="radio" layout="wrap" size="sm" ariaLabel={control.label} value={control.value}
                  options={(control.options ?? []).map((optionLabel, index) => ({ value: index, label: optionLabel, disabled: true }))} />
              </div>
            {:else if control.kind === 'editbox'}
              <label class="text-xs font-semibold text-text" for={`blocked-${control.id}`}>{control.label}</label>
              <input id={`blocked-${control.id}`} type="text" disabled value="" placeholder={control.unit ?? ''}
                     class="mt-1 w-full rounded-md border border-border bg-surface px-2 py-1 text-sm text-muted" />
            {:else}
              <button type="button" disabled class="lux-btn lux-btn--sm lux-btn--ghost">{control.label}</button>
            {/if}
            <div class="mt-1 text-xs font-semibold text-faint">{t('company.off')}</div>
            <p class="mt-0.5 text-xs leading-snug text-muted" data-testid="company-blocked-reason">{control.reason}</p>
            {#if showSources}<p class="mt-0.5 font-mono text-xs text-faint">{control.id} → {control.source}</p>{/if}
          </div>
        </div>
      </li>
    {/each}
  </ul>
  <button type="button" class="lux-btn lux-btn--sm lux-btn--ghost mt-3"
          aria-pressed={showSources}
          onclick={ontoggleSources}>{t('company.showSources')}</button>
</section>

<style>
  .stack { padding: var(--lux-space-3); }
  .stack__title--plain {
    display: block;
    font-family: var(--lux-font-heading);
    font-size: var(--lux-text-sm);
    font-weight: 700;
    letter-spacing: 0.04em;
    text-transform: uppercase;
    color: var(--lux-text-muted);
  }
</style>
