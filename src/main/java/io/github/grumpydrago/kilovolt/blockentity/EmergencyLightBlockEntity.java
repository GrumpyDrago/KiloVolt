package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.block.Fixture;
import io.github.grumpydrago.kilovolt.block.LightFixtureBlock;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.Units;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Non-maintained emergency light: dark while the supply is healthy, charging its nickel-cadmium battery; when the
 * supply fails (or sags below 70 %) its LEDs light from the battery until the supply returns or the battery is flat.
 * Real ones run three hours; this one runs {@link #RUN_SECONDS} of game time and recharges in about twice that.
 */
public class EmergencyLightBlockEntity extends LightFixtureBlockEntity {
    public static final double LAMP_WATTS = 3;
    public static final double RUN_SECONDS = 1800;
    public static final double CAPACITY_JOULES = LAMP_WATTS * RUN_SECONDS;
    /** Mains draw while charging, and trickle once full. */
    public static final double CHARGE_WATTS = 6;
    public static final double TRICKLE_WATTS = 0.5;
    static final double CHARGE_EFFICIENCY = 0.25;
    /** Light level on battery. */
    public static final int LIGHT = 11;
    static final double MAINS_OK = 0.7;

    private double joules = CAPACITY_JOULES;
    private boolean onBattery;

    public EmergencyLightBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.EMERGENCY_LIGHT.get(), pos, state);
    }

    @Override
    public Fixture fixture() {
        return Fixture.EMERGENCY_LIGHT;
    }

    public double charge() {
        return joules / CAPACITY_JOULES;
    }

    public boolean onBattery() {
        return onBattery;
    }

    @Override
    public void serverTick(ServerLevel level) {
        GridManager grid = GridManager.get(level);
        GridManager.NodeKey key = GridManager.NodeKey.block(worldPosition);
        boolean mains = grid.loadVoltsPerUnit(key) >= MAINS_OK;
        boolean full = joules >= CAPACITY_JOULES;
        grid.setDemand(key, full ? TRICKLE_WATTS : CHARGE_WATTS, 0.9);
        if (mains) {
            onBattery = false;
            double served = grid.servedWatts(key);
            if (!full && served > 0) {
                joules = Math.min(CAPACITY_JOULES, joules + served * CHARGE_EFFICIENCY * 0.05);
            }
        } else {
            onBattery = joules > 0;
            if (onBattery) {
                joules = Math.max(0, joules - LAMP_WATTS * 0.05);
            }
        }
        if (level.getGameTime() % 100 == 0) {
            setChanged();
        }
        int light = onBattery ? LIGHT : 0;
        BlockState state = getBlockState();
        if (state.getValue(LightFixtureBlock.LIGHT) != light) {
            level.setBlock(worldPosition, state.setValue(LightFixtureBlock.LIGHT, light)
                    .setValue(LightFixtureBlock.GLOW, Fixture.Glow.COOL), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public int comparatorSignal() {
        return ComparatorSource.fraction(charge());
    }

    @Override
    public List<ItemStack> contents() {
        return List.of();
    }

    @Override
    public boolean ownsBeam(BlockPos pos) {
        return false;
    }

    @Override
    public Component statusMessage() {
        Component name = Component.translatable(getBlockState().getBlock().getDescriptionId());
        String key = onBattery ? "message.kilovolt.emergency.on_battery" : joules < CAPACITY_JOULES
                ? "message.kilovolt.emergency.charging" : "message.kilovolt.emergency.ready";
        Component status = Component.translatable(key, Units.percent(charge()),
                Units.seconds(joules / LAMP_WATTS));
        return name.copy().append(": ").append(onBattery ? status.copy().withStyle(ChatFormatting.GOLD) : status);
    }

    @Override
    public CompoundTag snapshot() {
        CompoundTag t = new CompoundTag();
        t.putDouble("charge", charge());
        t.putBoolean("onBattery", onBattery);
        return t;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putDouble("joules", joules);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        joules = tag.contains("joules") ? tag.getDouble("joules") : CAPACITY_JOULES;
    }
}
