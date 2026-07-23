package com.anylogic.engine;

import java.util.Date;

/** anylogic-compat: engine lifecycle. Only start-date get/set is touched (and mostly in dead code). */
public class Engine {
    private Date startDate = new Date(0);
    public Date getStartDate() { return startDate; }
    public void setStartDate(Date d) { this.startDate = d; }
}
