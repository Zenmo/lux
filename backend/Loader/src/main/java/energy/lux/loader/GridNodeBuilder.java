package energy.lux.loader;

import java.util.List;
import java.util.Set;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.actors.GridOperator;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.loader.datarecords.GridNodeData;
import energy.lux.loader.ProjectSettings;

/**
 * The grid layer, extracted from {@link Loader}: the single {@link GridOperator} and the
 * {@link GridNode} population it owns.
 *
 * <p><b>ORDER:</b> {@code createGridOperator} must run before {@code f_createGridNodes} — every node
 * takes its owner from {@code findGridOperator}, which looks the operator up in {@code pop_gridOperators}
 * by actor id. And the nodes must precede every GridConnection: creation order is the balance-loop order, and
 * the {@code c_gridNodeIDsInScope} set passed in (filled here) is what the subscope checks read.
 *
 * <p><b>NOT PORTED</b> (no headless implementation exists): {@code f_createGISNodesTokens},
 * {@code f_addGridNodeProfile} and {@code f_getGNTotalPV_kWp}. The gridnode-profile path is the reason
 * {@code p_profileType} is always {@code NO_PROFILE} headless — see the branches keyed on it in
 * {@code f_iEAGenericCompanies} / {@code f_addPVToHouses}, which take their non-profile arm for both demos.
 *
 * <p><i>PORT-DOC (bucket B) — written for the lux2 port, not AnyLogic-era text.</i>
 */
public final class GridNodeBuilder {

    public GridNodeBuilder() {
    }

    /** f_createEnergyActors (Functions.java:746): one GridOperator; coop/supplier only if configured (null here). */
    public void createGridOperator(ProjectSettings project, EnergyModel energyModel) {
        GridOperator go = energyModel.add_pop_gridOperators();
        go.energyModel = energyModel;
        go.onCreate();
        go.p_actorID = project.grid_operator().toString();
        go.p_hasCongestionPricing = project.has_congestion_pricing();
    }

    /** f_createGridNodes (Functions.java:75): pop_gridNodes in creation order; fills c_gridNodeIDsInScope. */
    public void f_createGridNodes(List<GridNodeData> c_gridNode_data, ProjectSettings project, EnergyModel energyModel,
                                  Set<String> c_gridNodeIDsInScope) {
        GridOperator gridOperator = findGridOperator(project, energyModel);
        for (GridNodeData gnd : c_gridNode_data) {
            if (!SubScope.f_isGridNodeInSubScope(gnd)) continue;
            if (!gnd.status()) continue;
            GridNode GN = energyModel.add_pop_gridNodes();
            GN.energyModel = energyModel;
            GN.p_gridNodeID = gnd.gridnode_id();
            c_gridNodeIDsInScope.add(GN.p_gridNodeID);
            GN.p_capacity_kW = gnd.capacity_kw();
            GN.p_originalCapacity_kW = GN.p_capacity_kW;
            GN.p_realCapacityAvailable = gnd.is_capacity_available();
            GN.p_description = gnd.description();
            GN.p_parentNodeID = gnd.parent_node_id();
            GN.p_ownerGridOperator = gridOperator;
            GN.p_nodeType = gnd.type();
            switch (gnd.type()) {
                case LVLV: case MVLV: case SUBMV: case MVMV: case HVMV:
                    GN.p_energyCarrier = OL_EnergyCarriers.ELECTRICITY;
                    break;
                default:
                    // "There is a gridnode in your input file with an incorrect node type" (faithful traceln)
                    break;
            }
            GN.p_latitude = gnd.latitude();
            GN.p_longitude = gnd.longitude();
            GN.setLatLon(GN.p_latitude, GN.p_longitude);   // faithful to loader Functions.java:122 (stores position for nearest-trafo)
            gridOperator.c_electricityGridNodes.add(GN);
            // GIS region / service area / gridnode profile: omitted headless (client-side / null in this dataset)
        }
    }

    private GridOperator findGridOperator(ProjectSettings project, EnergyModel energyModel) {
        return energyModel.pop_gridOperators.stream()
                .filter(p -> p.p_actorID.equals(project.grid_operator().toString()))
                .findFirst().orElse(null);
    }
}
