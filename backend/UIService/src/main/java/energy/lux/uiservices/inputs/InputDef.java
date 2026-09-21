package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;

import java.util.List;

/**
 * The metadata the frontend needs to render the input field, plus the engine-side function references
 * - a {@link Reader} that reports the input's CURRENT value from live model state,
 * - an {@link Effect} that applies a new value by calling the faithful engine-interface mutation, and
 * - an optional {@link Presence} that says whether this input is served at all.
 *
 * <p><b>Every one of them takes a list of grid connections as well as the model.</b> The model says WHICH
 * instance to read; the list says WHICH OF ITS CONNECTIONS this input is about — every connection in it,
 * or the members of one energy hub. Neither is captured: an {@link InputCatalog} is built once per session
 * and answers for whatever model and connections it is handed, which is what lets the main dashboard's
 * sliders and the hub's be the same objects rather than two parallel sets. The list is
 * {@link GridConnectionScopes}' business to build and {@link GridConnectionFilters}' to narrow.
 *
 * <p>The typed {@code GET /catalog} mapper ({@code energy.lux.mapper.CatalogMapper}) reads the record
 * components directly, so the endpoint call tree stays strongly typed.
 */
public record InputDef(
    String id,
    String label,
    String group,
    double min,
    double max,
    double step,
    double defaultValue,
    String unit,
    InputType kind,
    Reader reader,
    Effect effect,
    List<String> options,
    RangeReader range,
    boolean disabled,
    String disabledReason,
    Presence presence
) {
    /// Constructor for Sliders
    public InputDef(String id, String label, String group, double min, double max, double step,
                    double defaultValue, String unit, InputType kind, Reader reader, Effect effect, RangeReader rangeReader) {
        if (kind != InputType.SLIDER) {
            throw new RuntimeException(String.format("Wrong Constructor for InputType: %s. This Constructor is for %s", kind, InputType.SLIDER));
        }
        this(id, label, group, min, max, step, defaultValue, unit, kind, reader, effect, null, rangeReader, false, null, null);
    }
    /// Constructor for Dropdown Menu's
    public InputDef(String id, String label, String group, double defaultValue, InputType kind, Reader reader, Effect effect,
                     List<String> options) {
        if (kind != InputType.ENUM) {
            throw new RuntimeException(String.format("Wrong Constructor for InputType: %s. This Constructor is for %s", kind, InputType.ENUM));
        }
        this(id, label, group, 0, options.size(), 1, defaultValue, null, kind, reader, effect, options, null, false, null, null);
    }
    /// Constructor for Checkboxes
    public InputDef(String id, String label, String group, double defaultValue, InputType kind, Reader reader, Effect effect) {
        if (kind != InputType.CHECKBOX) {
            throw new RuntimeException(String.format("Wrong Constructor for InputType: %s. This Constructor is for %s", kind, InputType.CHECKBOX));
        }
        this(id, label, group, 0, 1, 1, defaultValue, null, kind, reader, effect, null, null, false, null, null);
    }

    /**
     * The same input, served only when {@code presence} says so.
     *
     * <p>Written as a wither rather than a fourth constructor per kind so a gated input still reads as the
     * input plus its condition: {@code createCompanyTruckSlider().withPresence((m, gcs) -> hasTrucks(…))}.
     */
    public InputDef withPresence(Presence presence) {
        return new InputDef(id, label, group, min, max, step, defaultValue, unit, kind,
                reader, effect, options, range, disabled, disabledReason, presence);
    }

    /** Is this input served for this model and these connections? An input with no {@link Presence} always is. */
    public boolean isPresent(EnergyModel em, List<GridConnection> gridConnections) {
        return presence == null || presence.isPresent(em, gridConnections);
    }

    @FunctionalInterface
    public interface Reader {
        double read(EnergyModel em, List<GridConnection> gridConnections);
    }

    @FunctionalInterface
    public interface Effect {
        void apply(EnergyModel em, double value, List<GridConnection> gridConnections);
    }

    @FunctionalInterface
    public interface RangeReader {
        double[] read(EnergyModel em, List<GridConnection> gridConnections);
    }

    /**
     * Whether an input exists for a given scope at all.
     *
     * <p>These are the composition gates {@code f_initializeElectricityPages} and its siblings apply —
     * "no houses, no household page", "no company owns a truck, no truck sliders". They used to run once
     * when the catalog was built, which is why a narrower set of connections needed a whole second catalog.
     * Asked per request instead, one catalog serves both the area and a hub, and an input the hub has
     * nothing for is simply not in its document — nor reachable by a write, since
     * {@code DashboardInputs.applyValue} asks the same question before it applies anything.
     */
    @FunctionalInterface
    public interface Presence {
        boolean isPresent(EnergyModel em, List<GridConnection> gridConnections);
    }
}
