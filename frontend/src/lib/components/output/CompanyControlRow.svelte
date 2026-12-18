<script lang="ts">
    import Slider from "../input/Slider.svelte"
    import Checkbox from "../common/Checkbox.svelte"
    import SegmentedControl from "../common/SegmentedControl.svelte"
    import InfoPopover from "../common/InfoPopover.svelte"
    import type { InfoText } from "../../chartInfo.js"
    import type { CompanyControl } from "lux-shared"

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

    // A control this connection can not change (a company loaded with "Custom" heating can not leave it) is
    // still shown, but disabled. Its ⓘ then starts with the server's reason, the question a disabled control
    // raises, and keeps the control's own help text under it.
    const inert = $derived(disabled || control.disabled)
    const lockedReason = $derived(control.disabled ? (control.disabledReason ?? undefined) : undefined)
    const info = $derived<InfoText | undefined>(
        lockedReason
            ? infoText
                ? { what: lockedReason, note: infoText }
                : { what: lockedReason }
            : infoText
              ? { what: infoText }
              : undefined,
    )
</script>

{#snippet infoButton()}
    {#if info}<InfoPopover title={label} {info} />{/if}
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
            disabled={inert}
            {oninput}
            {oncommit}
            info={info ? infoButton : undefined}
        />
    </div>
{:else if control.kind === "radio"}
    <!-- An option the engine can't build is disabled inside the control itself — never colour alone: it
       keeps the lock glyph and the hatched fill the SegmentedControl draws for a refused choice. The list
       runs down the card, which is the shape the scenario list has on both screens. -->
    <div>
        <div class="flex items-center gap-1.5">
            <div class="text-xs font-semibold text-text">{label}</div>
            {#if info}{@render infoButton()}{/if}
        </div>
        <div class="mt-1">
            <SegmentedControl
                as="radio"
                layout="column"
                size="sm"
                ariaLabel={label}
                testid="company-radio"
                {value}
                disabled={inert}
                onselect={(selectedValue) => {
                    if (selectedValue !== value) {
                        oncommit(control.id, selectedValue)
                    }
                }}
                options={control.optionsArray.map((optionLabel, index) => ({
                    value: index,
                    label: optionLabel,
                    disabled: control.disabledOptionsArray.includes(index),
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
                disabled={inert}
                oninput={oncommit}
            />
        </div>
        {#if info}<div class="flex-none pt-0.5">{@render infoButton()}</div>{/if}
    </div>
{/if}
