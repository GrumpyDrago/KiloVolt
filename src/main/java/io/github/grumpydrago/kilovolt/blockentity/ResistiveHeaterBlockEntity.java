package io.github.grumpydrago.kilovolt.blockentity;

import io.github.grumpydrago.kilovolt.block.HeaterBlock;
import io.github.grumpydrago.kilovolt.block.ServerTicking;
import io.github.grumpydrago.kilovolt.grid.ElectricalNode;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.registry.KVBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Test load with a selectable fixed power draw. */
public class ResistiveHeaterBlockEntity extends ElectricalBlockEntity implements ServerTicking {
    public static final double[] SETTINGS_WATTS = {500, 1000, 2000, 3000, 5000};
    private static final int DEFAULT_SETTING = 2;

    private int setting = DEFAULT_SETTING;

    public ResistiveHeaterBlockEntity(BlockPos pos, BlockState state) {
        super(KVBlockEntities.RESISTIVE_HEATER.get(), pos, state);
    }

    @Override
    protected ElectricalNode describe() {
        return ElectricalNode.load(ElectricalNode.Kind.LOAD, 0);
    }

    @Override
    public Reading.Kind readingKind() {
        return Reading.Kind.HEATER;
    }

    public double watts() {
        return SETTINGS_WATTS[setting];
    }

    /** @return the new setting in watts */
    public double cycleSetting() {
        setSetting((setting + 1) % SETTINGS_WATTS.length);
        return watts();
    }

    public void setSetting(int index) {
        setting = Math.floorMod(index, SETTINGS_WATTS.length);
        setChanged();
    }

    @Override
    public void serverTick(ServerLevel level) {
        GridManager grid = GridManager.get(level);
        grid.setDemand(worldPosition, watts());
        if (level.getGameTime() % 10 == 0) {
            boolean lit = grid.servedWatts(worldPosition) > 0.5 * watts();
            BlockState state = getBlockState();
            if (state.getValue(HeaterBlock.LIT) != lit) {
                level.setBlock(worldPosition, state.setValue(HeaterBlock.LIT, lit), Block.UPDATE_CLIENTS);
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("setting", setting);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        setting = tag.contains("setting") ? Math.floorMod(tag.getInt("setting"), SETTINGS_WATTS.length) : DEFAULT_SETTING;
    }
}
