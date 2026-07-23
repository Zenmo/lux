package com.anylogic.engine;

import java.util.*;
import java.util.function.*;

/** anylogic-compat: AnyLogic's order-preserving collection helpers (findFirst/findAll/sum). */
public final class UtilitiesCollection {
    private UtilitiesCollection() {}

    public static <T> T findFirst(Iterable<T> c, Predicate<? super T> pred) {
        for (T t : c) if (pred.test(t)) return t;
        return null;
    }

    public static <T> ArrayList<T> findAll(Iterable<T> c, Predicate<? super T> pred) {
        ArrayList<T> out = new ArrayList<>();
        for (T t : c) if (pred.test(t)) out.add(t);
        return out;
    }

    /** Sum of a double-valued function over a collection, in iteration order (FP order is load-bearing). */
    public static <T> double sum(Iterable<T> c, ToDoubleFunction<? super T> f) {
        double s = 0;
        for (T t : c) s += f.applyAsDouble(t);
        return s;
    }
}
