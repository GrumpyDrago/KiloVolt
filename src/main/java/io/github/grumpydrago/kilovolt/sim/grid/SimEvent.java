package io.github.grumpydrago.kilovolt.sim.grid;

/**
 * Something the server thread should react to (spawn smoke, set fire, trip a breaker...).
 * The engine never touches the world itself.
 */
public sealed interface SimEvent {

    /** A conductor moved to a different temperature band. */
    record BranchThermalChanged(long branchId, ThermalStage previous, ThermalStage current) implements SimEvent {}

    /**
     * A source's frequency protection tripped it: its island ran outside the safe band for too long.
     * The engine keeps dispatching it; the owner should take it offline until it is reset.
     */
    record SourceTripped(long sourceId, double hz) implements SimEvent {}
}
