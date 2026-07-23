package com.anylogic.engine;

/** anylogic-compat: AnyLogic population list. Only getOwner() is used (by forceSetOwner). */
public class AgentArrayList extends java.util.ArrayList<Agent> {
    private Agent owner;
    public AgentArrayList() {}
    public Agent getOwner() { return owner; }
    public void setOwner(Agent o) { this.owner = o; }
}
