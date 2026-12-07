package io.github.grumpydrago.kilovolt.sim.grid;

import io.github.grumpydrago.kilovolt.sim.CableSpec;
import io.github.grumpydrago.kilovolt.sim.CircuitType;
import io.github.grumpydrago.kilovolt.sim.Phase;

/**
 * A change to grid topology. Ids are chosen by the caller; nodes, branches, loads and sources
 * each have their own id space. Adding an existing id replaces it. Invalid edits are rejected
 * (counted, never thrown), so a bad edit cannot crash the server.
 */
public sealed interface GridEdit {

    /** A bus / connection point. {@code nominalVolts} is its system voltage (line-to-line for 3φ). */
    record AddNode(long id, double nominalVolts) implements GridEdit {}

    /** Removes a node and everything attached to it. */
    record RemoveNode(long id) implements GridEdit {}

    /**
     * A two-terminal element between two nodes.
     *
     * @param ohms      equivalent resistance used by the solver (already multiplied by
     *                  {@link CircuitType#nodalOhmsFactor()}); for transformers, referred to the secondary
     * @param ratio     voltage ratio from/to (1 for conductors and switches; primary/secondary for transformers)
     * @param ratedAmps continuous physical current rating on the {@code to} side, 0 for "no thermal limit"
     * @param reactance series reactance at 50 Hz, ohms, on the same basis as {@code ohms}
     * @param phases    which phases it carries, as a {@link Phase#mask()} (a single-pole breaker, a two-core
     *                  cable); only LV conductors and switches can carry fewer than all three, and only with
     *                  {@link SimSettings#threePhase()}. The neutral always goes through. {@link Phase#ANY_ONE}:
     *                  one phase, chosen by the grid for the whole run (two-core cable).
     */
    record AddBranch(long id, long from, long to, BranchKind kind, CircuitType circuit,
                     double ohms, double ratio, double ratedAmps, boolean closed, double reactance, int phases)
            implements GridEdit {
        /** A branch carrying all three phases. */
        public AddBranch(long id, long from, long to, BranchKind kind, CircuitType circuit,
                         double ohms, double ratio, double ratedAmps, boolean closed, double reactance) {
            this(id, from, to, kind, circuit, ohms, ratio, ratedAmps, closed, reactance, Phase.ALL);
        }

        /** A purely resistive branch. */
        public AddBranch(long id, long from, long to, BranchKind kind, CircuitType circuit,
                         double ohms, double ratio, double ratedAmps, boolean closed) {
            this(id, from, to, kind, circuit, ohms, ratio, ratedAmps, closed, 0);
        }
    }

    record RemoveBranch(long id) implements GridEdit {}

    /** Opens or closes a branch (breaker trip, switch, isolator). */
    record SetBranchClosed(long id, boolean closed) implements GridEdit {}

    /**
     * A consumer. Higher {@code priority} is served first when supply is short. {@code phase} is the phase it
     * draws from (or all three); it only matters with {@link SimSettings#threePhase()}. A single-phase load whose
     * phase doesn't reach it takes one that does. A three-phase load needs all three, unless
     * {@code singleFallback}: then it runs on one phase when that is all it has.
     */
    record AddLoad(long id, long node, int priority, Phase phase, boolean singleFallback) implements GridEdit {
        public AddLoad(long id, long node, int priority, Phase phase) {
            this(id, node, priority, phase, false);
        }

        public AddLoad(long id, long node, int priority) {
            this(id, node, priority, Phase.L1);
        }
    }

    record RemoveLoad(long id) implements GridEdit {}

    /**
     * A generator, battery or inverter.
     *
     * @param maxWatts      nameplate capacity
     * @param setpointVolts voltage a grid-forming source holds its node at
     */
    record AddSource(long id, long node, SourceKind kind, double maxWatts, double setpointVolts) implements GridEdit {}

    record RemoveSource(long id) implements GridEdit {}

    /** Frequency behaviour of a grid-forming source (inertia, governor). Does not change the topology. */
    record SetSourceDynamics(long id, SourceDynamics dynamics) implements GridEdit {}

    // ---- Convenience factories -------------------------------------------------------------

    /** A cable or line of {@code metres} length (1 block = 1 m). */
    static AddBranch cable(long id, long from, long to, CableSpec spec, double metres, CircuitType circuit) {
        double ohms = spec.ohmsPerMetre() * metres * circuit.nodalOhmsFactor();
        double x = CableSpec.CABLE_REACTANCE_PER_METRE * metres * circuit.nodalOhmsFactor();
        return new AddBranch(id, from, to, BranchKind.CONDUCTOR, circuit, ohms, 1.0, spec.ratedAmps(), true, x);
    }

    /**
     * A transformer from {@code primary} to {@code secondary}.
     *
     * @param ratedVoltAmps     rating, e.g. 500_000 for 500 kVA
     * @param resistanceFraction series resistance as a fraction of base impedance (0.01 = 1 %)
     */
    static AddBranch transformer(long id, long primary, long secondary, double primaryVolts, double secondaryVolts,
                                 double ratedVoltAmps, double resistanceFraction, CircuitType circuit) {
        double baseOhms = secondaryVolts * secondaryVolts / ratedVoltAmps;
        double ratedNodalAmps = ratedVoltAmps / secondaryVolts;
        return new AddBranch(id, primary, secondary, BranchKind.TRANSFORMER, circuit,
                resistanceFraction * baseOhms, primaryVolts / secondaryVolts,
                ratedNodalAmps * circuit.lineCurrentFactor(), true);
    }

    /** A breaker or switch with a small contact resistance. */
    static AddBranch breaker(long id, long from, long to, double ratedAmps, CircuitType circuit, boolean closed) {
        return new AddBranch(id, from, to, BranchKind.SWITCH, circuit, 1e-4, 1.0, ratedAmps, closed);
    }
}
