package io.github.grumpydrago.kilovolt.sim.grid;

/** How a source behaves on the grid. */
public enum SourceKind {
    /**
     * Sets voltage (and later frequency): synchronous generators, batteries, grid-forming inverters.
     * An island needs at least one, otherwise it is dead. Dispatchable: output follows demand.
     */
    GRID_FORMING,
    /**
     * Injects whatever power it has available (solar, wind through grid-tie inverters).
     * Cannot energise an island alone; curtailed when there is more than the grid needs.
     */
    GRID_FOLLOWING
}
