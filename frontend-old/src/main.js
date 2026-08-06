import { mount } from 'svelte'
import './app.css'
import App from './App.svelte'
import { initTheme } from './lib/theme.svelte.js'
import { initLang } from './lib/i18n/lang.svelte'

initTheme()
initLang()

export default mount(App, { target: document.getElementById('app') })
