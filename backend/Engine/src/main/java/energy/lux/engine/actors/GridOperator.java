package energy.lux.engine.actors;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.*;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import java.util.*;

public class GridOperator extends Actor {
    public EnergyModel energyModel;
    public AgentLink connections = new AgentLink();
    public double congestionAllowanceLevel_kW = 0;
    public double congestionPriceConsumption_eurpkWh;
    public double congestionThreshold_fr = 0.0;
    public boolean applyCongestionPriceWithConsumption = false;
    public boolean applyCongestionPriceWithProduction = false;
    public double congestionPriceProduction_eurpkWh;
    public double congestionPrice_eurpkWh = 0.2;
    public boolean hasCongestionPricing = false;
    public String actorID;
    public String actorType;
    public String parentActorID;
    public ConnectionOwner parentActor;
    public double capacitypricingHouseholds_kW;
    public double capacitypricingHouseholds_eur;
    public boolean hasCapacityPricing;
    public boolean hasCongestionPricing2;
    public ArrayList<GridNode> electricityGridNodes = new ArrayList<>();
    public ArrayList<GridNode> congestedGridNodesProduction = new ArrayList<>();
    public ArrayList<GridNode> congestedGridNodesConsumption = new ArrayList<>();
    public ArrayList<GridNode> heatGridNodes = new ArrayList<>();

    public void updateCongestionTariff() {
        for (GridNode n : electricityGridNodes) {
            double currentLoad_kW = n.filteredLoadCongestionPricing_kW;

            if (abs(currentLoad_kW) > congestionThreshold_fr * n.capacity_kW) {
                n.congested = true;
                n.currentCongestionPrice_eurpkWh = signum(currentLoad_kW) * (abs(currentLoad_kW) / n.capacity_kW - congestionThreshold_fr) / (1 - congestionThreshold_fr) * congestionPrice_eurpkWh;
                n.setCongestionTariff(n.currentCongestionPrice_eurpkWh);
                if (currentLoad_kW > 0) {
                    n.congestionMode = "Overconsumption";
                    // n.setCongestionTariff(n.currentCongestionPrice_eurpkWh);
                } else {
                    n.congestionMode = "Overproduction";
                    // n.setCongestionTariff(-n.currentCongestionPrice_eurpkWh);
                }
                if (!congestedGridNodesConsumption.contains(n)) {
                    congestedGridNodesConsumption.add(n);
                }
            } else {
                if (n.congested) {
                    n.setCongestionTariff(0);
                    n.congested = false;
                    n.congestionMode = "No congestion atm";
                    n.currentCongestionPrice_eurpkWh = 0;
                    if (congestedGridNodesProduction.contains(n)) {
                        congestedGridNodesProduction.remove(congestedGridNodesProduction.indexOf(n));
                    }
                    if (congestedGridNodesConsumption.contains(n)) {
                        congestedGridNodesConsumption.remove(congestedGridNodesConsumption.indexOf(n));
                    }
                }
            }
        }
    }

    // ---- AdditionalClassCode ----
    @Override
    public void onCreate() {
        super.onCreate();

        energyModel.actors.add(this);
    }

    // ---- Functions ----
    public void connectToChild(GridNode connectingChildNode, OL_EnergyCarriers energyType) {
        if (energyType == OL_EnergyCarriers.ELECTRICITY) {
            electricityGridNodes.add(connectingChildNode);
        } else if (energyType == OL_EnergyCarriers.HEAT) {
            heatGridNodes.add(connectingChildNode);
        } else {
            traceln("connectToChild vanuit GridOperator voegt een type Node toe wat geen ELECTRICITY gridNOde is");
        }
    }
}
