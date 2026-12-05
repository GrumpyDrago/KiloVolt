package io.github.grumpydrago.kilovolt.grid;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.grumpydrago.kilovolt.sim.protection.TripCurve;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Rating and curve of a breaker or fuse. Carried by the item, stored by the block / board way. */
public record ProtectionSpec(int amps, TripCurve curve) {
    public static final int[] MCB_RATINGS = {6, 10, 16, 20, 25, 32, 40, 50, 63};
    public static final int[] FUSE_RATINGS = {2, 4, 6, 10, 16, 20, 25, 32, 40, 50, 63, 80, 100, 125};
    public static final ProtectionSpec DEFAULT_MCB = new ProtectionSpec(16, TripCurve.B);
    public static final ProtectionSpec DEFAULT_FUSE = new ProtectionSpec(16, TripCurve.GG);
    /** Overcurrent relay settings for MV / HV circuit breakers (primary amps). */
    public static final int[] RELAY_RATINGS = {25, 50, 100, 200, 400, 630, 800, 1250, 2500};
    public static final ProtectionSpec DEFAULT_RELAY = new ProtectionSpec(200, TripCurve.C);

    private static final Codec<TripCurve> CURVE_CODEC = Codec.STRING.xmap(TripCurve::byLabel, TripCurve::label);

    public static final Codec<ProtectionSpec> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("amps").forGetter(ProtectionSpec::amps),
            CURVE_CODEC.fieldOf("curve").forGetter(ProtectionSpec::curve)).apply(i, ProtectionSpec::new));

    public static final StreamCodec<ByteBuf, ProtectionSpec> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ProtectionSpec::amps,
            ByteBufCodecs.STRING_UTF8.map(TripCurve::byLabel, TripCurve::label), ProtectionSpec::curve,
            ProtectionSpec::new);

    /** "16 A B" or "16 A gG". */
    public String label() {
        return amps + " A " + curve.label();
    }

    /** The next standard rating (wrapping), same curve. */
    public ProtectionSpec nextRating() {
        return nextRating(curve.isFuse() ? FUSE_RATINGS : MCB_RATINGS);
    }

    /** The next rating from {@code ratings} (wrapping), same curve. */
    public ProtectionSpec nextRating(int[] ratings) {
        for (int r : ratings) {
            if (r > amps) {
                return new ProtectionSpec(r, curve);
            }
        }
        return new ProtectionSpec(ratings[0], curve);
    }

    /** B → C → D → B (fuses stay gG). */
    public ProtectionSpec nextCurve() {
        return switch (curve) {
            case B -> new ProtectionSpec(amps, TripCurve.C);
            case C -> new ProtectionSpec(amps, TripCurve.D);
            case D -> new ProtectionSpec(amps, TripCurve.B);
            case GG -> this;
        };
    }

    public CompoundTag toTag() {
        CompoundTag t = new CompoundTag();
        t.putInt("amps", amps);
        t.putString("curve", curve.label());
        return t;
    }

    public static ProtectionSpec fromTag(CompoundTag t, ProtectionSpec fallback) {
        if (!t.contains("amps")) {
            return fallback;
        }
        return new ProtectionSpec(Math.max(1, t.getInt("amps")), TripCurve.byLabel(t.getString("curve")));
    }
}
