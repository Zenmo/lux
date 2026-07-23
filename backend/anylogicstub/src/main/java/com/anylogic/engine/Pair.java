package com.anylogic.engine;

import java.io.Serializable;

/** anylogic-compat: AnyLogic's immutable 2-tuple (concrete, unlike commons-lang3 Pair). */
public class Pair<F, S> implements Serializable {
    private final F first;
    private final S second;
    public Pair(F first, S second) { this.first = first; this.second = second; }
    public F getFirst() { return first; }
    public S getSecond() { return second; }
    @Override public String toString() { return "(" + first + ", " + second + ")"; }
}
