package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.uiservices.engineinterfaces.electricity.collective.CustomGcUtil;
import energy.lux.uiservices.engineinterfaces.electricity.collective.custombattery.CustomBatteryAddButton;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customsolarfarm.CustomSolarfarmAddButton;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customwindfarm.CustomWindfarmAddButton;
import java.util.List;

/**
 * What happens to a solar park, wind park or battery the user draws on the map: how it is added, which drawn
 * shapes are allowed, its settings, and how it is removed. Each method does what lux does by default. A project
 * changes a step by overriding its method and handing its own version to {@link InputCatalogFactory}.
 *
 * <p>One instance serves every session of a dataset, so it holds no state.
 */
public class CustomGcActions {

    public GridConnection addSolarfarm(EnergyModel em, double[] ring, String gridNodeId) {
        return CustomSolarfarmAddButton.add(em, ring, gridNodeId);
    }

    public GridConnection addWindfarm(EnergyModel em, double lat, double lon, String gridNodeId) {
        return CustomWindfarmAddButton.add(em, lat, lon, gridNodeId);
    }

    public GridConnection addBattery(EnergyModel em, double lat, double lon, String gridNodeId) {
        return CustomBatteryAddButton.add(em, lat, lon, gridNodeId);
    }

    /** What is wrong with a drawn shape, or null when a solar park can be made from it. */
    public String shapeProblem(double[] ring) {
        return CustomSolarfarmAddButton.shapeProblem(ring);
    }

    /** The fewest corners a drawn shape may have. */
    public int minCorners() {
        return CustomSolarfarmAddButton.MIN_POLYGON_VERTICES;
    }

    /** The settings of one kind of drawn asset, in the order they are shown. */
    public List<InputDef> inputsOf(OL_GISObjectType kind) {
        return CustomGcInputs.inputsOf(kind);
    }

    /**
     * Applies one setting to one drawn asset, looked up in {@link #inputsOf} for its kind. A setting of another
     * kind is ignored.
     *
     * @return whether anything was applied
     */
    public boolean applyValue(EnergyModel em, GridConnection gc, String inputId, double value) {
        for (InputDef d : inputsOf(CustomGcUtil.kindOf(gc))) {
            if (d.id().equals(inputId)) {
                d.effect().apply(em, value, List.of(gc));
                return true;
            }
        }
        return false;
    }

    /** @return false when no drawn asset has this id */
    public boolean remove(EnergyModel em, String gcId) {
        return CustomGcUtil.remove(em, gcId);
    }

    /** Removes every drawn asset, each one through {@link #remove}. */
    public void removeAll(EnergyModel em) {
        for (GridConnection gc : CustomGcUtil.list(em)) {
            remove(em, gc.p_gridConnectionID);
        }
    }
}
