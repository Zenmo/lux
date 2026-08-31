/* ===========================================================================
   The page's one entry point.

   Which design to draw is decided in this order:
     1. ?v=v3            — an explicit request, so one window can flip designs
     2. /variant-id.js   — what THIS PORT stands for (the server generates it)
     3. the first variant, so a hand-typed URL still shows something

   The variant's own stylesheet is linked here rather than in variant.html,
   because which one to link is exactly what this file works out.
   =========================================================================== */

import { VARIANTS } from '../variants/index.mjs'
import { boot } from './shell.js'

const qs = new URLSearchParams(location.search)

async function portVariant() {
  try { return (await import('/variant-id.js')).default } catch (e) { return null }
}

function byId(id) { return VARIANTS.find((v) => v.id === id || v.file === id) }

const chosen = byId(qs.get('v')) || byId(await portVariant()) || VARIANTS[0]

const link = document.createElement('link')
link.rel = 'stylesheet'
link.href = '/variants/' + chosen.file + '.css'
document.head.appendChild(link)

await import('/variants/' + chosen.file + '.js')
boot(chosen.id)
