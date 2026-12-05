package io.github.grumpydrago.kilovolt.sim.grid;

/**
 * Something the server thread should react to (spawn smoke, set fire, trip a breaker...).
 * The engine never touches the world itself.
 */
public sealed interface SimEvent {

    /** A conductor moved to a different temperature band. */
    record BranchThermalChanged(long branchId, ThermalStage previous, ThermalStage current) implements SimEvent {}
}
