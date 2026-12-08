package io.github.grumpydrago.kilovolt.grid;

import io.github.grumpydrago.kilovolt.block.LightBeamBlock;
import io.github.grumpydrago.kilovolt.blockentity.LightFixtureBlockEntity;
import io.github.grumpydrago.kilovolt.registry.KVBlocks;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Which fitting owns each light beam block ({@link LightBeamBlock}). Kept in memory only: after a restart the beams
 * find no owner and remove themselves, and the fittings put them back on their next update.
 */
public final class LightBeams {
    private static final Map<ServerLevel, Map<Long, Long>> OWNERS = new WeakHashMap<>();

    private LightBeams() {}

    private static Map<Long, Long> owners(ServerLevel level) {
        return OWNERS.computeIfAbsent(level, l -> new HashMap<>());
    }

    /** Whether the beam at {@code pos} still has a loaded fitting that wants it. */
    public static boolean wanted(ServerLevel level, BlockPos pos) {
        Long owner = owners(level).get(pos.asLong());
        if (owner == null) {
            return false;
        }
        BlockPos o = BlockPos.of(owner);
        boolean wanted = level.isLoaded(o) && level.getBlockEntity(o) instanceof LightFixtureBlockEntity f
                && f.ownsBeam(pos);
        if (!wanted) {
            owners(level).remove(pos.asLong());
        }
        return wanted;
    }

    /**
     * Moves {@code owner}'s beams from {@code old} to {@code wanted} (position → light level): removes the ones no
     * longer wanted and places the rest where there is air (or a beam nobody else wants).
     *
     * @return the beams it now has
     */
    public static List<BlockPos> update(ServerLevel level, BlockPos owner, Collection<BlockPos> old,
                                        Map<BlockPos, Integer> wanted) {
        Map<Long, Long> owners = owners(level);
        for (BlockPos p : old) {
            if (!wanted.containsKey(p)) {
                release(level, owner, p);
            }
        }
        List<BlockPos> placed = new ArrayList<>();
        BlockState beam = KVBlocks.LIGHT_BEAM.get().defaultBlockState();
        for (Map.Entry<BlockPos, Integer> e : wanted.entrySet()) {
            BlockPos p = e.getKey();
            if (!level.isLoaded(p) || level.isOutsideBuildHeight(p)) {
                continue;
            }
            Long other = owners.get(p.asLong());
            if (other != null && other != owner.asLong() && wanted(level, p)) {
                continue; // another fitting's beam
            }
            BlockState here = level.getBlockState(p);
            boolean ours = here.is(KVBlocks.LIGHT_BEAM.get());
            if (!ours && !here.isAir()) {
                continue;
            }
            int lightLevel = Math.max(1, Math.min(15, e.getValue()));
            owners.put(p.asLong(), owner.asLong());
            if (!ours || here.getValue(LightBeamBlock.LEVEL) != lightLevel) {
                level.setBlock(p, beam.setValue(LightBeamBlock.LEVEL, lightLevel), Block.UPDATE_ALL);
            }
            placed.add(p.immutable());
        }
        return placed;
    }

    /** Takes {@code owner}'s beam at {@code pos} away. */
    public static void release(ServerLevel level, BlockPos owner, BlockPos pos) {
        Map<Long, Long> owners = owners(level);
        Long o = owners.get(pos.asLong());
        if (o != null && o == owner.asLong()) {
            owners.remove(pos.asLong());
            if (level.isLoaded(pos) && level.getBlockState(pos).is(KVBlocks.LIGHT_BEAM.get())) {
                level.removeBlock(pos, false);
            }
        }
    }

    public static void releaseAll(ServerLevel level, BlockPos owner, Collection<BlockPos> beams) {
        for (BlockPos p : beams) {
            release(level, owner, p);
        }
    }
}
