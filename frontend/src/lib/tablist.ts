// Svelte action: WAI-ARIA keyboard support for a role="tablist" element. Attach with `use:rovingTabs`.
// - Roving tabindex: only the selected tab (aria-selected="true") is in the Tab order (tabindex 0); the rest -1.
// - Arrow Left/Right/Up/Down cycle focus between tabs; Home/End jump to first/last (automatic activation:
//   the moved-to tab is clicked, so the component's own onclick updates the selection).
// - Enter/Space already activate a <button> natively.
// Works for any tablist whose tabs are <button role="tab"> with an aria-selected attribute (the components here).

export function rovingTabs(node: HTMLElement) {
  const tabs = (): HTMLElement[] => Array.from(node.querySelectorAll<HTMLElement>('[role="tab"]'))

  function applyTabindex() {
    const ts = tabs()
    let sel = ts.findIndex((t) => t.getAttribute('aria-selected') === 'true')
    if (sel < 0) sel = 0
    ts.forEach((t, i) => { t.tabIndex = i === sel ? 0 : -1 })
  }

  function onKeydown(e: KeyboardEvent) {
    const ts = tabs()
    const i = ts.indexOf(document.activeElement as HTMLElement)
    if (i < 0) return
    let ni = i
    switch (e.key) {
      case 'ArrowRight': case 'ArrowDown': ni = (i + 1) % ts.length; break
      case 'ArrowLeft': case 'ArrowUp': ni = (i - 1 + ts.length) % ts.length; break
      case 'Home': ni = 0; break
      case 'End': ni = ts.length - 1; break
      default: return
    }
    e.preventDefault()
    ts[ni].focus()
    ts[ni].click() // automatic activation — let the component's onclick set the state
  }

  node.addEventListener('keydown', onKeydown)
  applyTabindex()
  // Re-apply the roving tabindex whenever a selection flips (after a click/keyboard activation).
  const mo = new MutationObserver(applyTabindex)
  mo.observe(node, { attributes: true, subtree: true, attributeFilter: ['aria-selected'] })

  return {
    destroy() {
      node.removeEventListener('keydown', onKeydown)
      mo.disconnect()
    },
  }
}
