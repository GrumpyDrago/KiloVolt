package io.github.grumpydrago.kilovolt.block;

import io.github.grumpydrago.kilovolt.blockentity.JunctionBoxBlockEntity;
import io.github.grumpydrago.kilovolt.sim.CableSpec;
import io.github.grumpydrago.kilovolt.sim.VoltageClass;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Breaks one circuit out of a cable route: connects the chosen slot of any adjacent tray / trench /
 * catwalk / conduit to ordinary cables and devices. Right-click to choose the slot.
 */
public class JunctionBoxBlock extends DeviceBlock {
    public static final IntegerProperty TAP = IntegerProperty.create("tap", 0, CableRouteBlock.MAX_SLOTS - 1);

    public JunctionBoxBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type) {
        super(properties, type);
        registerDefaultState(stateDefinition.any().setValue(TAP, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(TAP);
    }

    /**
     * The class of cable in the tapped slot of the routes next to {@code pos} (the highest, if they differ), or
     * {@code null} if some neighbour isn't loaded and so can't be looked at. A box tapping an MV slot is an MV box:
     * MV cables fit it, LV ones don't.
     */
    public static @org.jetbrains.annotations.Nullable VoltageClass tapClass(BlockGetter level, BlockPos pos, int tap) {
        VoltageClass result = VoltageClass.LV;
        boolean all = true;
        for (Direction dir : Direction.values()) {
            BlockPos next = pos.relative(dir);
            if (level instanceof LevelReader reader && !reader.hasChunkAt(next)) {
                all = false;
                continue;
            }
            BlockState neighbour = level.getBlockState(next);
            if (neighbour.getBlock() instanceof CableRouteBlock) {
                CableSpec spec = CableRouteBlock.cableIn(neighbour, tap).spec();
                if (spec != null && spec.voltageClass().ordinal() > result.ordinal()) {
                    result = spec.voltageClass();
                }
            }
        }
        return result.ordinal() > 0 || all ? result : null;
    }

    @Override
    public VoltageClass terminalClass(BlockGetter level, BlockPos pos, BlockState state, Direction side) {
        VoltageClass c = tapClass(level, pos, state.getValue(TAP));
        return c == null ? VoltageClass.LV : c;
    }

    /** A route's slot changing class re-classes the box, and the cables round it redraw to suit. */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbour, BlockPos from,
                                   boolean moving) {
        super.neighborChanged(state, level, pos, neighbour, from, moving);
        if (level.isClientSide) {
            return;
        }
        boolean changed = level.getBlockEntity(pos) instanceof JunctionBoxBlockEntity box && box.reclassify();
        if (changed || level.getBlockState(from).getBlock() instanceof CableRouteBlock) {
            state.updateNeighbourShapes(level, pos, Block.UPDATE_ALL);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!level.isClientSide) {
            int next = (state.getValue(TAP) + 1) % CableRouteBlock.MAX_SLOTS;
            level.setBlock(pos, state.setValue(TAP, next), Block.UPDATE_ALL);
            if (level.getBlockEntity(pos) instanceof JunctionBoxBlockEntity box) {
                box.reclassify();
            }
            level.getBlockState(pos).updateNeighbourShapes(level, pos, Block.UPDATE_ALL);
            player.displayClientMessage(Component.translatable("message.kilovolt.junction_tap", next + 1), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Cable glands 7 px up on every side (see blender/batch7_cables.py). */
    @Override
    public float cableEntryHeight(BlockState state, net.minecraft.core.Direction side) {
        return 7f;
    }

    @Override
    public boolean hasCableEntries(BlockState state) {
        return true;
    }
}
