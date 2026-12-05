package io.github.grumpydrago.kilovolt.sim.grid;

/** What a branch physically is. */
public enum BranchKind {
    /** Cable, overhead line or busbar. */
    CONDUCTOR,
    /** Ideal ratio plus series resistance (referred to the secondary side). */
    TRANSFORMER,
    /** Breaker, isolator or switch: near-zero resistance, can be opened. */
    SWITCH
}
