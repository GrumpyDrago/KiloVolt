package io.github.grumpydrago.kilovolt.grid;

import io.github.grumpydrago.kilovolt.KiloVoltConfig;
import io.github.grumpydrago.kilovolt.KiloVoltConfig.RealismPreset;
import io.github.grumpydrago.kilovolt.block.CableBlock;
import io.github.grumpydrago.kilovolt.block.CableRouteBlock;
import io.github.grumpydrago.kilovolt.block.TransformerBlock;
import io.github.grumpydrago.kilovolt.block.RouteCable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Conductors left CRITICAL (beyond 130 % of rating, fully heated) burn out: the cable block is destroyed,
 * a route loses that cable, an overhead wire falls. Gated by the realism preset:
 * CASUAL never, STANDARD after 5 s, HARDCORE after 2 s and it may start a fire.
 * Correctly sized breakers and fuses trip long before this.
 */
final class Burnout {
    static final int STANDARD_TICKS = 100;
    static final int HARDCORE_TICKS = 40;

    private Burnout() {}

    static void check(GridManager grid, ServerLevel level, Map<Long, Long> criticalSince) {
        RealismPreset preset = KiloVoltConfig.REALISM.get();
        if (preset == RealismPreset.CASUAL) {
            return;
        }
        boolean hardcore = preset == RealismPreset.HARDCORE;
        int ticks = hardcore ? HARDCORE_TICKS : STANDARD_TICKS;
        long now = level.getGameTime();
        List<GridManager.BurnTarget> targets = new ArrayList<>();
        for (Map.Entry<Long, Long> e : List.copyOf(criticalSince.entrySet())) {
            if (now - e.getValue() >= ticks) {
                criticalSince.remove(e.getKey());
                GridManager.BurnTarget target = grid.burnTarget(e.getKey());
                if (target != null) {
                    targets.add(target);
                }
            }
        }
        // Act after collecting: destroying blocks unregisters nodes and changes the grid's maps.
        for (GridManager.BurnTarget target : targets) {
            burn(grid, level, target, hardcore);
        }
    }

    private static void burn(GridManager grid, ServerLevel level, GridManager.BurnTarget target, boolean hardcore) {
        BlockPos pos = target.pos();
        // A block in an unloaded chunk can't be touched without loading it: it drops out of the grid now and
        // is destroyed when the chunk loads. (A wire is only save data: it falls either way.)
        if (target.wire() == null && !level.isLoaded(pos)) {
            grid.destroyWhenLoaded(new GridManager.NodeKey(pos.asLong(), target.slot()), false);
            return;
        }
        Vec3 at = Vec3.atCenterOf(pos);
        if (target.wire() != null) {
            OverheadWires.Wire wire = target.wire();
            OverheadLines.disconnect(level, wire);
            at = Vec3.atCenterOf(wire.a()).add(Vec3.atCenterOf(wire.b())).scale(0.5);
        } else {
            BlockState state = level.getBlockState(pos);
            if (target.slot() == GridManager.BLOCK_SLOT
                    && (state.getBlock() instanceof CableBlock || state.getBlock() instanceof TransformerBlock)) {
                level.destroyBlock(pos, false);
            } else if (target.slot() >= 0 && state.getBlock() instanceof CableRouteBlock) {
                level.setBlock(pos, state.setValue(CableRouteBlock.SLOTS.get(target.slot()), RouteCable.NONE),
                        Block.UPDATE_ALL);
            } else {
                return;
            }
            if (hardcore) {
                igniteNear(level, pos);
            }
        }
        level.sendParticles(ParticleTypes.LAVA, at.x, at.y, at.z, 8, 0.2, 0.2, 0.2, 0.0);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 12, 0.2, 0.3, 0.2, 0.02);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXTINGUISH_FIRE, SoundSource.BLOCKS, 1f, 0.8f);
    }

    /** Ticks an over-voltage has to last before the insulation fails (STANDARD / HARDCORE). */
    static final int FLASHOVER_STANDARD_TICKS = 60;
    static final int FLASHOVER_HARDCORE_TICKS = 20;

    /**
     * Insulation breakdown: equipment energised well above its voltage class flashes over and is destroyed
     * (a cable burns, a route loses that cable, a device or insulator shatters). CASUAL: sparks only.
     */
    static void checkFlashover(GridManager grid, ServerLevel level, Map<GridManager.NodeKey, Long> overstressedSince) {
        RealismPreset preset = KiloVoltConfig.REALISM.get();
        if (preset == RealismPreset.CASUAL) {
            return;
        }
        boolean hardcore = preset == RealismPreset.HARDCORE;
        int ticks = hardcore ? FLASHOVER_HARDCORE_TICKS : FLASHOVER_STANDARD_TICKS;
        long now = level.getGameTime();
        List<GridManager.NodeKey> failed = new ArrayList<>();
        for (Map.Entry<GridManager.NodeKey, Long> e : overstressedSince.entrySet()) {
            if (now - e.getValue() >= ticks) {
                failed.add(e.getKey());
            }
        }
        failed.forEach(overstressedSince::remove);
        for (GridManager.NodeKey key : failed) {
            if (!level.isLoaded(BlockPos.of(key.pos()))) {
                grid.destroyWhenLoaded(key, true); // as for burnout: cut out now, destroyed on load
                continue;
            }
            flashover(level, key, hardcore);
        }
    }

    /** Equipment that failed while its chunk was unloaded, now that it has loaded. */
    static void destroyArrived(ServerLevel level, GridManager.NodeKey key, boolean flashover) {
        RealismPreset preset = KiloVoltConfig.REALISM.get();
        boolean hardcore = preset == RealismPreset.HARDCORE;
        if (flashover) {
            flashover(level, key, hardcore);
        } else {
            BlockState state = level.getBlockState(BlockPos.of(key.pos()));
            int slot = key.slot() >= 0 && key.slot() < CableRouteBlock.MAX_SLOTS
                    && state.getBlock() instanceof CableRouteBlock ? key.slot() : GridManager.BLOCK_SLOT;
            burn(null, level, new GridManager.BurnTarget(BlockPos.of(key.pos()), slot, null), hardcore);
        }
    }

    private static void flashover(ServerLevel level, GridManager.NodeKey key, boolean hardcore) {
        BlockPos pos = BlockPos.of(key.pos());
        BlockState state = level.getBlockState(pos);
        if (key.slot() >= 0 && key.slot() < CableRouteBlock.MAX_SLOTS && state.getBlock() instanceof CableRouteBlock) {
            level.setBlock(pos, state.setValue(CableRouteBlock.SLOTS.get(key.slot()), RouteCable.NONE),
                    Block.UPDATE_ALL);
        } else if (!state.isAir()) {
            level.destroyBlock(pos, false);
        } else {
            return;
        }
        Vec3 at = Vec3.atCenterOf(pos);
        level.sendParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 30, 0.4, 0.4, 0.4, 0.5);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 10, 0.2, 0.3, 0.2, 0.02);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 0.7f, 1.6f);
        if (hardcore) {
            igniteNear(level, pos);
        }
    }

    private static void igniteNear(ServerLevel level, BlockPos pos) {
        for (BlockPos p : new BlockPos[] {pos, pos.above()}) {
            if (level.isEmptyBlock(p) && BaseFireBlock.canBePlacedAt(level, p, Direction.UP)) {
                level.setBlockAndUpdate(p, BaseFireBlock.getState(level, p));
                return;
            }
        }
    }
}
