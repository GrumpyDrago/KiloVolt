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
