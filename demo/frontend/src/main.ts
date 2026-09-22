import { mount } from "svelte"
import DemoProject from "./DemoProject.svelte"
import "./app.css"

const app = mount(DemoProject, {
    target: document.getElementById("app")!,
})

export default app
