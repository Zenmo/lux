package energy.lux.loader;

import energy.lux.model.*;

import com.anylogic.engine.TextFile;
import com.anylogic.engine.Utilities;
import static com.anylogic.engine.UtilitiesCollection.findFirst;
import static com.anylogic.engine.UtilitiesCollection.findAll;

import com.zenmo.zummon.companysurvey.Survey;
import com.zenmo.zummon.companysurvey.Address;
import com.zenmo.zummon.companysurvey.PandID;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;

import energy.lux.model.*;
import org.apache.commons.lang3.tuple.Triple;

/**
 * Charging stations, charging sessions and electric vehicles: the {@code f_createChargingStations} block of
 * the loader. Lifted out of {@link HeadlessLoader} unchanged (issue #10).
 *
 * <p><b>Where the name comes from:</b> the AnyLogic function {@code f_createChargingStations}
 * (_alp/Agents/Zero_Loader/Code/Functions.xml), in the canvas group "Create Actor functions".
 *
 * <p>Note on the seam: {@code f_addElectricVehicle} lives here because the charger block is its home in the
 * source file; the petroleum-fuel vehicle ({@code f_addPetroleumFuelVehicle}) sits in {@link CreateHouses},
 * where the source file put it. Both are called from more than one place.
 *
 * <p>Pure move: every member below is byte-identical to the text it had in {@code HeadlessLoader}, apart from
 * the {@code loader.} qualifier on state that stayed behind. Rename freely.
 */
final class CreateChargingStations {

    private final HeadlessLoader loader;

    CreateChargingStations(HeadlessLoader loader) {
        this.loader = loader;
    }

    // ------------------------------------------------------------------ charging stations (f_createChargingStations)

    /** f_createChargingStations (Functions.java:1645). CS1 is the single active charger; GIS stripped. */
    void createChargingStations() {
        int laadpaal_nr = 1;
        for (Chargingstation_data dataChargingStation : loader.chargingstationsInSubScope(loader.db.c_chargingstation_data)) {
            GCPublicCharger chargingStation = loader.energyModel.add_PublicChargers();
            chargingStation.energyModel = loader.energyModel;
            chargingStation.onCreate();
            chargingStation.p_gridConnectionID = dataChargingStation.gc_id();
            chargingStation.p_ownerID = dataChargingStation.owner_id();
            if (dataChargingStation.owner_id() == null) {
                chargingStation.p_ownerID = "Publiek laadpunt " + laadpaal_nr;
                laadpaal_nr++;
            }
            ConnectionOwner owner = loader.energyModel.add_pop_connectionOwners();
            owner.energyModel = loader.energyModel;
            owner.onCreate();
            owner.p_actorID = chargingStation.p_ownerID;
            owner.b_dataSharingAgreed = true;
            chargingStation.p_owner = owner;
            chargingStation.p_address = new J_Address(dataChargingStation.streetname(), dataChargingStation.house_number(),
                    dataChargingStation.house_letter(), dataChargingStation.house_addition(),
                    dataChargingStation.postalcode(), dataChargingStation.city());
            if (dataChargingStation.connection_capacity_kw() != null) {
                double connectionCapacity_kW = dataChargingStation.connection_capacity_kw();
                chargingStation.v_liveConnectionMetaData.setCapacities_kW(connectionCapacity_kW, connectionCapacity_kW, connectionCapacity_kW);
                chargingStation.v_liveConnectionMetaData.setCapacitiesKnown(true, true, true);
            }
            chargingStation.p_parentNodeElectricID = dataChargingStation.gridnode_id();
            chargingStation.v_isActive = dataChargingStation.initially_active();

            double numberOfSockets = dataChargingStation.number_of_sockets() != null ? dataChargingStation.number_of_sockets() : loader.avgc_data.p_defaultNrOfSocketsPerCharger;
            double maxPowerPerSocket_kW = dataChargingStation.power_per_socket_kw() != null ? dataChargingStation.power_per_socket_kw() : loader.avgc_data.p_avgEVMaxChargePowerCar_kW;

            // V1G/V2G capability is hardcoded true in the source (the randomTrue draws are commented out).
            boolean V1GCapable = true;
            boolean V2GCapable = true;
            chargingStation.f_setChargePoint(new J_ChargePoint(V1GCapable, V2GCapable, maxPowerPerSocket_kW));
            // ORDER: setChargePoint BEFORE setChargingManagement (else the latter installs a restriction-free default).
            chargingStation.f_setChargingManagement(new J_ChargingManagementSimple(chargingStation, loader.energyModel.p_timeParameters));

            if (dataChargingStation.uses_charging_sessions()) {
                if (loader.chargerProfilesAvailable()) {
                    int sessionSocketNr = 0;
                    List<J_ChargingSessionData> chargerProfile = f_getChargerProfile();
                    for (int i = 0; i < numberOfSockets; i++) {
                        if (i != 0 && numberOfSockets % i == 0) {      // double-modulo re-draw quirk (bug-for-bug)
                            chargerProfile = f_getChargerProfile();
                            sessionSocketNr = 0;
                        }
                        new J_EAChargingSession(chargingStation, chargerProfile, sessionSocketNr, loader.energyModel.p_timeParameters);
                        sessionSocketNr++;
                    }
                } else {
                    // Safety guard (no longer reached by either demo): sessions requested but no profile pool.
                    // f_getChargerProfile would do uniform_discr(0, -1) -> throw (AnyLogic included), so skip.
                    // BUSINESSPARK has CHARGERPROFILES (takes the branch above); WOONWIJK never requests
                    // sessions — its demo builder skips the USES_CHARGING_SESSIONS column entirely (bug-compat
                    // read in ZeroDatabase.setChargingstation_data), so it takes the default-EV branch below.
                    loader.chargingSessionSkips++;
                }
            } else if (loader.vehicleMobilityAvailable()) {
                // Default-EV branch (source Functions.java:1717-1721) — THIS is where Woonwijk's public-charger
                // load comes from: numberOfSockets(2) x p_defaultNrOfVehiclesPerChargerSocket(2) = 4 default EVs
                // per charger (11 kW / 116 kWh / 0.16 kWh/km), riding trips from the household CSV. Created for
                // ALL 20 chargers in db order (G9..G20 inactive GCs carry no load but DO consume trip-tracker
                // RNG draws — creation-order/RNG-order is load-bearing). Golden: G1..G8 nAssets=4, ~54.6 MWh/yr.
                for (int k = 0; k < numberOfSockets * loader.avgc_data.p_defaultNrOfVehiclesPerChargerSocket; k++) {
                    f_addElectricVehicle(chargingStation, dataChargingStation.vehicle_type(), true, 0, maxPowerPerSocket_kW);
                }
            } else {
                // INPUT-DATA GAP (documented): the default-EV fallback needs the household-trips CSV for the
                // per-vehicle trip tracker (see vehicleMobilityAvailable). Only reached when data_Generic was
                // never fetched; guarded so the loader degrades instead of crashing.
                loader.chargingSessionSkips++;
            }
            // GIS object (polygon/styling) stripped — client-side.
        }
    }

    /** f_getChargerProfile (Functions.java:3232). uniform_discr pool pick WITH removal (branch A) or shared
     *  reference (branch B). The pool {@code db.c_chargerProfiles_data} is mutated by removal. */
    private List<J_ChargingSessionData> f_getChargerProfile() {
        List<J_ChargingSessionData> chargerProfile;
        int randomIndex;
        if (loader.db.c_chargerProfiles_data.size() > 0) {
            randomIndex = loader.random.uniformDiscr(0, loader.db.c_chargerProfiles_data.size() - 1);
            chargerProfile = f_createNewChargerProfile(loader.db.c_chargerProfiles_data.get(randomIndex));
            loader.db.c_chargerProfiles_data.remove(randomIndex);
            loader.energyModel.c_chargerProfiles.add(chargerProfile);
        } else {
            randomIndex = loader.random.uniformDiscr(0, loader.energyModel.c_chargerProfiles.size() - 1);
            chargerProfile = loader.energyModel.c_chargerProfiles.get(randomIndex);
        }
        return chargerProfile;
    }

    /** f_createNewChargerProfile (Functions.java:3219): one J_ChargingSessionData per session-string. */
    private List<J_ChargingSessionData> f_createNewChargerProfile(ChargerProfile_data chargerProfileData) {
        List<String> chargerProfileDataValues = chargerProfileData.valuesList();
        List<J_ChargingSessionData> chargerProfile = new ArrayList<>();
        for (int i = 0; i < chargerProfileDataValues.size(); i++) {
            chargerProfile.add(f_createChargingSession(chargerProfileDataValues.get(i)));
        }
        return chargerProfile;
    }

    /** f_createChargingSession (Functions.java:3200): decode 7 slash fields (field[4] unused), cap the demand,
     *  and draw the per-session V2G capability. */
    private J_ChargingSessionData f_createChargingSession(String chargingSessionData) {
        String[] chargingSessionInfo = chargingSessionData.split("/");
        double startIndex = Double.parseDouble(chargingSessionInfo[0]);
        double endIndex = Double.parseDouble(chargingSessionInfo[1]);
        double chargingDemand_kWh = Double.parseDouble(chargingSessionInfo[2]);
        double batteryCap_kWh = Double.parseDouble(chargingSessionInfo[3]);
        double chargingPower_kW = Double.parseDouble(chargingSessionInfo[5]);
        int socket = Integer.parseInt(chargingSessionInfo[6]);
        boolean isV2GCapable = loader.random.randomTrue(loader.avgc_data.p_v2gProbability);
        double timeStep_h = 0.25;
        // Cap charging demand to what is actually possible: power * (charge interval in quarter-hours) * 0.25 h.
        chargingDemand_kWh = Math.min(chargingPower_kW * (endIndex - startIndex) * 0.25, chargingDemand_kWh);
        return new J_ChargingSessionData(startIndex, endIndex, chargingDemand_kWh, batteryCap_kWh, chargingPower_kW, socket, isV2GCapable, timeStep_h);
    }

    /** f_addElectricVehicle (Functions.java:1293) -> J_EAEV. Used by the charger default-EV branch and houses
     *  (neither runs for BUSINESSPARK — CS1 uses sessions and there are no houses). */
    J_EAEV f_addElectricVehicle(GridConnection parentGC, OL_VehicleType vehicleType, boolean isDefaultVehicle,
                                        double annualTravelDistance_km, double maxChargingPower_kW) {
        double storageCapacity_kWh = 0;
        double energyConsumption_kWhpkm = 0;
        double capacityElectricity_kW = 0;
        double stateOfCharge_fr = 1;
        J_TimeParameters timeParameters = loader.energyModel.p_timeParameters;
        double vehicleScaling = 1.0;
        switch (vehicleType) {
            case CAR:
                capacityElectricity_kW = loader.avgc_data.p_avgEVMaxChargePowerCar_kW;
                storageCapacity_kWh = loader.avgc_data.p_avgEVStorageCar_kWh;
                energyConsumption_kWhpkm = loader.avgc_data.p_avgEVEnergyConsumptionCar_kWhpkm;
                break;
            case VAN:
                capacityElectricity_kW = loader.avgc_data.p_avgEVMaxChargePowerVan_kW;
                storageCapacity_kWh = loader.avgc_data.p_avgEVStorageVan_kWh;
                energyConsumption_kWhpkm = loader.avgc_data.p_avgEVEnergyConsumptionVan_kWhpkm;
                break;
            case TRUCK:
                capacityElectricity_kW = loader.avgc_data.p_avgEVMaxChargePowerTruck_kW;
                storageCapacity_kWh = loader.avgc_data.p_avgEVStorageTruck_kWh;
                energyConsumption_kWhpkm = loader.avgc_data.p_avgEVEnergyConsumptionTruck_kWhpkm;
                break;
            default:
                break;
        }
        if (!isDefaultVehicle && maxChargingPower_kW > 0) {
            capacityElectricity_kW = maxChargingPower_kW;
        }
        J_EAEV electricVehicle = new J_EAEV(parentGC, capacityElectricity_kW, storageCapacity_kWh, stateOfCharge_fr,
                timeParameters, energyConsumption_kWhpkm, vehicleScaling, vehicleType, null);
        if (!isDefaultVehicle && annualTravelDistance_km > loader.avgc_data.p_minAnnualTravelDistanceSurveyVehicle_km) {
            electricVehicle.getTripTracker().setAnnualDistance_km(annualTravelDistance_km);
        } else if (vehicleType == OL_VehicleType.VAN) {
            electricVehicle.getTripTracker().setAnnualDistance_km(loader.avgc_data.p_avgAnnualTravelDistanceVan_km);
        }
        return electricVehicle;
    }
}
