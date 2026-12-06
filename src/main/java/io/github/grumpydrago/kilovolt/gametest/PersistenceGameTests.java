package io.github.grumpydrago.kilovolt.gametest;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.block.InlineDeviceBlock;
import io.github.grumpydrago.kilovolt.block.TransformerBlock;
import io.github.grumpydrago.kilovolt.blockentity.ElectricalBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.InlineDeviceBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.ResistiveHeaterBlockEntity;
import io.github.grumpydrago.kilovolt.grid.GridEvents;
import io.github.grumpydrago.kilovolt.grid.GridManager;
import io.github.grumpydrago.kilovolt.grid.GridManager.NodeKey;
import io.github.grumpydrago.kilovolt.grid.GridTopology;
import io.github.grumpydrago.kilovolt.grid.Reading;
import io.github.grumpydrago.kilovolt.grid.Readings;
import io.github.grumpydrago.kilovolt.registry.KVBlocks;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Map;
import java.util.List;
import java.util.Set;
import net.minecraft.commands.CommandSource;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Phase 13: passive equipment in unloaded chunks stays in the grid (dormant), and the passive grid is saved.
 * GameTests can't unload a chunk, so these call the same hooks Minecraft does ({@code onChunkUnloaded} then
 * {@code setRemoved} on unload; {@code clearRemoved} and {@code onLoad} when it comes back).
 */
@GameTestHolder(KiloVolt.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PersistenceGameTests {
    private static final String ROW = "empty_12x3x3";

    private PersistenceGameTests() {}

    private static BlockPos at(int x) {
        return new BlockPos(x, 1, 1);
    }

    private static Reading read(GameTestHelper h, BlockPos pos) {
        Reading r = Readings.at(h.getLevel(), h.absolutePos(pos));
        if (r == null) {
            throw new GameTestAssertException("no reading at " + pos);
        }
        return r;
    }

    private static void line(GameTestHelper h) {
        h.setBlock(at(0), KVBlocks.CREATIVE_GENERATOR.get());
        for (int x = 1; x <= 4; x++) {
            h.setBlock(at(x), KVBlocks.STANDARD_LV_CABLE.get());
        }
        h.setBlock(at(5), KVBlocks.RESISTIVE_HEATER.get());
        ResistiveHeaterBlockEntity heater = h.getBlockEntity(at(5));
        heater.setSetting(2);
    }

    private static void unload(ElectricalBlockEntity be) {
        be.onChunkUnloaded();
        be.setRemoved();
    }

    /** A cable whose chunk unloads stays in the grid; the heater beyond it keeps its supply. */
    @GameTest(template = ROW, timeoutTicks = 200)
    public static void unloadedCableStaysDormant(GameTestHelper h) {
        line(h);
        GridManager grid = GridManager.get(h.getLevel());
        NodeKey key = NodeKey.block(h.absolutePos(at(2)));
        ElectricalBlockEntity cable = h.getBlockEntity(at(2));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(read(h, at(5)).servedWatts() > 1999, "heater on"))
                .thenExecute(() -> {
                    unload(cable);
                    h.assertTrue(grid.isDormant(key), "cable dormant, not removed");
                })
                .thenIdle(10)
                .thenExecute(() -> h.assertTrue(read(h, at(5)).servedWatts() > 1999, "still on through it"))
                .thenExecute(() -> {
                    cable.clearRemoved();
                    cable.onLoad(); // the chunk is back: the block entity takes its node back
                    h.assertTrue(!grid.isDormant(key) && grid.node(key) != null, "live again");
                })
                .thenIdle(10)
                .thenExecute(() -> h.assertTrue(read(h, at(5)).servedWatts() > 1999, "on after reload"))
                .thenSucceed();
    }

    /** A dormant node whose block is gone (its chunk loaded, nothing took it back) is purged. */
    @GameTest(template = ROW, timeoutTicks = 300)
    public static void staleDormantNodeIsPurged(GameTestHelper h) {
        line(h);
        GridManager grid = GridManager.get(h.getLevel());
        NodeKey key = NodeKey.block(h.absolutePos(at(2)));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(read(h, at(5)).servedWatts() > 1999, "heater on"))
                .thenExecute(() -> {
                    unload(h.getBlockEntity(at(2)));
                    // The block vanishes while "unloaded" (an external edit): no block entity will reclaim it.
                    h.getLevel().removeBlockEntity(h.absolutePos(at(2)));
                    h.getLevel().setBlock(h.absolutePos(at(2)), net.minecraft.world.level.block.Blocks.AIR
                            .defaultBlockState(), 2 | 16);
                    h.assertTrue(grid.isDormant(key), "dormant");
                })
                .thenWaitUntil(() -> h.assertTrue(grid.node(key) == null, "purged after the grace period"))
                .thenWaitUntil(() -> h.assertTrue(!read(h, at(5)).energised(), "and the heater is cut off"))
                .thenSucceed();
    }

    /**
     * Restoring a saved line: the snapshot of a cable run, shifted one row over where only a generator and a
     * heater stand, powers the heater through the restored (dormant) cables; since no blocks back them up,
     * they're purged after the grace period and the heater goes dark.
     */
    @GameTest(template = ROW, timeoutTicks = 300)
    public static void restoredTopologyCarriesPower(GameTestHelper h) {
        line(h);
        GridManager grid = GridManager.get(h.getLevel());
        BlockPos gen = new BlockPos(0, 1, 2);
        BlockPos load = new BlockPos(5, 1, 2);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(read(h, at(5)).servedWatts() > 1999, "original line on"))
                .thenExecute(() -> {
                    h.setBlock(gen, KVBlocks.CREATIVE_GENERATOR.get());
                    h.setBlock(load, KVBlocks.RESISTIVE_HEATER.get());
                    ((ResistiveHeaterBlockEntity) h.getBlockEntity(load)).setSetting(2);
                    long shift = h.absolutePos(new BlockPos(0, 1, 2)).asLong() - h.absolutePos(at(0)).asLong();
                    java.util.List<GridTopology.SavedNode> moved = new java.util.ArrayList<>();
                    Set<Long> cables = new HashSet<>();
                    for (int x = 1; x <= 4; x++) {
                        cables.add(h.absolutePos(at(x)).asLong());
                    }
                    BlockPos step = h.absolutePos(new BlockPos(0, 1, 2)).subtract(h.absolutePos(at(0)));
                    for (GridTopology.SavedNode n : grid.exportPassive().nodes()) {
                        if (cables.contains(n.key().pos())) {
                            moved.add(new GridTopology.SavedNode(new NodeKey(BlockPos.of(n.key().pos()).offset(step)
                                    .asLong(), n.key().slot()), n.node()));
                        }
                    }
                    h.assertTrue(moved.size() == 4 && shift != 0, "four cables to restore, got " + moved.size());
                    // Cut the original line (blocks touching each other connect, and its heater is next to ours).
                    h.setBlock(at(1), net.minecraft.world.level.block.Blocks.AIR);
                    grid.restore(new GridTopology.Snapshot(moved, java.util.List.of()));
                    h.assertTrue(grid.isDormant(moved.getFirst().key()), "restored as dormant");
                })
                .thenWaitUntil(() -> h.assertTrue(read(h, load).servedWatts() > 1999, "powered through them"))
                .thenWaitUntil(() -> h.assertTrue(!read(h, load).energised(), "purged: no blocks behind them"))
                .thenSucceed();
    }

    /**
     * The passive grid round-trips through the save format: cables, an open breaker's switch and a
     * transformer's tap ratio; generators and loads aren't saved.
     */
    @GameTest(template = ROW, timeoutTicks = 100)
    public static void passiveTopologyRoundTrips(GameTestHelper h) {
        h.setBlock(at(0), KVBlocks.CREATIVE_GENERATOR.get());
        h.setBlock(at(1), KVBlocks.STANDARD_LV_CABLE.get());
        h.setBlock(at(2), KVBlocks.CIRCUIT_BREAKER.get().defaultBlockState()
                .setValue(InlineDeviceBlock.FACING, Direction.EAST));
        h.setBlock(at(3), KVBlocks.STANDARD_LV_CABLE.get());
        h.setBlock(at(4), KVBlocks.PAD_TRANSFORMER.get().defaultBlockState()
                .setValue(TransformerBlock.FACING, Direction.WEST));
        h.setBlock(at(5), KVBlocks.MV_CABLE.get());
        h.setBlock(at(6), KVBlocks.RESISTIVE_HEATER.get());
        InlineDeviceBlockEntity breaker = h.getBlockEntity(at(2));
        h.runAfterDelay(5, () -> {
            breaker.setClosed(false);
            GridManager grid = GridManager.get(h.getLevel());
            GridTopology.Snapshot snap = grid.exportPassive();
            CompoundTag tag = new CompoundTag();
            GridTopology.write(snap, tag);
            GridTopology.Snapshot back = GridTopology.read(tag);
            h.assertTrue(back != null, "readable");
            Set<GridTopology.SavedNode> want = new HashSet<>(snap.nodes());
            h.assertTrue(want.equals(new HashSet<>(back.nodes())), "nodes round-trip");
            h.assertTrue(new HashSet<>(snap.branches()).equals(new HashSet<>(back.branches())), "branches round-trip");
            Set<Long> saved = new HashSet<>();
            back.nodes().forEach(n -> saved.add(n.key().pos()));
            for (int x = 1; x <= 5; x++) {
                h.assertTrue(saved.contains(h.absolutePos(at(x)).asLong()), "passive block at " + x + " saved");
            }
            h.assertTrue(!saved.contains(h.absolutePos(at(0)).asLong()), "generator not saved");
            h.assertTrue(!saved.contains(h.absolutePos(at(6)).asLong()), "heater not saved");
            h.assertTrue(back.branches().stream().anyMatch(b -> !b.transformer() && !b.closed()), "breaker open");
            h.assertTrue(back.branches().stream().anyMatch(b -> b.transformer() && b.ratio() > 0), "transformer");
            // Protection watched in unloaded chunks, and equipment waiting to be destroyed, survive a restart.
            GridManager.NodeKey line = new GridManager.NodeKey(123L, 10);
            GridManager.NodeKey load = new GridManager.NodeKey(123L, 11);
            var guard = new io.github.grumpydrago.kilovolt.grid.DormantGuards.Saved(line, load,
                    io.github.grumpydrago.kilovolt.grid.ProtectionSpec.DEFAULT_MCB, "breaker", 0.4, true);
            var way = new io.github.grumpydrago.kilovolt.grid.DormantGuards.Saved(line, new GridManager.NodeKey(456L, 2),
                    io.github.grumpydrago.kilovolt.grid.ProtectionSpec.DEFAULT_MCB, null, 0.1, false);
            GridTopology.Snapshot pending = new GridTopology.Snapshot(List.of(), List.of(), List.of(guard, way),
                    Map.of(new GridManager.NodeKey(789L, -1), false, new GridManager.NodeKey(789L, 2), true));
            CompoundTag pendingTag = new CompoundTag();
            GridTopology.write(pending, pendingTag);
            GridTopology.Snapshot pendingBack = GridTopology.read(pendingTag);
            h.assertTrue(pendingBack != null && pendingBack.guards().equals(pending.guards()), "guards round-trip");
            h.assertTrue(pendingBack.destroyLater().equals(pending.destroyLater()), "pending destruction round-trips");
            CompoundTag future = tag.copy();
            future.putInt("version", GridTopology.VERSION + 1);
            h.assertTrue(GridTopology.read(future) == null, "a newer format is ignored, not misread");
            h.succeed();
        });
    }

    /**
     * Save compatibility: every KiloVolt block entity saves and reloads to the same data, and loads from an
     * empty tag (data written before a field existed) without failing.
     */
    @GameTest(template = ROW, timeoutTicks = 100)
    public static void blockEntitiesRoundTripTheirData(GameTestHelper h) {
        var registries = h.getLevel().registryAccess();
        BlockPos pos = at(6);
        int checked = 0;
        for (var holder : KVBlocks.BLOCKS.getEntries()) {
            net.minecraft.world.level.block.Block block = holder.get();
            net.minecraft.world.level.block.state.BlockState state = block.defaultBlockState();
            if (!state.hasBlockEntity()) {
                continue;
            }
            h.setBlock(pos, state);
            net.minecraft.world.level.block.entity.BlockEntity be = h.getBlockEntity(pos);
            BlockPos abs = h.absolutePos(pos);
            CompoundTag saved = be.saveWithFullMetadata(registries);
            var copy = net.minecraft.world.level.block.entity.BlockEntity.loadStatic(abs, state, saved, registries);
            h.assertTrue(copy != null, "reloads: " + holder.getId());
            CompoundTag again = copy.saveWithFullMetadata(registries);
            h.assertTrue(saved.equals(again), holder.getId() + " round-trips: " + saved + " vs " + again);
            CompoundTag bare = new CompoundTag();
            bare.putString("id", saved.getString("id"));
            h.assertTrue(net.minecraft.world.level.block.entity.BlockEntity.loadStatic(abs, state, bare, registries)
                    != null, "loads from an empty tag: " + holder.getId());
            h.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR);
            checked++;
        }
        h.assertTrue(checked > 30, "checked " + checked + " block entities");
        h.succeed();
    }

    /** {@code /kilovolt stats} runs for an operator and counts this level's grid. */
    @GameTest(template = ROW, timeoutTicks = 100)
    public static void statsCommandReports(GameTestHelper h) {
        line(h);
        h.runAfterDelay(20, () -> {
            var server = h.getLevel().getServer();
            List<String> lines = new ArrayList<>();
            var source = server.createCommandSourceStack().withPermission(4).withSource(new CommandSource() {
                @Override
                public void sendSystemMessage(Component message) {
                    lines.add(message.getString());
                }

                @Override
                public boolean acceptsSuccess() {
                    return true;
                }

                @Override
                public boolean acceptsFailure() {
                    return true;
                }

                @Override
                public boolean shouldInformAdmins() {
                    return false;
                }
            });
            int levels;
            try {
                levels = server.getCommands().getDispatcher().execute("kilovolt stats", source);
            } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
                throw new GameTestAssertException("command failed: " + e.getMessage());
            }
            GridManager.Stats stats = GridManager.get(h.getLevel()).stats();
            h.assertTrue(levels >= 1 && stats.nodes() >= 6 && stats.islands() >= 1, "stats " + stats);
            h.assertTrue(stats.solvesPerSecond() > 0 && stats.solveMillis() > 0, "solver timing " + stats);
            h.assertTrue(stats.machines() >= 2 && stats.machineMillis() > 0 && stats.gridMillis() > 0,
                    "server-thread timing " + stats);
            KiloVolt.LOGGER.info("/kilovolt stats:\n{}", String.join("\n", lines));
            h.assertTrue(lines.stream().anyMatch(l -> l.startsWith("Server thread:"))
                    && lines.stream().anyMatch(l -> l.contains("Solver thread:")), "both threads reported");
            h.assertTrue(GridEvents.serverLoad().averageMillis() >= stats.mainMillis() * 0.5,
                    "server-wide load covers this level");
            var player = source.withPermission(0);
            h.assertTrue(server.getCommands().getDispatcher().getRoot().getChild("kilovolt")
                    .canUse(player) == false, "operators only");
            h.succeed();
        });
    }
}
