package energy.lux.UIServices.catalog;

/**
 * The binding type of a catalog slider (docs/ui/ARCHITECTURE.md §1b/§2a). It tells the frontend which
 * control to render and the engine which effect family applies. STAGE 1 only wires {@code SLIDER_GC_CAPACITY}
 * (grootschalig zon / wind / netbatterij — the simple "set capacity on a dedicated slider-GC" sliders);
 * the other kinds are declared so the catalog/JSON contract is stable as later stages fill them in.
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
public enum SliderKind {
    /** Sets the capacity of a synthetic slider grid-connection (PV ha / wind MW / battery kWh) and toggles it active at &gt;0. */
    SLIDER_GC_CAPACITY,
    /** Adds/removes assets across a GC collection to hit a percentage goal (rooftop PV, home batteries, electric cooking). */
    ASSET_PERCENTAGE,
    /** Scales fixed-consumption profiles by (1 - pct/100) (demand reduction/increase). */
    PROFILE_SCALING,
    /** Boolean asset-management toggle (curtailment). */
    CHECKBOX,
    /** Discrete option (heating type, charging attitude). */
    ENUM
}
