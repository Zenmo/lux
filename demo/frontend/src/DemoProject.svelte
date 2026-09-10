<script lang="ts">
  import { App } from 'lux-frontend'
  import type { InputTab } from 'lux-frontend'
  import DemoLogo from './DemoLogo.svelte'

  // Household-only electricity controls — every el_households slider, no company/collective ones.
  // Scoped to woonwijk: businesspark doesn't serve these ids, so it stays on the catalog's own tabs.
  const electricityTab: InputTab = {
    label: 'Demo Electricity',
    icon: 'bolt',
    sliderIds: [
      'household_rooftop_pv_pct',
      'household_batteries_pct',
      'household_electric_cooking_pct',
      'household_curtailment',
      'household_demand_increase_pct',
    ],
  }
</script>

<App
  logos={[DemoLogo]}
  chartSelection={{ economic: [] }}
  inputTabs={{ woonwijk: { electricity: electricityTab } }}
/>
