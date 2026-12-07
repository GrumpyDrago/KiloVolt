package io.github.grumpydrago.kilovolt.sim;

import java.util.Locale;

/**
 * Which phase(s) of a three-phase, four-wire supply something is connected to. LV loads are single-phase
 * (230 V, one live and the neutral) or balanced three-phase (all three lives, 400 V between them). Sources and
 * everything above LV are three-phase.
 */
public enum Phase {
    L1, L2, L3,
    /** All three phases, an equal share each. */
    THREE;

    /** The single phases, in rotation order. */
    public static final Phase[] SINGLE = {L1, L2, L3};

    public boolean single() {
        return this != THREE;
    }

    /** The next single phase in rotation (L3 wraps to L1); THREE stays THREE. */
    public Phase next() {
        return this == THREE ? THREE : SINGLE[(ordinal() + 1) % 3];
    }

    /** As a bit mask of the single phases: L1 = 1, L2 = 2, L3 = 4, THREE = 7. */
    public int mask() {
        return this == THREE ? ALL : 1 << ordinal();
    }

    /** The mask of all three phases. */
    public static final int ALL = 7;
    /**
     * Not a mask: one phase, whichever the grid gives it (a two-core cable); see {@link #anyOne(Phase)}. Branches
     * joined by such branches share a phase: one that reaches them, the one most of them prefer if it can.
     */
    public static final int ANY_ONE = 8;

    /** {@link #ANY_ONE}, preferring {@code preferred} (by position, so it is the same after a reload). */
    public static int anyOne(Phase preferred) {
        return ANY_ONE | (preferred.single() ? preferred.ordinal() : 0) << 4;
    }

    public static boolean isAnyOne(int phases) {
        return (phases & ANY_ONE) != 0;
    }

    /** The phase an {@link #anyOne(Phase)} value prefers. */
    public static Phase preferredOf(int phases) {
        return SINGLE[Math.floorMod(phases >> 4, 3)];
    }

    public String label() {
        return this == THREE ? "3φ" : name();
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Phase byOrdinal(int i) {
        Phase[] v = values();
        return v[Math.floorMod(i, v.length)];
    }
}
