package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.uiservices.catalog.CompanyCatalog;
import java.util.List;
import java.util.Map;

/**
 * The company screen — {@code UI_company} — as one category of the {@link InputCatalog}.
 *
 * <p>Every other screen addresses a set of connections; this one addresses exactly ONE ("select a
 * connection, then these controls and these results are that connection's"). So it is the same idea as
 * {@link MainInterfaceInputs} with a list of one, and that is where it is going: its controls become
 * {@link InputDef}s driven by {@code applyValue} over a single connection id, which is the proof that the
 * shape generalises.
 *
 * <p><b>It is not there yet, and this class is deliberately thin about it.</b> The screen's 43 controls
 * live in {@code energy.lux.uiservices.catalog.CompanyCatalog} as a hand-written map, and several of them
 * are not sliders at all — identity fields, the trip configurator, three composite controls with their
 * own {@code OnClickCode}. Porting them needs {@link InputDef} kinds that do not exist yet. What this
 * class buys today is the NAME: the company screen is a category of the catalogue like the other two, so
 * the mappers and the session reach it through {@link InputCatalog#company()} rather than through a
 * static utility, and the port has one seam to change instead of a call graph.
 */
public final class CompanyInputs {

    CompanyInputs() {
    }

    /** Every control of the screen, live or not — the denominator of the coverage statement. */
    public int totalControls() {
        return CompanyCatalog.TOTAL_CONTROLS;
    }

    /**
     * One connection's controls, each with either a live value or the reason it is not served yet. Built
     * per connection and re-read after every mutation, the way the dashboard's document is per model.
     */
    public Map<String, Object> toMap(EnergyModel em, GridConnection gridConnection) {
        return CompanyCatalog.toMap(em, gridConnection);
    }

    /**
     * Apply values to one connection; answers the ids it actually applied.
     *
     * <p>Still a map rather than {@code MainInterfaceInputs.applyValue}'s single value: the company screen's
     * controls are not {@link InputDef}s, so there is no ordered list to walk and no presence to ask.
     * It gains both with the port.
     */
    public List<String> applyValues(EnergyModel em, GridConnection gridConnection, Map<String, Double> values) {
        return CompanyCatalog.applyValues(em, gridConnection, values);
    }
}
