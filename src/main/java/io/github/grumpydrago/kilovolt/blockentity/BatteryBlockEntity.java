package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.block.BatteryBlock;
import io.github.grumpydrago.kilovolt.grid.BatteryCharge;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import io.github.grumpydrago.kilovolt.registry.KVDataComponents;
import io.github.grumpydrago.kilovolt.sim.storage.BatteryChemistry;
import io.github.grumpydrago.kilovolt.sim.storage.BatteryState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** One battery module's charge and health. It is passive: an inverter or other device charges and drains it. */
public class BatteryBlockEntity extends BlockEntity implements ComparatorSource {
    private final BatteryState battery;

    public BatteryBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.BATTERY.get(), pos, state);
        this.battery = new BatteryState(state.getBlock() instanceof BatteryBlock b ? b.chemistry()
                : BatteryChemistry.LEAD_ACID);
    }

    private final ComparatorSource.Tracker comparator = new ComparatorSource.Tracker();

    @Override
    public ComparatorSource.Tracker comparatorTracker() {
        return comparator;
    }

    @Override
    public int comparatorSignal() {
        return ComparatorSource.fraction(battery.soc());
    }

    public BatteryState battery() {
        return battery;
    }

    /** Call after charging or draining: saves and updates the charge gauge. */
    public void changed() {
        setChanged();
        if (level != null && !level.isClientSide) {
            int lvl = BatteryBlock.level(battery.soc());
            BlockState state = getBlockState();
            if (state.hasProperty(BatteryBlock.CHARGE) && state.getValue(BatteryBlock.CHARGE) != lvl) {
                level.setBlock(worldPosition, state.setValue(BatteryBlock.CHARGE, lvl), Block.UPDATE_CLIENTS);
            }
            comparator.update(this);
        }
    }

    /** For tests and creative use. */
    public void setCharge(double energyWh, double health) {
        battery.set(energyWh, health);
        changed();
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        BatteryCharge charge = input.get(KVDataComponents.BATTERY.get());
        if (charge != null) {
            battery.set(charge.energyWh(), charge.health());
        }
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(KVDataComponents.BATTERY.get(), new BatteryCharge(battery.energyWh(), battery.health()));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putDouble("energy", battery.energyWh());
        tag.putDouble("health", battery.health());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        battery.set(tag.getDouble("energy"), tag.contains("health") ? tag.getDouble("health") : 1.0);
    }

    public CompoundTag snapshot() {
        CompoundTag t = new CompoundTag();
        t.putString("chem", battery.chemistry().id());
        t.putDouble("energy", battery.energyWh());
        t.putDouble("cap", battery.capacityWh());
        t.putDouble("health", battery.health());
        return t;
    }
}
