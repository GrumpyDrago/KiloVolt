package io.github.grumpydrago.kilovolt.grid;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Stored energy and health of a battery, carried by the item so a battery keeps them when picked up. */
public record BatteryCharge(double energyWh, double health) {
    public static final Codec<BatteryCharge> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.DOUBLE.fieldOf("energy_wh").forGetter(BatteryCharge::energyWh),
            Codec.DOUBLE.fieldOf("health").forGetter(BatteryCharge::health)).apply(i, BatteryCharge::new));

    public static final StreamCodec<ByteBuf, BatteryCharge> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, BatteryCharge::energyWh, ByteBufCodecs.DOUBLE, BatteryCharge::health,
            BatteryCharge::new);
}
