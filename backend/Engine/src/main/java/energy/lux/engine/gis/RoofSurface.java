package energy.lux.engine.gis;

import com.fasterxml.jackson.annotation.JsonIdentityInfo;
import com.fasterxml.jackson.annotation.ObjectIdGenerators;

/**
 * One roof plane of a building, as measurements rather than shape.
 *
 * CARRIES NO GEOMETRY, deliberately — unlike CityJSON's surface of the same name, which is an outline
 * with semantics attached. The outline lives in GISBuilding.gisRegionCoordinates3D these two
 * describe the same roof from different angles, and nothing joins them by position. The name follows
 * 3DBAG's own vocabulary so a row here can be traced back to the source it came from.
 *
 * TODO: WHY THIS EXISTS SEPARATELY FROM THE 3D SHELL.
 * Computing PV yield needs an area, an orientation and a
 * tilt per plane — three numbers, no polygon. 3DBAG hands all three over already computed
 * (b3_azimut, b3_hellingshoek), so deriving them from geometry would be work done twice.
 */
@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
public class RoofSurface {

    /** True surface area of the plane, holes already subtracted. Tilted area, not its footprint.
     * Subtracting holes is useful because we can assume that no PV panels will fit there, just don't forget to also reconsider the associated AVGC constant).
     */
    public double area_m2;

    /** Compass direction the plane faces, degrees clockwise from north. 0-360. */
    public double azimuth_deg;

    /** Pitch from horizontal, degrees. 0 is flat; measured up to ~71 in the demo data. */
    public double tilt_deg;

    /** Representative height above ground level (3DBAG's 50th-percentile roof height). */
    public double height_m;
}
