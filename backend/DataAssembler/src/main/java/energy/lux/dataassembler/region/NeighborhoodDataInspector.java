package energy.lux.dataassembler.region;

/**
 * Parked while the region set moves over to this module.
 *
 * It used to read the loader's GCNeighbourhoodData, which this module cannot see and no longer matches:
 * urbanityDegree, averageElectricityFeedInHouseholds_kWhpHousehold, numberOfSolarInstallations, solarWoningen_kWp,
 * dataFilledFromMunicipalityAverage and energyDemandSectorEquallyDistributed have all left that record.
 * The whole body is kept verbatim below, commented out, so the report it produced is there to rebuild from
 * once it reads the assembled CSV instead.
 */
public final class NeighborhoodDataInspector {

	private NeighborhoodDataInspector() {}

//import java.util.Collection;
//import java.util.Locale;
//
//import energy.lux.engine.dataclasses.VehicleFleetData;
//import energy.lux.loader.datarecords.GCNeighbourhoodData;
//import energy.lux.loader.datarecords.SolarfarmData;
//import energy.lux.loader.datarecords.WindfarmData;
//
///**
// * Region-wide "does this loaded data look right" dump for GCNeighbourhoodData,
// * covering fields from both data_Generic (CBS kerncijfers, Hoofdverwarmingsinstallaties,
// * RDW/ElaadNL vehicle fleets) and data_Drechtsteden (WEQ district-heating planning,
// * rooftop-solar potential) sources, right after the neighbourhood CSV is parsed --
// * before any scenario has been computed.
// *
// * Hand-picked, not reflection-based like EntityInspector: GCNeighbourhoodData carries
// * ~150 fields, most identity/geometry/raw-CBS-detail with no meaningful region-wide
// * aggregate. Only fields that roll up into an energy-system total or fraction are
// * included here -- a field missing from this dump was left out on purpose, not
// * forgotten. See EntityInspector.describe(...) for a full one-record dump.
// *
// * Fraction fields are weighted by the count they describe: household heating mix by
// * households, agriculture/industry/services heating mix by that sector's own company-
// * location count, vehicle drivetrain mix by that category's own total -- all real
// * counts already on the record itself, not looked up elsewhere -- so a 50-household
// * neighbourhood doesn't get the same influence on the regional figure as a 5,000-household one.
// */
//public final class NeighborhoodDataInspector {
//
//    private NeighborhoodDataInspector() {}
//
//    public static String describeRegion(Collection<GCNeighbourhoodData> neighborhoods) {
//        if (neighborhoods == null || neighborhoods.isEmpty()) return "(no neighbourhoods)";
//
//        int n = neighborhoods.size();
//
//        long households = 0, population = 0, housingStock = 0;
//
//        long companiesA = 0, companiesBF = 0, companiesServices = 0, companiesTotal = 0;
//
//        double hhGas = 0, hhHybrid = 0, hhElectric = 0, hhDistrict = 0, hhLowTemp = 0, hhWeight = 0, hhElectricWeight = 0;
//        double agGas = 0, agHybrid = 0, agElectric = 0, agDistrict = 0, agWeight = 0;
//        double inGas = 0, inHybrid = 0, inElectric = 0, inDistrict = 0, inWeight = 0;
//        double svGas = 0, svHybrid = 0, svElectric = 0, svDistrict = 0, svLowTemp = 0, svWeight = 0;
//
//        long carsTotal = 0, carsElectric = 0, carsHydrogen = 0, carsHybrid = 0, carsDiesel = 0;
//        long vansTotal = 0, vansElectric = 0, vansHydrogen = 0, vansHybrid = 0, vansDiesel = 0;
//        long trucksTotal = 0, trucksElectric = 0, trucksHydrogen = 0, trucksHybrid = 0, trucksDiesel = 0;
//
//        double rooftopPVInstalledSmall_kW = 0, rooftopPVInstalledLarge_kW = 0;
//        double rooftopPVPotentialSmall_kW = 0, rooftopPVPotentialLarge_kW = 0;
//        int windTurbineCount = 0, solarPlantCount = 0;
//        double windTurbineCapacity_kW = 0, solarPlantCapacity_kW = 0;
//
//        double electricityDemandGU_kWh = 0, gasDemandGU_m3 = 0, gridCapacityDelivery_kW = 0;
//        double gridCapacityFeedIn_kW = 0;
//        double districtHeatingPlannedTotal_totWEQ = 0;
//
//        int municipalityAverageFallback = 0, unlinkedGridnode = 0;
//
//        for (GCNeighbourhoodData nbh : neighborhoods) {
//            households += nbh.nbOfHouseholds();
//            population += nbh.population();
//            housingStock += nbh.housingStock();
//
//            long services = nbh.nbOfCompanyLocationsGI() + nbh.nbOfCompanyLocationsHJ() + nbh.nbOfCompanyLocationsKL() + nbh.nbOfCompanyLocationsMN() + nbh.nbOfCompanyLocationsOQ() + nbh.nbOfCompanyLocationsRU();
//            companiesA += nbh.nbOfCompanyLocationsA();
//            companiesBF += nbh.nbOfCompanyLocationsBF();
//            companiesServices += services;
//            companiesTotal += nbh.nbOfCompanyLocationsTotal();
//
//            double hhW = nbh.nbOfHouseholds();
//            hhGas += nbh.householdNaturalGasBurner_fr() * hhW;
//            hhHybrid += nbh.householdHybridHeatPump_fr() * hhW;
//            if (nbh.householdElectricHeatPump_fr() != null) { hhElectric += nbh.householdElectricHeatPump_fr() * hhW; hhElectricWeight += hhW; }
//            hhDistrict += nbh.householdDistrictHeating_fr() * hhW;
//            hhLowTemp += nbh.householdLowTempDistrictHeating_fr() * hhW;
//            hhWeight += hhW;
//
//            double agW = nbh.nbOfCompanyLocationsA();
//            agGas += nbh.agricultureNaturalGasBurner_fr() * agW;
//            agHybrid += nbh.agricultureHybridHeatPump_fr() * agW;
//            agElectric += nbh.agricultureElectricHeatPump_fr() * agW;
//            agDistrict += (nbh.agricultureDistrictHeating_fr() + nbh.agricultureLowTempDistrictHeating_fr()) * agW;
//            agWeight += agW;
//
//            double inW = nbh.nbOfCompanyLocationsBF();
//            inGas += nbh.industryNaturalGasBurner_fr() * inW;
//            inHybrid += nbh.industryHybridHeatPump_fr() * inW;
//            inElectric += nbh.industryElectricHeatPump_fr() * inW;
//            inDistrict += (nbh.industryDistrictHeating_fr() + nbh.industryLowTempDistrictHeating_fr()) * inW;
//            inWeight += inW;
//
//            double svW = services;
//            svGas += nbh.servicesNaturalGasBurner_fr() * svW;
//            svHybrid += nbh.servicesHybridHeatPump_fr() * svW;
//            svElectric += nbh.servicesElectricHeatPump_fr() * svW;
//            svDistrict += nbh.servicesDistrictHeating_fr() * svW;
//            svLowTemp += nbh.servicesLowTempDistrictHeating_fr() * svW;
//            svWeight += svW;
//
//            VehicleFleetData companyCars = nbh.companyCars(), personalCars = nbh.personalCars(), vanFleet = nbh.vans(), truckFleet = nbh.trucks();
//            carsElectric += orZero(companyCars.numberOfElectric()) + orZero(personalCars.numberOfElectric()); carsHydrogen += orZero(companyCars.numberOfHydrogen()) + orZero(personalCars.numberOfHydrogen()); carsHybrid += orZero(companyCars.numberOfHybrid()) + orZero(personalCars.numberOfHybrid()); carsDiesel += orZero(companyCars.numberOfDiesel()) + orZero(personalCars.numberOfDiesel()) + orZero(companyCars.numberOfGasoline()) + orZero(personalCars.numberOfGasoline());
//            carsTotal += companyCars.total() + personalCars.total();
//
//            vansElectric += orZero(vanFleet.numberOfElectric()); vansHydrogen += orZero(vanFleet.numberOfHydrogen()); vansHybrid += orZero(vanFleet.numberOfHybrid()); vansDiesel += orZero(vanFleet.numberOfDiesel()) + orZero(vanFleet.numberOfGasoline());
//            vansTotal += vanFleet.total();
//
//            trucksElectric += orZero(truckFleet.numberOfElectric()); trucksHydrogen += orZero(truckFleet.numberOfHydrogen()); trucksHybrid += orZero(truckFleet.numberOfHybrid()); trucksDiesel += orZero(truckFleet.numberOfDiesel()) + orZero(truckFleet.numberOfGasoline());
//            trucksTotal += truckFleet.total();
//
//            rooftopPVInstalledSmall_kW += nbh.rooftopSolarInstalledCapacityHouses_kW();
//            rooftopPVInstalledLarge_kW += nbh.rooftopSolarInstalledCapacityCompanies_kW();
//            rooftopPVPotentialSmall_kW += nbh.rooftopSolarPotentialHouses_kW();
//            rooftopPVPotentialLarge_kW += nbh.rooftopSolarPotentialCompanies_kW();
//
//            if (nbh.windfarms() != null) {
//                for (WindfarmData wt : nbh.windfarms()) {
//                    windTurbineCount++;
//                    windTurbineCapacity_kW += wt.capacity_electric_kw();
//                }
//            }
//            if (nbh.solarfarms() != null) {
//                for (SolarfarmData sp : nbh.solarfarms()) {
//                    solarPlantCount++;
//                    solarPlantCapacity_kW += sp.capacity_electric_kw();
//                }
//            }
//
//            electricityDemandGU_kWh += nbh.electricityDemandSectorGI_kWh() + nbh.electricityDemandSectorHJ_kWh() + nbh.electricityDemandSectorKL_kWh() + nbh.electricityDemandSectorMN_kWh() + nbh.electricityDemandSectorOQ_kWh() + nbh.electricityDemandSectorRU_kWh();
//            gasDemandGU_m3 += nbh.gasDemandSectorGI_m3() + nbh.gasDemandSectorHJ_m3() + nbh.gasDemandSectorKL_m3() + nbh.gasDemandSectorMN_m3() + nbh.gasDemandSectorOQ_m3() + nbh.gasDemandSectorRU_m3();
//            gridCapacityDelivery_kW += nbh.gridCapacityDelivery_kW();
//            gridCapacityFeedIn_kW += nbh.gridCapacityFeedIn_kW();
//
//            districtHeatingPlannedTotal_totWEQ += nbh.regionScenarioData().districtHeatingTotal_totalWEQ();
//
//            if (nbh.dataFilledFromMunicipalityAverage()) municipalityAverageFallback++;
//            if (nbh.gridnode_id() == null || nbh.gridnode_id().isEmpty()) unlinkedGridnode++;
//        }
//
//        StringBuilder sb = new StringBuilder("GCNeighbourhoodData region aggregate over " + n + " neighbourhoods:\n");
//
//        sb.append("-- Population & housing --\n");
//        sb.append(String.format(Locale.ROOT, "  households=%d population=%d housingStock=%d%n", households, population, housingStock));
//
//        sb.append("-- Companies --\n");
//        sb.append(String.format(Locale.ROOT, "  total=%d  agriculture(A)=%d industry(BF)=%d services(GI-RU)=%d%n",
//                companiesTotal, companiesA, companiesBF, companiesServices));
//
//        sb.append("-- Heating mix (regionPct, weighted) --\n");
//        appendHeatingLine(sb, "households  ", hhGas, hhHybrid, hhElectric, hhDistrict, hhLowTemp, hhWeight, hhElectricWeight);
//        appendHeatingLine(sb, "agriculture ", agGas, agHybrid, agElectric, agDistrict, 0, agWeight, agWeight);
//        appendHeatingLine(sb, "industry    ", inGas, inHybrid, inElectric, inDistrict, 0, inWeight, inWeight);
//        appendHeatingLine(sb, "services    ", svGas, svHybrid, svElectric, svDistrict, svLowTemp, svWeight, svWeight);
//
//        sb.append("-- Vehicle fleets (region totals + drivetrain mix) --\n");
//        appendFleetLine(sb, "cars  ", carsTotal, carsElectric, carsHydrogen, carsHybrid, carsDiesel);
//        appendFleetLine(sb, "vans  ", vansTotal, vansElectric, vansHydrogen, vansHybrid, vansDiesel);
//        appendFleetLine(sb, "trucks", trucksTotal, trucksElectric, trucksHydrogen, trucksHybrid, trucksDiesel);
//
//        sb.append("-- Solar & wind --\n");
//        sb.append(String.format(Locale.ROOT, "  rooftop PV installed: small=%.1f kW large=%.1f kW (total=%.1f kW)%n",
//                rooftopPVInstalledSmall_kW, rooftopPVInstalledLarge_kW, rooftopPVInstalledSmall_kW + rooftopPVInstalledLarge_kW));
//        sb.append(String.format(Locale.ROOT, "  rooftop PV potential: small=%.1f kW large=%.1f kW (total=%.1f kW)%n",
//                rooftopPVPotentialSmall_kW, rooftopPVPotentialLarge_kW, rooftopPVPotentialSmall_kW + rooftopPVPotentialLarge_kW));
//        sb.append(String.format(Locale.ROOT, "  land-based wind: %d turbines, %.1f kW  |  land-based solar: %d plants, %.1f kW%n",
//                windTurbineCount, windTurbineCapacity_kW, solarPlantCount, solarPlantCapacity_kW));
//
//        sb.append("-- Demand & capacity --\n");
//        sb.append(String.format(Locale.ROOT, "  electricityDemandGU=%.0f kWh  gasDemandGU=%.0f m3  gridCapacityDelivery=%.1f kW gridCapacityFeedIn=%.1f kW%n",
//                electricityDemandGU_kWh, gasDemandGU_m3, gridCapacityDelivery_kW, gridCapacityFeedIn_kW));
//
//        sb.append("-- District heating planning (WEQ) --\n");
//        sb.append(String.format(Locale.ROOT, "  districtHeatingTotal_totalWEQ=%.1f (sum across households+utility, combined h35/h50 scenario)%n",
//                districtHeatingPlannedTotal_totWEQ));
//
//        sb.append("-- Data quality --\n");
//        sb.append(String.format(Locale.ROOT, "  %d/%d neighbourhoods filled from municipality-average fallback (dataFilledFromMunicipalityAverage)%n",
//                municipalityAverageFallback, n));
//        sb.append(String.format(Locale.ROOT, "  %d/%d neighbourhoods without a resolved gridnode_id (voedingsgebied_id missing or not loaded)%n",
//                unlinkedGridnode, n));
//
//        return sb.toString();
//    }
//
//    private static void appendHeatingLine(StringBuilder sb, String label, double gas, double hybrid,
//                                           double electric, double district, double lowTemp, double weight, double electricWeight) {
//        sb.append(String.format(Locale.ROOT,
//                "  %s gas=%.1f%% hybridHP=%.1f%% electricHP=%s districtHeat=%.1f%% lowTempDH=%.1f%%%n",
//                label, pct(gas, weight), pct(hybrid, weight), electricWeight <= 0 ? "onbekend" : String.format(Locale.ROOT, "%.1f%%", pct(electric, electricWeight)), pct(district, weight), pct(lowTemp, weight)));
//    }
//
//    private static void appendFleetLine(StringBuilder sb, String label, long total, long electric,
//                                         long hydrogen, long hybrid, long diesel) {
//        sb.append(String.format(Locale.ROOT,
//                "  %s total=%-7d electric=%.1f%% hydrogen=%.1f%% hybrid=%.1f%% diesel/petrol=%.1f%%%n",
//                label, total, pct(electric, total), pct(hydrogen, total), pct(hybrid, total), pct(diesel, total)));
//    }
//
//    /** weight/count-safe percentage: returns 0.0 (not NaN) when the denominator is 0. */
//    private static double pct(double numerator, double denominator) {
//        return denominator <= 0 ? 0.0 : 100.0 * numerator / denominator;
//    }
//
//    private static int orZero(Integer v) { return v == null ? 0 : v; }
//}
}
