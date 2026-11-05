package energy.lux.uiservices.engineinterfaces.electricity.region;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.J_EAProduction;
import energy.lux.engine.gridconnections.GCNeighborhood;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.utils.DoubleCompare;
import energy.lux.inputs.ElectricitySliderIds;
import energy.lux.loader.temporary.LoaderRandom;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDef;
import energy.lux.uiservices.inputs.InputType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveNeighborhoods;
import static java.lang.Math.abs;
import static java.lang.Math.max;
import static java.lang.Math.min;

public class RegionSolarfarmSlider implements I_InputDefImplementation {
    public static final String ADDITIONAL_SOLARFIELD_NAME = "Additional PV park";
    public static final double AVG_SOLARFIELD_SIZE_HA = 10;

    private final LoaderRandom rng;

    public RegionSolarfarmSlider( LoaderRandom rng) {
        this.rng = rng;
    }

    @Override
    public String getDutchDescription() {
        return null;
    }

    @Override
    public String getEnglishDescription() {
        return null;
    }

    @Override
    public InputDef getInputDef() {
        return new InputDef(
                ElectricitySliderIds.REGION_SOLARFIELDS_HA,
                "Zon op land",
                "Solar farms",
                "el_region_production",
                0,
                1000,
                1,
                0,
                "ha",
                InputType.SLIDER,
                (m, gcs) -> totalSolarfields_ha(m, getActiveNeighborhoods(gcs)),
                (m, v, gcs) -> setTotalSolarfields_ha(
                        m,
                        v,
                        getActiveNeighborhoods(gcs),
                        this.rng
                ),
                null
        );
    }

    public static double totalSolarfields_ha(EnergyModel em, List<GCNeighborhood> neighborhoods) {
        return existingSolarfields_ha(em, neighborhoods) + additionalSolarfields_ha(em, neighborhoods);
    }

    public static void setTotalSolarfields_ha(EnergyModel em, double sliderValue_ha, List<GCNeighborhood> neighborhoods, LoaderRandom rng) {
        setAdditionalSolarfields_ha(em, max(0, sliderValue_ha - existingSolarfields_ha(em, neighborhoods)), neighborhoods, rng);
    }

    public static double existingSolarfields_ha(EnergyModel em, List<GCNeighborhood> neighborhoods) {
        double existingLargeScalePV_ha = 0;
        for (GCNeighborhood NBH : neighborhoods) {
            for (J_EAProduction existingSolarfield : NBH.existingSolarfarms) {
                existingLargeScalePV_ha += existingSolarfield.getCapacityElectric_kW() / em.avgc_data.avgSolarFieldPower_kWppha();
            }
        }
        return existingLargeScalePV_ha;
    }

    public static double additionalSolarfields_ha(EnergyModel em, List<GCNeighborhood> neighborhoods) {
        double totalLargeScalePV_ha = 0;
        for (J_EAProduction PV_EA_largeScale : additionalSolarfields(neighborhoods)) {
            totalLargeScalePV_ha += PV_EA_largeScale.getCapacityElectric_kW() / em.avgc_data.avgSolarFieldPower_kWppha();
        }
        return totalLargeScalePV_ha;
    }

    public static void setAdditionalSolarfields_ha(EnergyModel em, double sliderValue_ha, List<GCNeighborhood> neighborhoods, LoaderRandom rng) {
        List<J_EAProduction> c_additionalSolarFields = additionalSolarfields(neighborhoods);
        Collections.reverse(c_additionalSolarFields);

        double deltaCapacity_kW = em.avgc_data.avgSolarFieldPower_kWppha() * (sliderValue_ha - additionalSolarfields_ha(em, neighborhoods));
        double averageSolarFieldCapacity_kW = AVG_SOLARFIELD_SIZE_HA * em.avgc_data.avgSolarFieldPower_kWppha();

        if (c_additionalSolarFields.size() > 0) {
            J_EAProduction latestCreatedSolarField = c_additionalSolarFields.get(0);
            double capacityLatestCreatedSolarField_kW = latestCreatedSolarField.getCapacityElectric_kW();

            if (capacityLatestCreatedSolarField_kW < averageSolarFieldCapacity_kW) {
                if (DoubleCompare.greaterThanZero(deltaCapacity_kW)) {
                    double additionalCapacity_kW = min(deltaCapacity_kW, averageSolarFieldCapacity_kW - capacityLatestCreatedSolarField_kW);
                    latestCreatedSolarField.setCapacityElectric_kW(capacityLatestCreatedSolarField_kW + additionalCapacity_kW, (GridConnection) latestCreatedSolarField.getOwner());
                    deltaCapacity_kW -= additionalCapacity_kW;
                }
                else if (DoubleCompare.lessThanZero(deltaCapacity_kW)) {
                    if (abs(deltaCapacity_kW) >= capacityLatestCreatedSolarField_kW) {
                        latestCreatedSolarField.removeEnergyAsset();
                        c_additionalSolarFields.remove(0);
                        deltaCapacity_kW += capacityLatestCreatedSolarField_kW;
                    }
                    else {
                        latestCreatedSolarField.setCapacityElectric_kW(capacityLatestCreatedSolarField_kW - abs(deltaCapacity_kW), (GridConnection) latestCreatedSolarField.getOwner());
                        deltaCapacity_kW = 0;
                    }
                }
            }
        }

        List<GCNeighborhood> neighborhoodsWithGIS = new ArrayList<>(neighborhoods.stream().filter(x -> x.c_connectedGISObjects.size() > 0).toList());
        while (DoubleCompare.greaterThanZero(deltaCapacity_kW)) {
            if (neighborhoodsWithGIS.isEmpty()) {
                throw new IllegalStateException("No neighborhood with a GIS object to place an additional solar field in.");
            }
            GCNeighborhood GC_NBH = neighborhoodsWithGIS.get(rng.uniformDiscr(0, neighborhoodsWithGIS.size() - 1));
            double newSolarFieldCapacity_kW = min(averageSolarFieldCapacity_kW, deltaCapacity_kW);
            J_EAProduction additionalSolarField = new J_EAProduction(GC_NBH, OL_EnergyAssetType.PHOTOVOLTAIC, ADDITIONAL_SOLARFIELD_NAME, OL_EnergyCarriers.ELECTRICITY, newSolarFieldCapacity_kW, em.p_timeParameters, em.pp_PVProduction35DegSouth_fr);
            c_additionalSolarFields.add(0, additionalSolarField);
            deltaCapacity_kW -= newSolarFieldCapacity_kW;
        }

        while (DoubleCompare.lessThanZero(deltaCapacity_kW) && !c_additionalSolarFields.isEmpty()) {
            J_EAProduction removableSolarField = c_additionalSolarFields.get(0);
            double capacityRemovableSolarField_kW = removableSolarField.getCapacityElectric_kW();
            if (capacityRemovableSolarField_kW > abs(deltaCapacity_kW)) {
                removableSolarField.setCapacityElectric_kW(capacityRemovableSolarField_kW - abs(deltaCapacity_kW), (GridConnection) removableSolarField.getOwner());
                deltaCapacity_kW = 0;
            }
            else {
                removableSolarField.removeEnergyAsset();
                c_additionalSolarFields.remove(0);
                deltaCapacity_kW += capacityRemovableSolarField_kW;
            }
        }
    }

    private static List<J_EAProduction> additionalSolarfields(List<GCNeighborhood> neighborhoods) {
        List<J_EAProduction> solarfields = new ArrayList<>();
        for (GCNeighborhood NBH : neighborhoods) {
            for (J_EAProduction EA : NBH.c_productionAssets) {
                if (EA.getEAType() == OL_EnergyAssetType.PHOTOVOLTAIC && EA.getName().equals(ADDITIONAL_SOLARFIELD_NAME)) {
                    solarfields.add(EA);
                }
            }
        }
        return solarfields;
    }
}
