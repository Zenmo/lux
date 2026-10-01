<script lang="ts">
    // Generic, catalog-driven toggle for CHECKBOX-kind sliders (curtailment). Renders ANY boolean control from
    // its metadata (label) — no per-control code. Uses the LUX .lux-toggle markup (DESIGN.md §5) built from
    // var(--lux-*) tokens. Per DESIGN.md §0.3 (never meaning by colour alone) the state is ALSO shown as an
    // "aan"/"uit" text label — the knob position + word both encode it, so it reads in greyscale.
    // `value` is 0/1 via $bindable; `oninput(id, value)` fires on change, which for a toggle is also the commit.
    //
    // `def` is structural, not the catalog's own class: the rail passes a full slider definition, while
    // CompanyControlRow builds one from a company control that only knows id and label.
    import { t } from "../../i18n/labels"

    let {
        def,
        value = $bindable(),
        oninput,
        disabled = false,
    }: {
        def: { readonly id: string; readonly label: string }
        value?: number
        oninput?: (id: string, value: number) => void
        disabled?: boolean
    } = $props()

    const on = $derived(!!value && Number(value) !== 0)

    function handle(e: Event) {
        value = (e.target as HTMLInputElement).checked ? 1 : 0
        oninput?.(def.id, value)
    }
</script>

<div class="check" class:disabled>
    <label class="name" for={`cb-${def.id}`} title={def.label}>
        {def.label}
    </label>
    <span class="ctl">
        <span class="state" class:on aria-hidden="true">
            {t(on ? "common.on" : "company.off")}
        </span>
        <label class="lux-toggle">
            <input
                id={`cb-${def.id}`}
                type="checkbox"
                checked={on}
                {disabled}
                aria-label={def.label}
                onchange={handle}
            />
            <span class="track"></span>
        </label>
    </span>
</div>

<style>
    .check {
        display: flex;
        align-items: center;
        justify-content: space-between;
        gap: var(--lux-space-3);
        /* 30 px = the remake's native CheckBox height, measured in the remake clone's Levels XML
       (`if-remake\_alp\Agents\tab*\Levels\Level.level.xml`: every <Control Type="CheckBox"> is Height=30).
       Also clears the >=24px hit target (DESIGN.md §0.8). */
        min-height: 30px;
    }
    .check.disabled {
        opacity: 0.5;
    }

    .name {
        font-size: var(--lux-text-sm);
        font-weight: 600;
        color: var(--lux-text);
        cursor: pointer;
    }
    .ctl {
        display: inline-flex;
        align-items: center;
        gap: var(--lux-space-2);
        white-space: nowrap;
    }
    .state {
        font-family: var(--lux-font-body);
        font-size: var(--lux-text-xs);
        font-weight: 600;
        color: var(--lux-text-muted);
        min-width: 1.6em;
        text-align: right;
    }
    .state.on {
        color: var(--lux-accent);
    }
</style>
