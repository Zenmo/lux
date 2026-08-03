package energy.lux.Engine.Actors;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.Engine.*;
import energy.lux.Engine.DataClasses.J_ActorData;
import energy.lux.Engine.OptionLists.OL_EnergyCarriers;
import java.util.*;

public class GridOperator extends Actor {
    public EnergyModel energyModel;
    public ZLink connections = new ZLink();
    public double v_congestionAllowanceLevel_kW = 0;
    public double v_congestionPriceConsumption_eurpkWh;
    public double v_congestionThreshold_fr = 0.0;
    public boolean b_applyCongestionPriceWithConsumption = false;
    public boolean b_applyCongestionPriceWithProduction = false;
    public double v_congestionPriceProduction_eurpkWh;
    public J_ActorData j_ActorData;
    public double v_congestionPrice_eurpkWh = 0.2;
    public boolean p_hasCongestionPricing = false;
    public String p_actorID;
    public String p_actorType;
    public String p_parentActorID;
    public ConnectionOwner p_parentActor;
    public double p_capacitypricing_households_kW;
    public double p_capacitypricing_households_eur;
    public boolean p_hasCapacityPricing;
    public boolean p_hasCongestionPricing2;
    public ArrayList<GridNode> c_electricityGridNodes = new ArrayList<>();
    public ArrayList<GridNode> c_congestedGNProduction = new ArrayList<>();
    public ArrayList<GridNode> c_congestedGNConsumption = new ArrayList<>();
    public ArrayList<GridNode> c_heatGridNodes = new ArrayList<>();

    public void f_updateCongestionTariff() {
        for (GridNode n : c_electricityGridNodes) {
            double currentLoad_kW = n.v_filteredLoadCongestionPricing_kW;

            if (abs(currentLoad_kW) > v_congestionThreshold_fr * n.p_capacity_kW) {
                n.v_congested = true;
                n.v_currentCongestionPrice_eurpkWh = signum(currentLoad_kW) * (abs(currentLoad_kW) / n.p_capacity_kW - v_congestionThreshold_fr) / (1 - v_congestionThreshold_fr) * v_congestionPrice_eurpkWh;
                n.f_setCongestionTariff(n.v_currentCongestionPrice_eurpkWh);
                if (currentLoad_kW > 0) {
                    n.v_congestionMode = "Overconsumption";
                    // n.f_setCongestionTariff(n.v_currentCongestionPrice_eurpkWh);
                } else {
                    n.v_congestionMode = "Overproduction";
                    // n.f_setCongestionTariff(-n.v_currentCongestionPrice_eurpkWh);
                }
                if (!c_congestedGNConsumption.contains(n)) {
                    c_congestedGNConsumption.add(n);
                }
            } else {
                if (n.v_congested) {
                    n.f_setCongestionTariff(0);
                    n.v_congested = false;
                    n.v_congestionMode = "No congestion atm";
                    n.v_currentCongestionPrice_eurpkWh = 0;
                    if (c_congestedGNProduction.contains(n)) {
                        c_congestedGNProduction.remove(c_congestedGNProduction.indexOf(n));
                    }
                    if (c_congestedGNConsumption.contains(n)) {
                        c_congestedGNConsumption.remove(c_congestedGNConsumption.indexOf(n));
                    }
                }
            }
        }
    }

    // ---- AdditionalClassCode ----
    @Override
    public void onCreate() {
        super.onCreate();

        energyModel.c_actors.add(this);
    }

    // ---- Functions ----
    public void f_connectToChild(GridNode ConnectingChildNode, OL_EnergyCarriers energyType) {
        if (energyType == OL_EnergyCarriers.ELECTRICITY) {
            c_electricityGridNodes.add(ConnectingChildNode);
        } else if (energyType == OL_EnergyCarriers.HEAT) {
            c_heatGridNodes.add(ConnectingChildNode);
        } else {
            traceln("f_connectToChild vanuit GridOperator voegt een type Node toe wat geen ELECTRICITY gridNOde is");
        }
    }
}
