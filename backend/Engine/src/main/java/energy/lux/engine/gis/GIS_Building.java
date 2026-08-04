package energy.lux.engine.gis;
import com.anylogic.engine.*;
import energy.lux.engine.*;

/**
 * Stub: presentation/dead agent, not part of the headless calc loop — EXCEPT the two surface
 * fields. {@code p_roofSurfaceArea_m2} is load-bearing for multi-address panden: the source
 * redistributes the building roof over its connected GCs (Zero_Loader
 * f_connectGCToExistingBuilding, Functions.java:2759-2787), and the house-PV backfill
 * (Functions.java:3499-3504) turns that per-GC share into PVPotential_kW. Stripping these fields
 * gave every house in a shared pand the FULL pand roof: exactly n&times; too much PV (measured:
 * +735.084945 MWh electricity production on Woonwijk-Huidige, 13 houses in 5 panden).
 */
public class GIS_Building extends GIS_Object {
    public double p_roofSurfaceArea_m2;
    public double p_floorSurfaceArea_m2;
}
