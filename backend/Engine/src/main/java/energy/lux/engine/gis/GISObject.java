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

public class GISObject extends Agent {
    public EnergyModel energyModel;
    public AgentLink connections = new AgentLink();
    public GISRegion gisRegion;
    public double longitude;
    public double latitude;
    public OL_GISObjectType gisObjectType;
    public OL_ParkingSpaceType parkingSpaceType;
    public String gisRegionCoordinates;
    public String id;
    public Color defaultLineColor;
    public Color defaultFillColor;
    public double defaultLineWidth;
    public LineStyle defaultLineStyle;
    public boolean showOnMap = true;
    public String annotation;
    public String defaultFillColorString;
    public String defaultLineColorString;
    public String defaultLineStyleString;
    public ArrayList<GridConnection> containedGridConnections = new ArrayList<>();
    public List<GridNode> containedGridNodes = new ArrayList<>();

    // ---- AdditionalClassCode ----
    public static void forceSetOwner(Agent agent, AgentArrayList population) throws Exception {
        Agent owner = population.getOwner();
        Field f = Agent.class.getDeclaredField("d");
        f.setAccessible(true);
        f.set(agent, owner);
        Field field = Agent.class.getDeclaredField("j");
        field.setAccessible(true);
        field.set(agent, population);
        /*Field c = Agent.class.getDeclaredField("c");
    traceln("Field c: %s", c);
    c.setAccessible(true);
    c.toString();*/
    }

    // ---- Functions ----
    public void style(Color fillColor, Color lineColor, Double width, LineStyle lineStyle) {
        if (fillColor == null) {
            fillColor = defaultFillColor;
        }
        gisRegion.setFillColor(fillColor);
        if (lineColor == null) {
            lineColor = defaultLineColor;
        }
        gisRegion.setLineColor(lineColor);
        if (width == null) {
            width = defaultLineWidth;
        }
        gisRegion.setLineWidth(width);
        if (lineStyle == null) {
            lineStyle = defaultLineStyle;
        }
        gisRegion.setLineStyle(lineStyle);
    }

    public void writeStyleStrings() {
        if (defaultFillColor != null) {
            defaultFillColorString = defaultFillColor.getRed()
                    + ","
                    + defaultFillColor.getGreen()
                    + ","
                    + defaultFillColor.getBlue();
        }
        if (defaultLineColor != null) {
            defaultLineColorString = defaultLineColor.getRed()
                    + ","
                    + defaultLineColor.getGreen()
                    + ","
                    + defaultLineColor.getBlue();
        }
        if (defaultLineStyle != null) {
            defaultLineStyleString = defaultLineStyle.toString();
        }
    }

    public void resetStyle() {
        String[] rgb;
        if (defaultFillColorString != null) {
            rgb = defaultFillColorString.split(",");

            if (rgb.length == 3) {
                defaultFillColor = new Color(
                        Integer.parseInt(rgb[0]),
                        Integer.parseInt(rgb[1]),
                        Integer.parseInt(rgb[2])
                );
            }
        }

        if (defaultLineColorString != null) {
            rgb = defaultLineColorString.split(",");
            if (rgb.length == 3) {
                defaultLineColor = new Color(
                        Integer.parseInt(rgb[0]),
                        Integer.parseInt(rgb[1]),
                        Integer.parseInt(rgb[2])
                );
            }
        }
        if (defaultLineStyleString != null) {
            defaultLineStyle = LineStyle.valueOf(LineStyle.class, defaultLineStyleString);
        }
    }
}
