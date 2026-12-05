package io.github.grumpydrago.kilovolt.grid;

import io.github.grumpydrago.kilovolt.KiloVoltConfig;
import io.github.grumpydrago.kilovolt.KiloVoltConfig.RealismPreset;
import io.github.grumpydrago.kilovolt.block.CableBlock;
import io.github.grumpydrago.kilovolt.block.CableRouteBlock;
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
            burn(level, target, hardcore);
        }
    }

    private static void burn(ServerLevel level, GridManager.BurnTarget target, boolean hardcore) {
        BlockPos pos = target.pos();
        Vec3 at = Vec3.atCenterOf(pos);
        if (target.wire() != null) {
            OverheadWires.Wire wire = target.wire();
            OverheadLines.disconnect(level, wire);
            at = Vec3.atCenterOf(wire.a()).add(Vec3.atCenterOf(wire.b())).scale(0.5);
        } else {
            BlockState state = level.getBlockState(pos);
            if (target.slot() == GridManager.BLOCK_SLOT && state.getBlock() instanceof CableBlock) {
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

    private static void igniteNear(ServerLevel level, BlockPos pos) {
        for (BlockPos p : new BlockPos[] {pos, pos.above()}) {
            if (level.isEmptyBlock(p) && BaseFireBlock.canBePlacedAt(level, p, Direction.UP)) {
                level.setBlockAndUpdate(p, BaseFireBlock.getState(level, p));
                return;
            }
        }
    }
}
