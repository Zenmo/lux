<script lang="ts">
    // One catalog control, drawn from what the catalog says about it: a checkbox, a radio column, a dropdown
    // or a slider, whichever its kind is. A page holds this when it wants a built-in control. It reads
    // everything it needs from the rail's context, so a project can put one of its own controls beside it on
    // the same page (see lib/controlContext.ts).
    import Checkbox from "../common/Checkbox.svelte"
    import Dropdown from "../common/Dropdown.svelte"
    import InfoPopover from "../common/InfoPopover.svelte"
    import SegmentedControl from "../common/SegmentedControl.svelte"
    import Slider from "./Slider.svelte"
    import { CatalogInputKind } from "lux-shared"
    import {
        getControlContext,
        type LocalizedControl,
    } from "../../controlContext"

    let {
        sliderId,
        /** Draw an ENUM as a radio column instead of a dropdown. */
        layout = "auto",
    }: { sliderId: string; layout?: "auto" | "radio" } = $props()

    const controlContext = getControlContext()
    const servedControl = $derived(controlContext.definitions[sliderId])
    const control = $derived(
        servedControl ? controlContext.localize(servedControl) : undefined,
    )
    const disabled = $derived(controlContext.busy || !!control?.disabled)

    // An option the catalog serves but will not accept. Picking it says why instead of changing anything.
    let showedLockedOptionWarning = $state(false)
    const isLockedOption = (candidate: LocalizedControl, index: number) =>
        candidate.disabledOptionsArray.includes(index)

    function pickOption(candidate: LocalizedControl, index: number) {
        if (isLockedOption(candidate, index)) {
            showedLockedOptionWarning = true
            return
        }
        showedLockedOptionWarning = false
        if (index !== controlContext.values[candidate.id]) {
            controlContext.oninput(candidate.id, index)
            controlContext.oncommit()
        }
    }
</script>

{#if control && !control.hidden}
    <div class="z1-ctl">
        {#if control.kind === CatalogInputKind.CHECKBOX}
            <div class="z1-ctl-main">
                <Checkbox
                    def={control}
                    value={controlContext.values[control.id]}
                    oninput={(controlId, value) => {
                        controlContext.oninput(controlId, value)
                        controlContext.oncommit()
                    }}
                    {disabled}
                />
            </div>
            <div class="z1-ctl-info">
                <InfoPopover
                    title={control.label}
                    info={controlContext.infoTextFor(control)}
                />
            </div>
        {:else if control.kind === CatalogInputKind.ENUM && layout === "radio"}
            <div class="z1-ctl-main">
                <div class="z1-radio-label">{control.label}</div>
                <SegmentedControl
                    as="radio"
                    layout="column"
                    size="sm"
                    ariaLabel={control.label}
                    testid="z1-radio"
                    value={controlContext.values[control.id]}
                    {disabled}
                    onselect={(index: number) => pickOption(control, index)}
                    options={control.optionsArray.map(
                        (label: string, index: number) => ({
                            value: index,
                            label,
                            icon: isLockedOption(control, index)
                                ? "lock"
                                : undefined,
                            testid: "z1-radio-option",
                        }),
                    )}
                />
                {#if showedLockedOptionWarning && control.optionReason}
                    <p
                        class="z1-radio-warning"
                        role="alert"
                        data-testid="z1-radio-warning"
                    >
                        {control.optionReason}
                    </p>
                {/if}
            </div>
            <div class="z1-ctl-info">
                <InfoPopover
                    title={control.label}
                    info={controlContext.infoTextFor(control)}
                />
            </div>
        {:else if control.kind === CatalogInputKind.ENUM}
            <div class="z1-ctl-main">
                <Dropdown
                    def={control}
                    options={control.optionsArray}
                    value={controlContext.values[control.id]}
                    oninput={(controlId, value) => {
                        controlContext.oninput(controlId, value)
                        controlContext.oncommit()
                    }}
                    {disabled}
                />
            </div>
            <div class="z1-ctl-info">
                <InfoPopover
                    title={control.label}
                    info={controlContext.infoTextFor(control)}
                />
            </div>
        {:else}
            {@const [min, max] = controlContext.boundsFor(control)}
            <div class="z1-ctl-main">
                <Slider
                    def={control}
                    {min}
                    {max}
                    value={controlContext.values[control.id]}
                    oninput={controlContext.oninput}
                    oncommit={(controlId, value) => {
                        controlContext.oninput(controlId, value)
                        controlContext.oncommit()
                    }}
                    {disabled}
                >
                    {#snippet info()}
                        <InfoPopover
                            title={control.label}
                            info={controlContext.infoTextFor(control)}
                        />
                    {/snippet}
                </Slider>
            </div>
        {/if}
    </div>
{/if}

<style>
    .z1-ctl {
        display: flex;
        align-items: flex-start;
        gap: var(--lux-space-1_5);
    }

    .z1-ctl-main {
        flex: 1;
        min-width: 0;
    }

    .z1-ctl-info {
        flex: none;
        padding-top: 2px;
    }

    .z1-radio-label {
        margin-bottom: var(--lux-space-1);
        font-size: var(--lux-text-sm);
        font-weight: 600;
        color: var(--lux-text);
    }

    .z1-radio-warning {
        margin-top: var(--lux-space-2);
        padding: var(--lux-space-2) var(--lux-space-3);
        border-left: 3px solid var(--lux-warning-fg);
        border-radius: var(--lux-radius-sm);
        background: var(--lux-warning-bg);
        font-size: var(--lux-text-xs);
        line-height: 1.4;
        color: var(--lux-text);
    }
</style>
