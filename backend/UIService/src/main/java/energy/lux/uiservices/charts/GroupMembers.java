package energy.lux.uiservices.charts;

import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.uiservices.inputs.GridConnectionFilters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The connections of a group the way a chart lists them one by one: which of them, and what each is called in
 * Dutch and in English. The year results and the live chart both ask here, so they always show the same
 * connections under the same names.
 *
 * A connection that is switched off is not listed. It takes no part in a run, so the group's total does not count
 * it, and the numbers it still holds are left over from the last time it ran. The usual case is an energy hub's own
 * solar park, wind park and battery: they stay switched off while their sliders stand at zero.
 */
public final class GroupMembers {
    /**
     * What a connection is called, in Dutch and in English.
     */
    public record Name(String dutch, String english) {
    }

    /**
     * One connection of a group as a chart lists it.
     */
    public record Member(GridConnection gridConnection, Name name) {
    }

    /**
     * An energy hub's own connections have no address or company to be known by, so they get a name of their own.
     */
    private static final Map<String, Name> ENERGY_HUB_NAMES = Map.of(
            GridConnectionFilters.EHUB_SOLAR_SLIDER_GC_ID, new Name("Zonnepark (energiehub)", "Solar park (energy hub)"),
            GridConnectionFilters.EHUB_WIND_SLIDER_GC_ID, new Name("Windpark (energiehub)", "Wind park (energy hub)"),
            GridConnectionFilters.EHUB_BATTERY_SLIDER_GC_ID, new Name("Batterij (energiehub)", "Battery (energy hub)")
    );

    private GroupMembers() {
    }

    /**
     * The connections that are switched on, in the group's own order, each with its name. Two of them with the same
     * name get their id after it, so every row can be told apart.
     */
    public static List<Member> listed(List<GridConnection> members) {
        List<GridConnection> switchedOn = members.stream().filter(member -> member.v_isActive).toList();
        Map<String, Integer> count = new HashMap<>();
        for (GridConnection member : switchedOn) {
            count.merge(nameOf(member).dutch(), 1, Integer::sum);
        }
        List<Member> listed = new ArrayList<>();
        for (GridConnection member : switchedOn) {
            Name name = nameOf(member);
            listed.add(new Member(member, count.get(name.dutch()) > 1 ? withId(name, member.p_gridConnectionID) : name));
        }
        return listed;
    }

    /**
     * An energy hub's own connection by its own name; every other connection by the name the model gives it, which
     * is the same in both languages.
     */
    private static Name nameOf(GridConnection member) {
        Name energyHubName = ENERGY_HUB_NAMES.get(member.p_gridConnectionID);
        if (energyHubName != null) {
            return energyHubName;
        }
        String name = member.getDisplayName();
        return new Name(name, name);
    }

    private static Name withId(Name name, String id) {
        return new Name(name.dutch() + " (" + id + ")", name.english() + " (" + id + ")");
    }
}
