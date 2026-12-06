package io.github.grumpydrago.kilovolt.progression;

import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Electrical achievements, awarded through {@link MilestoneTrigger}. */
public enum Milestone {
    /** A power station's structure formed. */
    PLANT_FORMED,
    /** A steam plant raised steam (which it can only do with station supply from elsewhere). */
    BLACK_START,
    /** A breaker closed two live islands together. */
    SYNCHRONISED,
    /** An under-frequency relay shed its feeder. */
    LOAD_SHED,
    /** A power station's frequency protection tripped it. */
    PLANT_TRIPPED,
    /** Padlocked a device open. */
    LOCKOUT,
    /** A surge arrester clamped a lightning surge. */
    LIGHTNING_CLAMPED,
    /** A grid monitor watched an island generating a megawatt. */
    MEGAWATT;

    /** Players within this many blocks of where it happened share it. */
    public static final double NEARBY = 32;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public void award(ServerPlayer player) {
        KVTriggers.MILESTONE.get().trigger(player, this);
    }

    /** Awards everyone within {@link #NEARBY} blocks of {@code pos}. */
    public void awardNear(ServerLevel level, BlockPos pos) {
        for (ServerPlayer p : level.players()) {
            if (p.blockPosition().distSqr(pos) <= NEARBY * NEARBY) {
                award(p);
            }
        }
    }
}
