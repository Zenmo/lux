<script lang="ts">
    import { t, tf } from "../../i18n/labels"
    import { fmt1 } from "../../format.js"

    let {
        contracts,
        flows,
        onviewpair,
    }: {
        contracts: readonly {
            receivingId: string
            sendingId: string
            mode: string
            weekCapacities_kW?: readonly number[]
        }[]
        flows: readonly (
            | {
                  receiving: {
                      id: string
                      defaultContractedDelivery_kW: number
                      contractedDelivery_kW: number
                      currentSharedDelivery_kW: number
                  }
                  sending: {
                      id: string
                      defaultContractedDelivery_kW: number
                      contractedDelivery_kW: number
                      currentSharedDelivery_kW: number
                  }
              }
            | undefined
        )[]
        onviewpair?: (receivingId: string, sendingId: string) => void
    } = $props()

    /** The largest hour of a 24-value shared-capacity profile — "how much did this contract actually move?" */
    const peakOf = (a: readonly number[] | undefined) =>
        a?.length ? Math.max(...a) : 0
</script>

<!-- The contracts and the capacity they actually moved — measured from the engine, not echoed from the form. -->
<div class="eh__cs">
    <p class="eh__sub">{t("ehub.contracts.header")}</p>
    {#if contracts.length === 0}
        <p class="eh__hint" data-testid="ehub-no-contracts">
            {t("ehub.contracts.none")}
        </p>
    {:else}
        <ul class="eh__contracts" data-testid="ehub-contracts">
            {#each contracts as c, i (c.receivingId + "→" + c.sendingId + i)}
                <li class="eh__contract" data-testid="ehub-contract">
                    <b>
                        {tf("ehub.contracts.row", {
                            sending: c.sendingId,
                            receiving: c.receivingId,
                        })}
                    </b>
                    <span class="eh__hint">
                        {tf("ehub.contracts.mode", { mode: c.mode })}
                    </span>
                    <span class="eh__hint" data-testid="ehub-contract-peak">
                        {t("ehub.flows.peak")}: {fmt1(
                            peakOf(c.weekCapacities_kW),
                        )} kW
                    </span>
                    {#if flows[i]}
                        <table class="eh__flows" data-testid="ehub-flows">
                            <thead>
                                <tr>
                                    <th></th>
                                    <th>{t("ehub.flows.own")}</th>
                                    <th>{t("ehub.flows.now")}</th>
                                    <th>{t("ehub.flows.shared")}</th>
                                </tr>
                            </thead>
                            <tbody>
                                <tr data-testid="ehub-flow-receiving">
                                    <th scope="row">
                                        {t("ehub.flows.receiving")} · {flows[i]
                                            .receiving.id}
                                    </th>
                                    <td>
                                        {fmt1(
                                            flows[i].receiving
                                                .defaultContractedDelivery_kW,
                                        )}
                                    </td>
                                    <td>
                                        {fmt1(
                                            flows[i].receiving
                                                .contractedDelivery_kW,
                                        )}
                                    </td>
                                    <td>
                                        {fmt1(
                                            flows[i].receiving
                                                .currentSharedDelivery_kW,
                                        )}
                                    </td>
                                </tr>
                                <tr data-testid="ehub-flow-sending">
                                    <th scope="row">
                                        {t("ehub.flows.sending")} · {flows[i]
                                            .sending.id}
                                    </th>
                                    <td>
                                        {fmt1(
                                            flows[i].sending
                                                .defaultContractedDelivery_kW,
                                        )}
                                    </td>
                                    <td>
                                        {fmt1(
                                            flows[i].sending
                                                .contractedDelivery_kW,
                                        )}
                                    </td>
                                    <td>
                                        {fmt1(
                                            flows[i].sending
                                                .currentSharedDelivery_kW,
                                        )}
                                    </td>
                                </tr>
                            </tbody>
                        </table>
                        <p class="eh__hint">{t("ehub.flows.note")}</p>
                        <button
                            type="button"
                            class="eh__btn eh__btn--wide"
                            data-testid="ehub-view-pair"
                            onclick={() =>
                                onviewpair?.(c.receivingId, c.sendingId)}
                        >
                            {t("ehub.flows.viewCollective")}
                        </button>
                    {/if}
                </li>
            {/each}
        </ul>
    {/if}
</div>

<style>
    .eh__sub {
        display: flex;
        align-items: center;
        gap: var(--lux-space-1_5);
        margin-top: var(--lux-space-1);
        font: 700 var(--lux-text-xs)/1.2 var(--lux-font-heading);
        letter-spacing: 0.06em;
        color: var(--lux-text-muted);
    }
    .eh__hint {
        font-size: var(--lux-text-xs);
        line-height: 1.35;
        color: var(--lux-text-faint);
    }
    .eh__cs {
        border-top: 1px solid var(--lux-border);
        padding-top: var(--lux-space-1_5);
    }
    .eh__contracts {
        list-style: none;
        margin: 0;
        padding: 0;
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-1_5);
    }
    .eh__contract {
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-1);
        padding: var(--lux-space-1_5);
        border: 1px solid var(--lux-border);
        border-radius: var(--lux-radius-sm);
        background: var(--lux-surface);
        font-size: var(--lux-text-xs);
    }
    .eh__flows {
        width: 100%;
        margin-top: var(--lux-space-1);
        border-collapse: collapse;
        font-size: var(--lux-text-xs);
    }
    .eh__flows th,
    .eh__flows td {
        padding: var(--lux-space-1);
        text-align: right;
    }
    .eh__flows thead th {
        color: var(--lux-text-faint);
        font-weight: 600;
    }
    .eh__flows tbody th {
        text-align: left;
        font-weight: 600;
        color: var(--lux-text-muted);
    }
    .eh__flows td {
        font-variant-numeric: tabular-nums;
    }
    .eh__btn {
        flex: 1;
        padding: var(--lux-space-1_5) var(--lux-space-2);
        border: 1px solid var(--lux-border);
        border-radius: var(--lux-radius-sm);
        background: var(--lux-surface);
        color: var(--lux-text-muted);
        font-size: var(--lux-text-xs);
        font-weight: 600;
        cursor: pointer;
    }
    .eh__btn:hover:not(:disabled) {
        border-color: var(--lux-accent-border);
        color: var(--lux-accent-strong);
    }
    .eh__btn--wide {
        width: 100%;
        flex: none;
        margin-top: var(--lux-space-1);
    }
</style>
