<script lang="ts">
  import { App } from 'lux-frontend'
  import type { InputTab } from 'lux-frontend'
  import DemoLogo from './DemoLogo.svelte'

  const electricityTab: InputTab = {
    label: 'Demo Electricity',
    icon: 'bolt',
    sliderIds: ['household_rooftop_pv_pct', 'household_batteries_pct', 'household_electric_cooking_pct'],
  }
</script>

<App logos={[DemoLogo]} chartSelection={{ economic: [] }} inputTabs={{ electricity: electricityTab }} />
