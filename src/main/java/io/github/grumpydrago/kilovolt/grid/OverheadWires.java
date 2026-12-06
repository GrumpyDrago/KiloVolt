package io.github.grumpydrago.kilovolt.grid;

import io.github.grumpydrago.kilovolt.sim.CableSpec;
import io.github.grumpydrago.kilovolt.sim.Cables;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * All overhead wires in a level, saved with the world and independent of chunk loading.
 * Use {@link OverheadLines} to add or remove wires (it also updates the grid and clients).
 */
public final class OverheadWires extends SavedData {
    public static final String NAME = "kilovolt_overhead_wires";
    private static final Factory<OverheadWires> FACTORY = new Factory<>(OverheadWires::new, OverheadWires::load, null);

    private final Set<Wire> wires = new LinkedHashSet<>();
    private final Map<Long, List<Wire>> byPos = new HashMap<>();
    /** Wires by {@link #region} of their midpoint, so players can be sent only what's near them. */
    private final Map<Long, Set<Wire>> byRegion = new HashMap<>();

    /** Regions are {@code 1 << REGION_SHIFT} blocks square (256). */
    public static final int REGION_SHIFT = 8;

    /** Region of a block column, as a packed (x, z) like {@link net.minecraft.world.level.ChunkPos#asLong}. */
    public static long region(int blockX, int blockZ) {
        return net.minecraft.world.level.ChunkPos.asLong(blockX >> REGION_SHIFT, blockZ >> REGION_SHIFT);
    }

    /** Region of a wire's midpoint. */
    public static long region(Wire wire) {
        return region((wire.a().getX() + wire.b().getX()) >> 1, (wire.a().getZ() + wire.b().getZ()) >> 1);
    }

    /** Wires whose midpoint is in {@code region}. */
    public Set<Wire> inRegion(long region) {
        Set<Wire> set = byRegion.get(region);
        return set == null ? Set.of() : Collections.unmodifiableSet(set);
    }

    /** A wire between two connectors; endpoints are stored in a canonical order. */
    public record Wire(BlockPos a, BlockPos b, String specId) {
        public static Wire of(BlockPos x, BlockPos y, CableSpec spec) {
            return x.asLong() < y.asLong() ? new Wire(x.immutable(), y.immutable(), spec.id())
                    : new Wire(y.immutable(), x.immutable(), spec.id());
        }

        /** Straight-line distance between the connectors, in metres. */
        public double length() {
            return Math.sqrt(a.distSqr(b));
        }

        public BlockPos other(BlockPos end) {
            return end.equals(a) ? b : a;
        }

        public CableSpec spec() {
            return Cables.byId(specId).orElse(Cables.LV_OVERHEAD);
        }
    }

    public static OverheadWires get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    public List<Wire> at(BlockPos pos) {
        List<Wire> list = byPos.get(pos.asLong());
        return list == null ? List.of() : Collections.unmodifiableList(list);
    }

    public Collection<Wire> all() {
        return Collections.unmodifiableSet(wires);
    }

    boolean add(Wire wire) {
        if (!wires.add(wire)) {
            return false;
        }
        index(wire);
        setDirty();
        return true;
    }

    boolean remove(Wire wire) {
        if (!wires.remove(wire)) {
            return false;
        }
        Set<Wire> regional = byRegion.get(region(wire));
        if (regional != null) {
            regional.remove(wire);
            if (regional.isEmpty()) {
                byRegion.remove(region(wire));
            }
        }
        for (BlockPos end : List.of(wire.a(), wire.b())) {
            List<Wire> list = byPos.get(end.asLong());
            if (list != null) {
                list.remove(wire);
                if (list.isEmpty()) {
                    byPos.remove(end.asLong());
                }
            }
        }
        setDirty();
        return true;
    }

    private void index(Wire wire) {
        byPos.computeIfAbsent(wire.a().asLong(), k -> new java.util.ArrayList<>(2)).add(wire);
        byPos.computeIfAbsent(wire.b().asLong(), k -> new java.util.ArrayList<>(2)).add(wire);
        byRegion.computeIfAbsent(region(wire), k -> new LinkedHashSet<>()).add(wire);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Wire w : wires) {
            CompoundTag t = new CompoundTag();
            t.putLong("a", w.a().asLong());
            t.putLong("b", w.b().asLong());
            t.putString("spec", w.specId());
            list.add(t);
        }
        tag.put("wires", list);
        return tag;
    }

    public static OverheadWires load(CompoundTag tag, HolderLookup.Provider registries) {
        OverheadWires data = new OverheadWires();
        ListTag list = tag.getList("wires", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            Wire wire = new Wire(BlockPos.of(t.getLong("a")), BlockPos.of(t.getLong("b")), t.getString("spec"));
            if (data.wires.add(wire)) {
                data.index(wire);
            }
        }
        return data;
    }
}
