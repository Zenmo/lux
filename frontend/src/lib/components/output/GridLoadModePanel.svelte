<script lang="ts">
  // The grid-load panel: a mode picker (year/season/day-night/week) over a load-duration chart. Used for a
  // connection, a building/coop total, and a transformer node alike — same four sub-plots, different data.
  import Panel from '../common/Panel.svelte'
  import ChartPanel from './ChartPanel.svelte'
  import SegmentedControl from '../common/SegmentedControl.svelte'
  import { t } from '../../i18n/labels'
  import type { NetLoadMode } from '../../charts.js'

  let { caption, netMode, onselect, build, chartLabel, height = 200 }: {
    caption: string
    netMode: NetLoadMode
    onselect: (v: NetLoadMode) => void
    build: () => unknown
    chartLabel: string
    height?: number
  } = $props()

  const NET_MODES: ReadonlyArray<{ id: NetLoadMode; label: string }> = $derived([
    { id: 'jaar', label: t('common.year') },
    { id: 'seizoen', label: t('scope.net.season') },
    { id: 'dagnacht', label: t('scope.net.dayNight') },
    { id: 'week', label: t('common.week') },
  ])
</script>

<Panel title={t('results.chartTitle.netbelasting')}>
  <div class="mb-2 flex flex-wrap items-center justify-between gap-2">
    <p class="text-xs text-faint">{caption}</p>
    <SegmentedControl size="sm" ariaLabel={t('common.period')} controls="scope-netload-panel" idPrefix="scope-net-tab-"
                      value={netMode} onselect={(v) => onselect(v as NetLoadMode)}
                      options={NET_MODES.map((m) => ({ value: m.id, label: m.label }))} />
  </div>
  <div id="scope-netload-panel" role="tabpanel" aria-labelledby={`scope-net-tab-${netMode}`} tabindex="0">
    <ChartPanel build={() => build()} {height} label={chartLabel} />
  </div>
</Panel>