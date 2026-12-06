package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.block.ChargeControllerBlock;
import io.github.grumpydrago.kilovolt.block.ServerTicking;
import io.github.grumpydrago.kilovolt.grid.Units;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * MPPT charge controller: tracks the array's maximum power point and puts it straight into the battery rack.
 * DC-coupled, so it charges batteries with no grid at all (and can bring a flat off-grid system back).
 */
public class ChargeControllerBlockEntity extends BlockEntity implements ServerTicking {
    static final double TICK_SECONDS = 0.05;
    static final int RESCAN_TICKS = 20;

    private SolarArray array = SolarArray.NONE;
    private BatteryBank bank = BatteryBank.EMPTY;
    private double sun;
    private int rescan;
    private double chargingWatts;

    public ChargeControllerBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.CHARGE_CONTROLLER.get(), pos, state);
    }

    private Direction front() {
        return getBlockState().getValue(ChargeControllerBlock.FACING);
    }

    @Override
    public void serverTick(ServerLevel level) {
        if (--rescan <= 0) {
            rescan = RESCAN_TICKS;
            array = SolarArray.scan(level, worldPosition.relative(front().getOpposite()));
            bank = BatteryBank.scan(level, worldPosition.relative(front()));
            sun = SolarArray.irradiance(level);
        }
        double dc = Math.min(ChargeControllerBlock.RATED_WATTS, array.watts(sun)) * ChargeControllerBlock.EFFICIENCY;
        bank.claim(worldPosition, level.getGameTime());
        chargingWatts = bank.charge(dc, TICK_SECONDS);

        boolean active = chargingWatts > 1.0;
        BlockState state = getBlockState();
        if (state.getValue(ChargeControllerBlock.ACTIVE) != active) {
            level.setBlock(worldPosition, state.setValue(ChargeControllerBlock.ACTIVE, active), Block.UPDATE_CLIENTS);
        }
    }

    public double chargingWatts() {
        return chargingWatts;
    }

    public BatteryBank bank() {
        return bank;
    }

    public SolarArray array() {
        return array;
    }

    public Component statusMessage() {
        return Component.translatable("message.kilovolt.charge_controller.status", Units.watts(chargingWatts),
                array.lit() + "/" + array.panels(), Units.percent(sun), bank.size(), Units.percent(bank.soc()));
    }

    public CompoundTag snapshot() {
        CompoundTag t = new CompoundTag();
        t.putDouble("charging", chargingWatts);
        t.putDouble("pv", array.watts(sun));
        t.putInt("panels", array.panels());
        t.putInt("lit", array.lit());
        t.putDouble("sun", sun);
        t.putInt("modules", bank.size());
        t.putDouble("energy", bank.energyWh());
        t.putDouble("cap", bank.capacityWh());
        return t;
    }
}
