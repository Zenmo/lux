import { mount } from 'svelte'
import DemoProject from './DemoProject.svelte'

const app = mount(DemoProject, {
  target: document.getElementById('app')!,
})

export default app
