package io.github.grumpydrago.kilovolt.grid;

import com.mojang.logging.LogUtils;
import io.github.grumpydrago.kilovolt.sim.CableSpec;
import io.github.grumpydrago.kilovolt.sim.Cables;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * The level's passive grid (cables, connectors, switchgear, transformer windings and the switch / transformer
 * branches between them), saved with the world. On load it is restored as dormant nodes, so lines through
 * chunks nobody has visited since the restart still carry power. Generators and loads aren't saved: they only
 * take part while their chunk is loaded.
 *
 * <p>Stored as parallel arrays (one entry per node) to stay small for big networks. {@code version} is the
 * format; see {@link #load} for migrations.
 */
public final class GridTopology extends SavedData {
    public static final String NAME = "kilovolt_grid";
    /** Current format. 1: first release. */
    public static final int VERSION = 1;
    private static final Logger LOG = LogUtils.getLogger();

    /** A passive node to restore. */
    public record SavedNode(GridManager.NodeKey key, ElectricalNode node) {}

    /** A switch (closed or open) or a transformer (a = primary, b = secondary) between two saved nodes. */
    /** @param phases the phases a switch carries, as a {@link io.github.grumpydrago.kilovolt.sim.Phase#mask()} */
    public record SavedBranch(GridManager.NodeKey a, GridManager.NodeKey b, boolean transformer, boolean closed,
                              double ratio, double ohms, double reactance, double ratedAmps, int phases) {
        static SavedBranch ofSwitch(GridManager.NodeKey a, GridManager.NodeKey b, boolean closed, int phases) {
            return new SavedBranch(a, b, false, closed, 1, 0, 0, 0, phases);
        }

        static SavedBranch ofTransformer(GridManager.NodeKey primary, GridManager.NodeKey secondary, double ratio,
                                         double ohms, double reactance, double ratedAmps) {
            return new SavedBranch(primary, secondary, true, true, ratio, ohms, reactance, ratedAmps,
                    io.github.grumpydrago.kilovolt.sim.Phase.ALL);
        }
    }

    /**
     * @param guards       protective devices in unloaded chunks (see {@link DormantGuards})
     * @param destroyLater equipment that failed while unloaded, to destroy when its chunk loads (true: flashover)
     */
    public record Snapshot(List<SavedNode> nodes, List<SavedBranch> branches, List<DormantGuards.Saved> guards,
                           Map<GridManager.NodeKey, Boolean> destroyLater) {
        static final Snapshot EMPTY = new Snapshot(List.of(), List.of());

        public Snapshot(List<SavedNode> nodes, List<SavedBranch> branches) {
            this(nodes, branches, List.of(), Map.of());
        }
    }

    private final ServerLevel level;
    /** What was read from disk, until it has been handed to the grid. */
    private @Nullable Snapshot loaded;

    private GridTopology(ServerLevel level, @Nullable Snapshot loaded) {
        this.level = level;
        this.loaded = loaded;
    }

    public static GridTopology get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new Factory<>(() -> new GridTopology(level, null),
                (tag, registries) -> new GridTopology(level, read(tag)), null), NAME);
    }

    /** The saved topology, once (null after the first call, or for a new world). */
    @Nullable Snapshot takeLoaded() {
        Snapshot s = loaded;
        loaded = null;
        return s;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        GridManager grid = GridManager.getIfPresent(level);
        Snapshot snapshot = grid != null ? grid.exportPassive() : loaded != null ? loaded : Snapshot.EMPTY;
        write(snapshot, tag);
        return tag;
    }

    // ---- format -----------------------------------------------------------------------------

    public static void write(Snapshot s, CompoundTag tag) {
        tag.putInt("version", VERSION);
        ElectricalNode.Kind[] kinds = ElectricalNode.Kind.values();
        ListTag kindNames = new ListTag();
        for (ElectricalNode.Kind k : kinds) {
            kindNames.add(StringTag.valueOf(k.name()));
        }
        tag.put("kinds", kindNames);
        ListTag cableNames = new ListTag();
        Map<String, Integer> cableIndex = new HashMap<>();

        int n = s.nodes().size();
        long[] pos = new long[n];
        int[] slot = new int[n];
        int[] packed = new int[n]; // kind (8 bits) | faces (6 bits) << 8 | cable index + 1 (16 bits) << 16
        int[] channel = new int[n];
        int[] tap = new int[n];
        long[] volts = new long[n];
        long[] rating = new long[n];
        for (int i = 0; i < n; i++) {
            SavedNode sn = s.nodes().get(i);
            ElectricalNode node = sn.node();
            pos[i] = sn.key().pos();
            slot[i] = sn.key().slot();
            int cable = 0;
            if (node.cable() != null) {
                cable = 1 + cableIndex.computeIfAbsent(node.cable().id(), id -> {
                    cableNames.add(StringTag.valueOf(id));
                    return cableNames.size() - 1;
                });
            }
            packed[i] = node.kind().ordinal() | (node.faces() & 0x3F) << 8 | cable << 16;
            channel[i] = node.channel();
            tap[i] = node.tapSlot();
            volts[i] = Double.doubleToRawLongBits(node.nominalVolts());
            rating[i] = Double.doubleToRawLongBits(node.ratingFactor());
        }
        tag.put("cables", cableNames);
        tag.putLongArray("pos", pos);
        tag.putIntArray("slot", slot);
        tag.putIntArray("packed", packed);
        tag.putIntArray("channel", channel);
        tag.putIntArray("tap", tap);
        tag.putLongArray("volts", volts);
        tag.putLongArray("rating", rating);

        ListTag branches = new ListTag();
        for (SavedBranch b : s.branches()) {
            CompoundTag t = new CompoundTag();
            t.putLong("aPos", b.a().pos());
            t.putInt("aSlot", b.a().slot());
            t.putLong("bPos", b.b().pos());
            t.putInt("bSlot", b.b().slot());
            if (b.transformer()) {
                t.putDouble("ratio", b.ratio());
                t.putDouble("ohms", b.ohms());
                t.putDouble("x", b.reactance());
                t.putDouble("rated", b.ratedAmps());
            } else {
                t.putBoolean("closed", b.closed());
                if (b.phases() != io.github.grumpydrago.kilovolt.sim.Phase.ALL) {
                    t.putInt("phases", b.phases());
                }
            }
            branches.add(t);
        }
        tag.put("branches", branches);

        ListTag guards = new ListTag();
        for (DormantGuards.Saved g : s.guards()) {
            CompoundTag t = new CompoundTag();
            t.putLong("linePos", g.line().pos());
            t.putInt("lineSlot", g.line().slot());
            t.putLong("loadPos", g.load().pos());
            t.putInt("loadSlot", g.load().slot());
            t.put("spec", g.spec().toTag());
            if (g.device() != null) {
                t.putString("device", g.device());
            }
            t.putDouble("progress", g.progress());
            t.putBoolean("tripped", g.tripped());
            guards.add(t);
        }
        tag.put("guards", guards);
        long[] destroyPos = new long[s.destroyLater().size()];
        int[] destroySlot = new int[destroyPos.length];
        byte[] destroyFlash = new byte[destroyPos.length];
        int i = 0;
        for (Map.Entry<GridManager.NodeKey, Boolean> e : s.destroyLater().entrySet()) {
            destroyPos[i] = e.getKey().pos();
            destroySlot[i] = e.getKey().slot();
            destroyFlash[i] = (byte) (e.getValue() ? 1 : 0);
            i++;
        }
        tag.putLongArray("destroyPos", destroyPos);
        tag.putIntArray("destroySlot", destroySlot);
        tag.putByteArray("destroyFlash", destroyFlash);
    }

    /**
     * Reads any format up to {@link #VERSION}. A newer format (a world opened in an older KiloVolt) is ignored
     * rather than misread: the grid then rebuilds from the blocks as chunks load, as it did before saving.
     */
    public static @Nullable Snapshot read(CompoundTag tag) {
        int version = tag.getInt("version");
        if (version > VERSION) {
            LOG.warn("KiloVolt grid data is format {} (this version reads up to {}); rebuilding it from the "
                    + "blocks instead", version, VERSION);
            return null;
        }
        try {
            ListTag kindNames = tag.getList("kinds", Tag.TAG_STRING);
            ListTag cableNames = tag.getList("cables", Tag.TAG_STRING);
            long[] pos = tag.getLongArray("pos");
            int[] slot = tag.getIntArray("slot");
            int[] packed = tag.getIntArray("packed");
            int[] channel = tag.getIntArray("channel");
            int[] tap = tag.getIntArray("tap");
            long[] volts = tag.getLongArray("volts");
            long[] rating = tag.getLongArray("rating");
            int n = pos.length;
            if (slot.length != n || packed.length != n || channel.length != n || tap.length != n
                    || volts.length != n || rating.length != n) {
                throw new IllegalArgumentException("array lengths differ");
            }
            List<SavedNode> nodes = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                int kindIndex = packed[i] & 0xFF;
                int faces = packed[i] >>> 8 & 0x3F;
                int cable = packed[i] >>> 16;
                ElectricalNode.Kind kind = kindByName(kindIndex < kindNames.size() ? kindNames.getString(kindIndex)
                        : null);
                if (kind == null) {
                    continue; // a kind this version doesn't have
                }
                CableSpec spec = null;
                if (cable > 0) {
                    spec = Cables.byId(cableNames.getString(cable - 1)).orElse(null);
                    if (spec == null) {
                        continue; // unknown cable: let the block re-register it
                    }
                }
                ElectricalNode node = new ElectricalNode(kind, Double.longBitsToDouble(volts[i]), spec,
                        Double.longBitsToDouble(rating[i]), channel[i], tap[i], faces, null, null);
                nodes.add(new SavedNode(new GridManager.NodeKey(pos[i], slot[i]), node));
            }
            List<SavedBranch> branches = new ArrayList<>();
            for (Tag t : tag.getList("branches", Tag.TAG_COMPOUND)) {
                CompoundTag c = (CompoundTag) t;
                GridManager.NodeKey a = new GridManager.NodeKey(c.getLong("aPos"), c.getInt("aSlot"));
                GridManager.NodeKey b = new GridManager.NodeKey(c.getLong("bPos"), c.getInt("bSlot"));
                branches.add(c.contains("ratio")
                        ? SavedBranch.ofTransformer(a, b, c.getDouble("ratio"), c.getDouble("ohms"),
                                // "x" added within format 1: older saves get a typical X/R of 3
                                c.contains("x") ? c.getDouble("x") : 3 * c.getDouble("ohms"), c.getDouble("rated"))
                        // "phases" added within format 1: absent means all three
                        : SavedBranch.ofSwitch(a, b, c.getBoolean("closed"),
                                c.contains("phases") ? c.getInt("phases") : io.github.grumpydrago.kilovolt.sim.Phase.ALL));
            }
            // Added within format 1 (absent in older saves: nothing to restore).
            List<DormantGuards.Saved> guards = new ArrayList<>();
            for (Tag t : tag.getList("guards", Tag.TAG_COMPOUND)) {
                CompoundTag c = (CompoundTag) t;
                ProtectionSpec spec = ProtectionSpec.fromTag(c.getCompound("spec"), null);
                if (spec == null) {
                    continue;
                }
                guards.add(new DormantGuards.Saved(new GridManager.NodeKey(c.getLong("linePos"), c.getInt("lineSlot")),
                        new GridManager.NodeKey(c.getLong("loadPos"), c.getInt("loadSlot")), spec,
                        c.contains("device") ? c.getString("device") : null, c.getDouble("progress"),
                        c.getBoolean("tripped")));
            }
            long[] destroyPos = tag.getLongArray("destroyPos");
            int[] destroySlot = tag.getIntArray("destroySlot");
            byte[] destroyFlash = tag.getByteArray("destroyFlash");
            Map<GridManager.NodeKey, Boolean> destroyLater = new HashMap<>();
            for (int i = 0; i < destroyPos.length && i < destroySlot.length && i < destroyFlash.length; i++) {
                destroyLater.put(new GridManager.NodeKey(destroyPos[i], destroySlot[i]), destroyFlash[i] != 0);
            }
            return new Snapshot(nodes, branches, guards, destroyLater);
        } catch (RuntimeException e) {
            LOG.error("KiloVolt grid data is unreadable; rebuilding it from the blocks instead", e);
            return null;
        }
    }

    private static @Nullable ElectricalNode.Kind kindByName(@Nullable String name) {
        if (name == null) {
            return null;
        }
        for (ElectricalNode.Kind k : ElectricalNode.Kind.values()) {
            if (k.name().equals(name)) {
                return k;
            }
        }
        return null;
    }
}
