<script lang="ts">
    import Slider from "../input/Slider.svelte"
    import Checkbox from "../common/Checkbox.svelte"
    import SegmentedControl from "../common/SegmentedControl.svelte"
    import InfoPopover from "../common/InfoPopover.svelte"
    import type { CompanyControl } from "../../company"

    // The annotations this row used to carry — the refused option's reason, a checkbox's bounds source and
    // the source-function audit line — are gone with the second round of feedback: the rail is a place to set
    // things, and a paragraph under every third control is not that.
    //
    // `oninput` follows a slider while it is dragged; `oncommit` is the moment a value goes to the engine —
    // a slider's release, a checkbox's or radio's change.
    let {
        control,
        label,
        infoText = undefined,
        value,
        disabled = false,
        oninput,
        oncommit,
    }: {
        control: CompanyControl
        label: string
        infoText?: string
        value: number
        disabled?: boolean
        oninput: (id: string, value: number) => void
        oncommit: (id: string, value: number) => void
    } = $props()
</script>

{#snippet infoButton()}
    <InfoPopover title={label} info={{ what: infoText ?? "", read: "", source: "" }} />
{/snippet}

{#if control.kind === "slider"}
    <div>
        <Slider
            def={{
                id: control.id,
                label,
                unit: control.unit ?? "",
                min: control.min ?? 0,
                max: control.max ?? 1,
                step: control.step ?? 1,
            }}
            {value}
            {disabled}
            {oninput}
            {oncommit}
            info={infoText ? infoButton : undefined}
        />
    </div>
{:else if control.kind === "radio"}
    <!-- An option the engine can't build is disabled inside the control itself — never colour alone: it
       keeps the lock glyph and the hatched fill the SegmentedControl draws for a refused choice. The list
       runs down the card, which is the shape the scenario list has on both screens. -->
    <div>
        <div class="flex items-center gap-1.5">
            <div class="text-xs font-semibold text-text">{label}</div>
            {#if infoText}{@render infoButton()}{/if}
        </div>
        <div class="mt-1">
            <SegmentedControl
                as="radio"
                layout="column"
                size="sm"
                ariaLabel={label}
                testid="company-radio"
                {value}
                {disabled}
                onselect={(selectedValue) => {
                    if (selectedValue !== value) {
                        oncommit(control.id, selectedValue)
                    }
                }}
                options={(control.options ?? []).map((optionLabel, index) => ({
                    value: index,
                    label: optionLabel,
                    disabled: (control.disabledOptions ?? []).includes(index),
                    testid: "company-radio-option",
                }))}
            />
        </div>
    </div>
{:else}
    <div class="flex items-start gap-1.5">
        <div class="min-w-0 flex-1">
            <Checkbox
                def={{ id: control.id, label }}
                {value}
                {disabled}
                oninput={oncommit}
            />
        </div>
        {#if infoText}<div class="flex-none pt-0.5">{@render infoButton()}</div>{/if}
    </div>
{/if}
