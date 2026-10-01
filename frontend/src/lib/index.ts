export { default as App } from "./App.svelte"
export type { LuxRenderOptions, InputTab, ProjectLogo } from "./render-options"

// Kotlin/JS exports the `object` as a singleton behind `getInstance()` — flattened here.
import { ElectricitySliderIds as _ElectricitySliderIds } from "lux-shared"
export const ElectricitySliderIds = _ElectricitySliderIds.getInstance()
