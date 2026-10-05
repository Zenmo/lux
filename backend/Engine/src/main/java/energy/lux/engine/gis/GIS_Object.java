package energy.lux.engine.gis;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.*;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.engine.optionlists.OL_ParkingSpaceType;
import java.awt.Color;
import java.lang.reflect.*;
import java.util.*;

public class GIS_Object extends Agent {
    public EnergyModel energyModel;
    public ZLink connections = new ZLink();
    public GISRegion gisRegion;
    public double p_longitude;
    public double p_latitude;
    public OL_GISObjectType p_GISObjectType;
    public OL_ParkingSpaceType p_parkingSpaceType;
    public String p_GISRegion_coords;
    public String p_id;
    public Color p_defaultLineColor;
    public Color p_defaultFillColor;
    public double p_defaultLineWidth;
    public LineStyle p_defaultLineStyle;
    public String p_annotation;
    public String p_defaultFillColorString;
    public String p_defaultLineColorString;
    public String p_defaultLineStyleString;
    public ArrayList<GridConnection> c_containedGridConnections = new ArrayList<>();
    public List<GridNode> containedGridNodes = new ArrayList<>();

    // ---- AdditionalClassCode ----
    public static void forceSetOwner(Agent agent, AgentArrayList pop) throws Exception {
        Agent owner = pop.getOwner();
        Field f = Agent.class.getDeclaredField("d");
        f.setAccessible(true);
        f.set(agent, owner);
        Field ff = Agent.class.getDeclaredField("j");
        ff.setAccessible(true);
        ff.set(agent, pop);
        /*Field c = Agent.class.getDeclaredField("c");
    traceln("Field c: %s", c);
    c.setAccessible(true);
    c.toString();*/
    }

    // ---- Functions ----
    /**
     * How much PV is installed on this object, in kW. It adds up the PV of the grid connections in it.
     * A grid connection that is switched off does not count.
     */
    public double f_getInstalledPVPower_kW() {
        double installedPVPower_kW = 0;
        for (GridConnection gridConnection : c_containedGridConnections) {
            Double connectionPVPower_kW = gridConnection.v_liveAssetsMetaData.totalInstalledPVPower_kW;
            if (gridConnection.v_isActive && connectionPVPower_kW != null) {
                installedPVPower_kW += connectionPVPower_kW;
            }
        }
        return installedPVPower_kW;
    }

    public void f_style(Color fillColor, Color lineColor, Double width, LineStyle lineStyle) {
        if (fillColor == null) {
            fillColor = p_defaultFillColor;
        }
        gisRegion.setFillColor(fillColor);
        if (lineColor == null) {
            lineColor = p_defaultLineColor;
        }
        gisRegion.setLineColor(lineColor);
        if (width == null) {
            width = p_defaultLineWidth;
        }
        gisRegion.setLineWidth(width);
        if (lineStyle == null) {
            lineStyle = p_defaultLineStyle;
        }
        gisRegion.setLineStyle(lineStyle);
    }

    public void f_writeStyleStrings() {
        if (p_defaultFillColor != null) {
            p_defaultFillColorString = p_defaultFillColor.getRed()
                    + ","
                    + p_defaultFillColor.getGreen()
                    + ","
                    + p_defaultFillColor.getBlue();
        }
        if (p_defaultLineColor != null) {
            p_defaultLineColorString = p_defaultLineColor.getRed()
                    + ","
                    + p_defaultLineColor.getGreen()
                    + ","
                    + p_defaultLineColor.getBlue();
        }
        if (p_defaultLineStyle != null) {
            p_defaultLineStyleString = p_defaultLineStyle.toString();
        }
    }

    public void f_resetStyle() {
        String[] rgb;
        if (p_defaultFillColorString != null) {
            rgb = p_defaultFillColorString.split(",");

            if (rgb.length == 3) {
                p_defaultFillColor = new Color(
                        Integer.parseInt(rgb[0]),
                        Integer.parseInt(rgb[1]),
                        Integer.parseInt(rgb[2])
                );
            }
        }

        if (p_defaultLineColorString != null) {
            rgb = p_defaultLineColorString.split(",");
            if (rgb.length == 3) {
                p_defaultLineColor = new Color(
                        Integer.parseInt(rgb[0]),
                        Integer.parseInt(rgb[1]),
                        Integer.parseInt(rgb[2])
                );
            }
        }
        if (p_defaultLineStyleString != null) {
            p_defaultLineStyle = LineStyle.valueOf(LineStyle.class, p_defaultLineStyleString);
        }
    }
}
