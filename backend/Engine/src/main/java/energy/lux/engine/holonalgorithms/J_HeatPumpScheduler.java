package energy.lux.engine.holonalgorithms;

/**
 * Plans the heat a heat pump puts into each of its chains. It works like the obligation pass of an EV with a deadline
 * in every timestep: the earliest timestep in which a chain would run below empty gets the heat it lacks, placed in
 * the cheapest earlier timestep where the heat pump has room and the chain does not overflow, one power step at a
 * time. Each kWh then sits in the cheapest slot the stores allow, and a heat pump cannot give heat back, so no second
 * pass is needed.
 */
public class J_HeatPumpScheduler {
    // A chain this little short counts as covered, so rounding does not keep the loop going.
    private static final double shortfallTolerance_kWh = 1e-9;
    private static final double roomTolerance_kWh = 1e-9;
    // Far more than a day of power steps for any chain; reaching it means the loop no longer converges.
    private static final int maximumIterations = 1_000_000;
    private static final int noTimeStep = -1;

    /**
     * A chain that ends a timestep with less than it should. content_kWh is the content of that chain over the whole
     * plan, as worked out when the shortfall was found.
     */
    private record Shortfall(int chainIndex, int timeStep, double amount_kWh, double[] content_kWh) {}

    /**
     * Returns the electric profile of the heat pump, not the total load (as J_BatteryScheduler). The heat per chain
     * is in heatPump.plannedHeat_kW, what the plan could not place in each chain's unmetHeat_kWh or backupHeat_kW.
     */
    public static double[] scheduleWrapper(
            double[] previousLoadProfile_kW,
            J_VirtualHeatPump heatPump,
            J_VirtualMarket market,
            double timeStep_h
    ) {
        double[] loadWithHeatPump_kW = previousLoadProfile_kW.clone();
        // The load before the heat pump is its start profile, so what the plan adds is the load on top of it.
        J_ZeroNetLoad zeroNetLoad = new J_ZeroNetLoad(market, previousLoadProfile_kW.clone());
        // Per chain, the first timestep that can still be helped; a timestep the plan gave up on is not looked at again.
        int[] searchFrom = new int[heatPump.chains.size()];
        int iterations = 0;
        Shortfall shortfall = findEarliestShortfall(heatPump, searchFrom, timeStep_h);
        while (shortfall != null) {
            assertConverges(++iterations);
            int slot = findCheapestSlot(
                    heatPump,
                    shortfall,
                    loadWithHeatPump_kW,
                    previousLoadProfile_kW,
                    market,
                    timeStep_h,
                    zeroNetLoad
            );
            if (slot == noTimeStep) {
                leaveShortfall(heatPump, shortfall, searchFrom, timeStep_h);
            } else {
                addHeat(heatPump, shortfall, slot, loadWithHeatPump_kW, timeStep_h, zeroNetLoad);
            }
            shortfall = findEarliestShortfall(heatPump, searchFrom, timeStep_h);
        }
        return heatPump.getElectricProfile_kW();
    }

    /**
     * Heat just in time, without looking at prices: each timestep each chain gets what keeps it at or above empty, as
     * far as the heat pump has room, the hot water chain first when it is the first chain. This is what the safety rule
     * of J_HeatingManagementISIE does for a house that gets no setpoints. Returns the electric profile.
     */
    public static double[] scheduleJustInTime(J_VirtualHeatPump heatPump, double timeStep_h) {
        double[] previousContent_kWh = new double[heatPump.chains.size()];
        for (int c = 0; c < heatPump.chains.size(); c++) {
            previousContent_kWh[c] = heatPump.chains.get(c).initialContent_kWh;
        }
        for (int i = 0; i < heatPump.length; i++) {
            for (int c = 0; c < heatPump.chains.size(); c++) {
                previousContent_kWh[c] = addHeatJustInTime(heatPump, c, i, previousContent_kWh[c], timeStep_h);
            }
        }
        return heatPump.getElectricProfile_kW();
    }

    /**
     * The furthest the draw of the next day ever runs ahead of what the heat pump can make, counted from midnight: the
     * content a chain needs at the end of today to keep up. The heat pump is counted as off in the first
     * coveredTimeSteps, so the chain also holds all draws until the next day's first cheap slot. Without that every
     * house starts the day empty and heats at midnight at once.
     */
    public static double calculateEndOfDayFloor_kWh(
            double[] nextDayDraw_kW,
            double[] nextDayMaxHeat_kW,
            int coveredTimeSteps,
            double timeStep_h
    ) {
        double floor_kWh = 0;
        double drawAhead_kWh = 0;
        for (int i = 0; i < nextDayDraw_kW.length; i++) {
            double heat_kW = i < coveredTimeSteps ? 0 : nextDayMaxHeat_kW[i];
            drawAhead_kWh += (nextDayDraw_kW[i] - heat_kW) * timeStep_h;
            floor_kWh = Math.max(floor_kWh, drawAhead_kWh);
        }
        return floor_kWh;
    }

    private static Shortfall findEarliestShortfall(J_VirtualHeatPump heatPump, int[] searchFrom, double timeStep_h) {
        Shortfall earliest = null;
        for (int c = 0; c < heatPump.chains.size(); c++) {
            Shortfall shortfall = findChainShortfall(heatPump, c, searchFrom[c], timeStep_h);
            if (shortfall != null && (earliest == null || shortfall.timeStep() < earliest.timeStep())) {
                earliest = shortfall;
            }
        }
        return earliest;
    }

    private static Shortfall findChainShortfall(J_VirtualHeatPump heatPump, int chainIndex, int searchFrom, double timeStep_h) {
        J_VirtualHeatChain chain = heatPump.chains.get(chainIndex);
        double[] content_kWh = chain.getContent_kWh(heatPump.plannedHeat_kW[chainIndex], timeStep_h);
        for (int i = searchFrom; i < chain.length; i++) {
            double amount_kWh = getRequiredContent_kWh(chain, i) - content_kWh[i];
            if (amount_kWh > shortfallTolerance_kWh) {
                return new Shortfall(chainIndex, i, amount_kWh, content_kWh);
            }
        }
        return null;
    }

    private static double getRequiredContent_kWh(J_VirtualHeatChain chain, int timeStep) {
        return timeStep == chain.length - 1 ? chain.endOfDayFloor_kWh : 0;
    }

    /**
     * The timestep up to the shortfall with the lowest price per kWh of heat: the marginal electricity price divided by
     * the COP of the short chain, so warmer hours are cheaper. Of equal prices the latest wins, as its heat leaks for
     * the shortest time.
     */
    private static int findCheapestSlot(
            J_VirtualHeatPump heatPump,
            Shortfall shortfall,
            double[] loadWithHeatPump_kW,
            double[] previousLoadProfile_kW,
            J_VirtualMarket market,
            double timeStep_h,
            J_ZeroNetLoad zeroNetLoad
    ) {
        double[] marginalPrice_eurpMWh = market.getMarginalPriceCurveUpwards(
                subtractArrays(loadWithHeatPump_kW, previousLoadProfile_kW),
                loadWithHeatPump_kW,
                nextElectricSteps_kW(heatPump, shortfall, loadWithHeatPump_kW, timeStep_h, zeroNetLoad)
        );
        int cheapestSlot = noTimeStep;
        double cheapestHeatPrice_eurpMWh = Double.POSITIVE_INFINITY;
        for (int s = 0; s <= shortfall.timeStep(); s++) {
            double heatPrice_eurpMWh = marginalPrice_eurpMWh[s] / heatPump.getCOP_r(shortfall.chainIndex(), s);
            if (heatPrice_eurpMWh <= cheapestHeatPrice_eurpMWh
                    && getAddableHeat_kW(heatPump, shortfall, s, timeStep_h) * timeStep_h > roomTolerance_kWh) {
                cheapestSlot = s;
                cheapestHeatPrice_eurpMWh = heatPrice_eurpMWh;
            }
        }
        return cheapestSlot;
    }

    /**
     * Heat added in slot raises the content of every later timestep by at most that much, as losses only take part of
     * it back. So the chain stays under its capacity up to the shortfall when the least room in that stretch is not
     * exceeded. After the shortfall the content stays at or below what the shortfall asks, so there is no ceiling there.
     */
    private static double getAddableHeat_kW(J_VirtualHeatPump heatPump, Shortfall shortfall, int slot, double timeStep_h) {
        J_VirtualHeatChain chain = heatPump.chains.get(shortfall.chainIndex());
        double chargeRoom_kW = chain.draw_kW[slot] + chain.maxNetCharge_kW
                - heatPump.plannedHeat_kW[shortfall.chainIndex()][slot] - chain.backupHeat_kW[slot];
        double ceilingRoom_kWh = Double.POSITIVE_INFINITY;
        for (int i = slot; i <= shortfall.timeStep(); i++) {
            ceilingRoom_kWh = Math.min(ceilingRoom_kWh, chain.storageCapacity_kWh - shortfall.content_kWh()[i]);
        }
        return Math.min(Math.min(heatPump.getRoom_kW(shortfall.chainIndex(), slot), chargeRoom_kW), ceilingRoom_kWh / timeStep_h);
    }

    private static void addHeat(
            J_VirtualHeatPump heatPump,
            Shortfall shortfall,
            int slot,
            double[] loadWithHeatPump_kW,
            double timeStep_h,
            J_ZeroNetLoad zeroNetLoad
    ) {
        double heat_kW = Math.min(
                Math.min(heatPump.getHeatStep_kW(shortfall.chainIndex(), slot), shortfall.amount_kWh() / timeStep_h),
                getAddableHeat_kW(heatPump, shortfall, slot, timeStep_h)
        );
        heat_kW = stopHeatAtZeroNetLoad_kW(heatPump, shortfall.chainIndex(), slot, heat_kW, loadWithHeatPump_kW, zeroNetLoad);
        heatPump.plannedHeat_kW[shortfall.chainIndex()][slot] += heat_kW;
        loadWithHeatPump_kW[slot] += heat_kW / heatPump.getCOP_r(shortfall.chainIndex(), slot);
    }

    /**
     * See J_ZeroNetLoad. The heat is shortened so that its electricity, heat / COP, ends on zero net load. A heat pump
     * has no minimum power, so the shortened heat is always allowed.
     */
    private static double stopHeatAtZeroNetLoad_kW(
            J_VirtualHeatPump heatPump,
            int chainIndex,
            int slot,
            double heat_kW,
            double[] loadWithHeatPump_kW,
            J_ZeroNetLoad zeroNetLoad
    ) {
        double roomUp_kW = zeroNetLoad.roomUp_kW(loadWithHeatPump_kW, slot);
        // Where the heat pump may not run its COP can be 0, and infinite room times 0 is not a number.
        if (Double.isInfinite(roomUp_kW)) {
            return heat_kW;
        }
        return Math.min(heat_kW, roomUp_kW * heatPump.getCOP_r(chainIndex, slot));
    }

    /**
     * The electricity of the next heat step in each slot up to the shortfall, for the market to price a step that
     * crosses zero net load by its share on each side. As the steps are stopped on zero, none crosses it now; this
     * keeps the price right once a heat pump gets a minimum power. The room of the chain is left out: finding it
     * takes a pass over the stretch up to the shortfall per slot, and it only makes a step smaller.
     */
    private static double[] nextElectricSteps_kW(
            J_VirtualHeatPump heatPump,
            Shortfall shortfall,
            double[] loadWithHeatPump_kW,
            double timeStep_h,
            J_ZeroNetLoad zeroNetLoad
    ) {
        int chainIndex = shortfall.chainIndex();
        double[] step_kW = new double[loadWithHeatPump_kW.length];
        for (int s = 0; s <= shortfall.timeStep(); s++) {
            double heat_kW = Math.min(
                    Math.min(heatPump.getHeatStep_kW(chainIndex, s), shortfall.amount_kWh() / timeStep_h),
                    heatPump.getRoom_kW(chainIndex, s)
            );
            heat_kW = stopHeatAtZeroNetLoad_kW(heatPump, chainIndex, s, heat_kW, loadWithHeatPump_kW, zeroNetLoad);
            // No heat also covers a slot where the heat pump may not run, whose COP can be 0.
            step_kW[s] = heat_kW > 0 ? heat_kW / heatPump.getCOP_r(chainIndex, s) : 0.0;
        }
        return step_kW;
    }

    /**
     * No slot can take the heat. Only the part below empty is a real lack of heat: the end of day floor is a
     * precaution and is dropped. A hybrid's gas burner heats that part in the same timestep; a full heat pump house
     * cools below its setpoint, and the heat it lacks beyond what it already lacked a timestep before counts as unmet.
     */
    private static void leaveShortfall(
            J_VirtualHeatPump heatPump,
            Shortfall shortfall,
            int[] searchFrom,
            double timeStep_h
    ) {
        J_VirtualHeatChain chain = heatPump.chains.get(shortfall.chainIndex());
        double deficit_kWh = Math.max(0, -shortfall.content_kWh()[shortfall.timeStep()]);
        if (chain.backupCoversShortfall) {
            chain.backupHeat_kW[shortfall.timeStep()] += deficit_kWh / timeStep_h;
        } else {
            double deficitBefore_kWh = Math.max(0, -chain.getContentBefore_kWh(shortfall.content_kWh(), shortfall.timeStep()));
            chain.unmetHeat_kWh += Math.max(0, deficit_kWh - deficitBefore_kWh);
        }
        searchFrom[shortfall.chainIndex()] = shortfall.timeStep() + 1;
    }

    private static double addHeatJustInTime(
            J_VirtualHeatPump heatPump,
            int chainIndex,
            int timeStep,
            double previousContent_kWh,
            double timeStep_h
    ) {
        J_VirtualHeatChain chain = heatPump.chains.get(chainIndex);
        double neededHeat_kW = Math.max(
                0,
                -chain.getContentAfter_kWh(previousContent_kWh, 0, timeStep, timeStep_h) / timeStep_h
        );
        double chargeRoom_kW = chain.draw_kW[timeStep] + chain.maxNetCharge_kW;
        double heat_kW = Math.max(0, Math.min(neededHeat_kW, Math.min(heatPump.getRoom_kW(chainIndex, timeStep), chargeRoom_kW)));
        heatPump.plannedHeat_kW[chainIndex][timeStep] = heat_kW;
        if (chain.backupCoversShortfall) {
            chain.backupHeat_kW[timeStep] = neededHeat_kW - heat_kW;
        }
        return chain.getContentAfter_kWh(previousContent_kWh, heat_kW + chain.backupHeat_kW[timeStep], timeStep, timeStep_h);
    }

    private static void assertConverges(int iterations) {
        if (iterations > maximumIterations) {
            throw new IllegalStateException(
                    "J_HeatPumpScheduler did not finish in " + maximumIterations + " iterations"
            );
        }
    }

    private static double[] subtractArrays(double[] a, double[] b) {
        double[] result = new double[a.length];
        for (int i = 0; i < a.length; i++) {
            result[i] = a[i] - b[i];
        }
        return result;
    }
}
