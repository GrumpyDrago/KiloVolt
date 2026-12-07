package io.github.grumpydrago.kilovolt.grid;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.grumpydrago.kilovolt.sim.Phase;
import io.github.grumpydrago.kilovolt.sim.protection.TripCurve;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Rating, curve and poles of a breaker or fuse. Carried by the item, stored by the block / board way.
 *
 * @param poles 3: switches (and protects) all three phases; 1: a single-pole MCB, one phase only (on a board way
 *              or in a cable run it puts what it feeds on that one phase). Fuses and relays are always 3.
 */
public record ProtectionSpec(int amps, TripCurve curve, int poles) {
    public ProtectionSpec {
        poles = poles == 1 && !curve.isFuse() ? 1 : 3;
    }

    public ProtectionSpec(int amps, TripCurve curve) {
        this(amps, curve, 3);
    }

    public static final int[] MCB_RATINGS = {6, 10, 16, 20, 25, 32, 40, 50, 63};
    public static final int[] FUSE_RATINGS = {2, 4, 6, 10, 16, 20, 25, 32, 40, 50, 63, 80, 100, 125};
    public static final ProtectionSpec DEFAULT_MCB = new ProtectionSpec(16, TripCurve.B);
    public static final ProtectionSpec DEFAULT_FUSE = new ProtectionSpec(16, TripCurve.GG);
    /** Overcurrent relay settings for MV / HV circuit breakers (primary amps). */
    public static final int[] RELAY_RATINGS = {25, 50, 100, 200, 400, 630, 800, 1250, 2500};
    public static final ProtectionSpec DEFAULT_RELAY = new ProtectionSpec(200, TripCurve.C);
    public static final ProtectionSpec DEFAULT_SINGLE_POLE = new ProtectionSpec(16, TripCurve.B, 1);

    private static final Codec<TripCurve> CURVE_CODEC = Codec.STRING.xmap(TripCurve::byLabel, TripCurve::label);

    public static final Codec<ProtectionSpec> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("amps").forGetter(ProtectionSpec::amps),
            CURVE_CODEC.fieldOf("curve").forGetter(ProtectionSpec::curve),
            // added later: breakers made before are three-pole
            Codec.INT.optionalFieldOf("poles", 3).forGetter(ProtectionSpec::poles)).apply(i, ProtectionSpec::new));

    public static final StreamCodec<ByteBuf, ProtectionSpec> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ProtectionSpec::amps,
            ByteBufCodecs.STRING_UTF8.map(TripCurve::byLabel, TripCurve::label), ProtectionSpec::curve,
            ByteBufCodecs.VAR_INT, ProtectionSpec::poles,
            ProtectionSpec::new);

    public boolean singlePole() {
        return poles == 1;
    }

    /** "16 A B", "16 A B 1P" (single-pole) or "16 A gG". */
    public String label() {
        return amps + " A " + curve.label() + (singlePole() ? " 1P" : "");
    }

    /** The phases it carries when a single pole is on {@code phase}, as a {@link Phase#mask()}. */
    public int phaseMask(Phase phase) {
        return singlePole() && phase != null && phase.single() ? phase.mask() : Phase.ALL;
    }

    /** The next standard rating (wrapping), same curve. */
    public ProtectionSpec nextRating() {
        return nextRating(curve.isFuse() ? FUSE_RATINGS : MCB_RATINGS);
    }

    /** The next rating from {@code ratings} (wrapping), same curve. */
    public ProtectionSpec nextRating(int[] ratings) {
        for (int r : ratings) {
            if (r > amps) {
                return new ProtectionSpec(r, curve, poles);
            }
        }
        return new ProtectionSpec(ratings[0], curve, poles);
    }

    /** B → C → D → B (fuses stay gG). */
    public ProtectionSpec nextCurve() {
        return switch (curve) {
            case B -> new ProtectionSpec(amps, TripCurve.C, poles);
            case C -> new ProtectionSpec(amps, TripCurve.D, poles);
            case D -> new ProtectionSpec(amps, TripCurve.B, poles);
            case GG -> this;
        };
    }

    public CompoundTag toTag() {
        CompoundTag t = new CompoundTag();
        t.putInt("amps", amps);
        t.putString("curve", curve.label());
        if (singlePole()) {
            t.putInt("poles", 1);
        }
        return t;
    }

    public static ProtectionSpec fromTag(CompoundTag t, ProtectionSpec fallback) {
        if (!t.contains("amps")) {
            return fallback;
        }
        return new ProtectionSpec(Math.max(1, t.getInt("amps")), TripCurve.byLabel(t.getString("curve")),
                t.contains("poles") ? t.getInt("poles") : 3);
    }
}
