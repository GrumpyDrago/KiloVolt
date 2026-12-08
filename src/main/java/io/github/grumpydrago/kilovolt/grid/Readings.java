package io.github.grumpydrago.kilovolt.grid;

import io.github.grumpydrago.kilovolt.block.CableRouteBlock;
import io.github.grumpydrago.kilovolt.block.InlineDeviceBlock;
import io.github.grumpydrago.kilovolt.block.RouteCable;
import io.github.grumpydrago.kilovolt.block.WayState;
import io.github.grumpydrago.kilovolt.blockentity.DistributionBoardBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.InlineDeviceBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.CableRouteBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.ElectricalBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.FeLoadBankBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.FeOutletBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.AtsBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.BatteryBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.ChargeControllerBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.GeneratorBlockEntity;
import io.github.grumpydrago.kilovolt.multiblock.PlantControllerBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.InverterBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.TransformerBlockEntity;
import io.github.grumpydrago.kilovolt.blockentity.UpsBlockEntity;
import io.github.grumpydrago.kilovolt.sim.VoltageClass;
import io.github.grumpydrago.kilovolt.sim.grid.ThermalStage;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/** Builds {@link Reading}s for blocks and turns them into text (multimeter chat and Jade tooltip). */
public final class Readings {
    private Readings() {}

    /** Server side. Null when the block isn't electrical. */
    public static @Nullable Reading at(ServerLevel level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof FeLoadBankBlockEntity bank) {
            return Reading.feOnly(Reading.Kind.FE_LOAD_BANK, bank.averageFePerTick());
        }
        if (!(be instanceof ElectricalBlockEntity electrical)) {
            return null;
        }
        GridManager grid = GridManager.getIfPresent(level);
        Reading reading = grid == null ? null : grid.read(pos, electrical.readingKind());
        if (reading != null && be instanceof FeOutletBlockEntity outlet) {
            reading = reading.withFePerTick(outlet.deliveredFePerTick());
        }
        return reading;
    }

    /**
     * Everything the readout shows for a block, as a tag so Jade can ship it to the client.
     * Null when the block has nothing to show.
     */
    public static @Nullable CompoundTag snapshot(ServerLevel level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof InlineDeviceBlockEntity device) {
            CompoundTag tag = new CompoundTag();
            tag.put("dev", device.snapshot(GridManager.getIfPresent(level)));
            return tag;
        }
        if (be instanceof BatteryBlockEntity battery) {
            CompoundTag tag = new CompoundTag();
            tag.put("batt", battery.snapshot());
            return tag;
        }
        GridManager present = GridManager.getIfPresent(level);
        if (be instanceof InverterBlockEntity inverter) {
            CompoundTag tag = new CompoundTag();
            tag.put("inv", inverter.snapshot(present));
            return tag;
        }
        if (be instanceof UpsBlockEntity ups) {
            CompoundTag tag = new CompoundTag();
            tag.put("ups", ups.snapshot(present));
            return tag;
        }
        if (be instanceof AtsBlockEntity ats) {
            CompoundTag tag = new CompoundTag();
            tag.put("ats", ats.snapshot(present));
            return tag;
        }
        if (be instanceof GeneratorBlockEntity generator) {
            CompoundTag tag = new CompoundTag();
            tag.put("gen", generator.snapshot(present));
            return tag;
        }
        if (be instanceof PlantControllerBlockEntity plant) {
            CompoundTag tag = new CompoundTag();
            tag.put("plant", plant.snapshot(present));
            return tag;
        }
        if (be instanceof io.github.grumpydrago.kilovolt.blockentity.GridMonitorBlockEntity monitor) {
            CompoundTag tag = new CompoundTag();
            tag.put("mon", monitor.snapshot());
            return tag;
        }
        if (be instanceof ChargeControllerBlockEntity controller) {
            CompoundTag tag = new CompoundTag();
            tag.put("mppt", controller.snapshot());
            return tag;
        }
        if (be instanceof TransformerBlockEntity transformer) {
            CompoundTag tag = new CompoundTag();
            tag.put("xfmr", transformer.snapshot(GridManager.getIfPresent(level)));
            return tag;
        }
        if (be instanceof DistributionBoardBlockEntity board) {
            CompoundTag tag = new CompoundTag();
            tag.put("board", board.snapshot(GridManager.getIfPresent(level)));
            return tag;
        }
        if (be instanceof CableRouteBlockEntity route) {
            CableRouteBlock block = (CableRouteBlock) route.getBlockState().getBlock();
            GridManager grid = GridManager.getIfPresent(level);
            ListTag slots = new ListTag();
            for (int i = 0; i < block.kind().capacity; i++) {
                RouteCable cable = route.cableIn(i);
                if (cable.spec() == null) {
                    continue;
                }
                CompoundTag slot = new CompoundTag();
                slot.putByte("i", (byte) i);
                slot.putString("cable", cable.spec().id());
                Reading r = grid == null ? null
                        : grid.read(GridManager.NodeKey.slot(pos, i), Reading.Kind.ROUTE_SLOT);
                if (r != null) {
                    slot.put("r", r.toTag());
                }
                slots.add(slot);
            }
            CompoundTag tag = new CompoundTag();
            tag.put("slots", slots);
            tag.putByte("cap", (byte) block.kind().capacity);
            return tag;
        }
        Reading reading = at(level, pos);
        if (reading == null) {
            return null;
        }
        CompoundTag tag = new CompoundTag();
        tag.put("r", reading.toTag());
        if (be instanceof io.github.grumpydrago.kilovolt.blockentity.ElectricMachineBlockEntity machine) {
            tag.put("mach", machine.snapshot());
        }
        if (reading.kind() == Reading.Kind.CONNECTOR) {
            tag.putByte("wires", (byte) OverheadWires.get(level).at(pos).size());
        }
        return tag;
    }

    /** Lines for a {@link #snapshot}. */
    public static List<Component> lines(CompoundTag tag, boolean detailed) {
        List<Component> out = new ArrayList<>();
        if (tag.contains("dev")) {
            deviceLines(tag.getCompound("dev"), out);
            return out;
        }
        if (tag.contains("board")) {
            boardLines(tag.getCompound("board"), out);
            return out;
        }
        if (tag.contains("xfmr")) {
            transformerLines(tag.getCompound("xfmr"), out);
            return out;
        }
        if (tag.contains("batt")) {
            CompoundTag t = tag.getCompound("batt");
            out.add(chargeLine(t.getDouble("energy"), t.getDouble("cap")));
            double health = t.getDouble("health");
            out.add(Component.translatable("readout.kilovolt.battery.health", coloured(Units.percent(health),
                    health >= 0.9 ? ChatFormatting.GREEN : health >= 0.8 ? ChatFormatting.YELLOW : ChatFormatting.RED))
                    .withStyle(ChatFormatting.GRAY));
            return out;
        }
        if (tag.contains("inv")) {
            CompoundTag t = tag.getCompound("inv");
            out.add(Component.translatable("readout.kilovolt.inverter." + t.getString("mode"))
                    .withStyle(t.getString("mode").equals("off") ? ChatFormatting.GOLD : ChatFormatting.GREEN));
            double ac = t.getDouble("ac");
            if (Math.abs(ac) > 0.5) {
                String key = ac > 0 ? "out" : t.getString("mode").equals("forming") ? "surplus" : "in";
                out.add(Component.translatable("readout.kilovolt.inverter." + key, Units.watts(Math.abs(ac))));
            }
            if (t.getInt("modules") == 0) {
                out.add(Component.translatable("readout.kilovolt.inverter.no_battery").withStyle(ChatFormatting.RED));
            } else {
                out.add(chargeLine(t.getDouble("energy"), t.getDouble("cap")));
                out.add(Component.translatable("readout.kilovolt.inverter.modules", t.getInt("modules"))
                        .withStyle(ChatFormatting.GRAY));
                if (ac > 0.5) {
                    double hours = t.getDouble("energy") / ac;
                    out.add(Component.translatable("readout.kilovolt.battery.remaining", Units.seconds(hours * 3600))
                            .withStyle(ChatFormatting.GRAY));
                }
            }
            return out;
        }
        if (tag.contains("gen")) {
            generatorLines(tag.getCompound("gen"), out);
            return out;
        }
        if (tag.contains("mon")) {
            monitorLines(tag.getCompound("mon"), out);
            return out;
        }
        if (tag.contains("plant")) {
            plantLines(tag.getCompound("plant"), out);
            return out;
        }
        if (tag.contains("mppt")) {
            CompoundTag t = tag.getCompound("mppt");
            double charging = t.getDouble("charging");
            out.add(Component.translatable(charging > 1 ? "readout.kilovolt.mppt.charging" : "readout.kilovolt.mppt.idle",
                    Units.watts(charging)).withStyle(charging > 1 ? ChatFormatting.GREEN : ChatFormatting.GOLD));
            out.add(Component.translatable("readout.kilovolt.mppt.array", t.getInt("lit"), t.getInt("panels"),
                    Units.percent(t.getDouble("sun")), Units.watts(t.getDouble("pv"))).withStyle(ChatFormatting.GRAY));
            if (t.getInt("modules") == 0) {
                out.add(Component.translatable("readout.kilovolt.inverter.no_battery").withStyle(ChatFormatting.RED));
            } else {
                out.add(chargeLine(t.getDouble("energy"), t.getDouble("cap")));
            }
            return out;
        }
        if (tag.contains("ups")) {
            CompoundTag t = tag.getCompound("ups");
            String mode = t.getString("mode");
            out.add(Component.translatable("readout.kilovolt.ups." + mode).withStyle(mode.equals("online")
                    ? ChatFormatting.GREEN : mode.equals("battery") ? ChatFormatting.GOLD : ChatFormatting.RED));
            out.add(Component.translatable("readout.kilovolt.ups.load", Units.watts(t.getDouble("load"))));
            out.add(chargeLine(t.getDouble("energy"), t.getDouble("cap")));
            return out;
        }
        if (tag.contains("ats")) {
            CompoundTag t = tag.getCompound("ats");
            out.add(Component.translatable("readout.kilovolt.ats." + t.getString("source"))
                    .withStyle(t.getString("source").equals("main") ? ChatFormatting.GREEN : ChatFormatting.GOLD));
            out.add(Component.translatable("readout.kilovolt.ats.supplies",
                    supplyState(t.getBoolean("main")), supplyState(t.getBoolean("backup"))));
            return out;
        }
        if (tag.contains("slots", Tag.TAG_LIST)) {
            ListTag slots = tag.getList("slots", Tag.TAG_COMPOUND);
            out.add(Component.translatable("readout.kilovolt.route_used", slots.size(), tag.getByte("cap"))
                    .withStyle(ChatFormatting.GRAY));
            CompoundTag summary = null;
            for (int k = 0; k < slots.size(); k++) {
                CompoundTag slot = slots.getCompound(k);
                Component name = Component.translatable("block.kilovolt." + slot.getString("cable") + "_cable");
                int n = slot.getByte("i") + 1;
                if (!slot.contains("r") || !Reading.fromTag(slot.getCompound("r")).energised()) {
                    out.add(Component.translatable("readout.kilovolt.slot_dead", n, name)
                            .withStyle(ChatFormatting.DARK_GRAY));
                    continue;
                }
                Reading r = Reading.fromTag(slot.getCompound("r"));
                double f = r.loadFraction();
                out.add(Component.translatable("readout.kilovolt.slot", n, name,
                        coloured(Units.volts(r.volts()), voltageColour(r.voltsPerUnit())),
                        Units.amps(r.amps()), Units.amps(r.ratedAmps()),
                        coloured(Units.percent(f), loadColour(f))));
                if (r.stage() != ThermalStage.NORMAL) {
                    out.add(stageLine(r.stage()));
                }
                summary = slot.getCompound("r");
            }
            if (detailed && summary != null && slots.size() == 1) {
                out.add(gridLine(Reading.fromTag(summary)));
            }
            return out;
        }
        if (!tag.contains("r")) {
            return out;
        }
        out.addAll(lines(Reading.fromTag(tag.getCompound("r")), detailed));
        if (tag.contains("mach")) {
            CompoundTag m = tag.getCompound("mach");
            out.add(!m.contains("item") ? Component.translatable("message.kilovolt.machine.idle")
                    .withStyle(ChatFormatting.GRAY)
                    : m.getBoolean("full") ? Component.translatable("message.kilovolt.machine.output_full")
                    .withStyle(ChatFormatting.GOLD)
                    : Component.translatable("readout.kilovolt.machine.making",
                    Component.translatable(m.getString("item")), Units.percent(m.getDouble("progress"))));
            if (m.getBoolean("noPhase")) {
                out.add(Component.translatable("readout.kilovolt.machine.no_phase").withStyle(ChatFormatting.RED));
            }
            if (m.contains("needs3ph")) {
                out.add(Component.translatable(m.getBoolean("needs3phCircuit")
                        ? "message.kilovolt.machine.needs_three_phase_circuit" : "message.kilovolt.machine.needs_three_phase",
                        Units.watts(m.getDouble("needs3ph"))).withStyle(ChatFormatting.RED));
            }
        }
        if (tag.contains("wires")) {
            out.add(Component.translatable("readout.kilovolt.wires", tag.getByte("wires"),
                    OverheadLines.MAX_PER_CONNECTOR).withStyle(ChatFormatting.GRAY));
        }
        return out;
    }

    /**
     * @param detailed include the whole-grid summary line (multimeter)
     */
    public static List<Component> lines(Reading r, boolean detailed) {
        List<Component> out = new ArrayList<>();
        if (!r.onGrid()) {
            out.add(Component.translatable("readout.kilovolt.fe_received", Units.fe(r.fePerTick())));
            return out;
        }
        if (!r.energised()) {
            out.add(Component.translatable("readout.kilovolt.dead").withStyle(ChatFormatting.RED));
            return out;
        }

        double pu = r.voltsPerUnit();
        out.add(Component.translatable("readout.kilovolt.voltage",
                Units.volts(r.volts()), coloured(Units.percent(pu), voltageColour(pu))));
        VoltageClass insulation = VoltageClass.forVolts(r.nominalVolts());
        if (r.volts() > insulation.maxVolts() * 1.1) {
            out.add(overstressLine(insulation));
        }

        if (r.ratedAmps() > 0) {
            double f = r.loadFraction();
            out.add(Component.translatable("readout.kilovolt.current_rated",
                    Units.amps(r.amps()), Units.amps(r.ratedAmps()), coloured(Units.percent(f), loadColour(f))));
        } else if (r.amps() > 0.05) {
            out.add(Component.translatable("readout.kilovolt.current", Units.amps(r.amps())));
        }
        if (r.phaseAmps().length == 3 && Math.max(r.amps(), r.neutralAmps()) > 0.05) {
            double[] pa = r.phaseAmps();
            boolean neutralHot = r.ratedAmps() > 0 && r.neutralAmps() > r.ratedAmps();
            out.add(Component.translatable("readout.kilovolt.phases", Units.amps(pa[0]), Units.amps(pa[1]),
                    Units.amps(pa[2]), coloured(Units.amps(r.neutralAmps() < 0.05 ? 0 : r.neutralAmps()),
                            neutralHot ? ChatFormatting.RED : ChatFormatting.GRAY)).withStyle(ChatFormatting.GRAY));
        }
        if (r.stage() != ThermalStage.NORMAL) {
            out.add(stageLine(r.stage()));
        }
        if (!detailed && r.gridHz() > 0 && Math.abs(r.gridHz() - Units.NOMINAL_HZ) >= 0.1) {
            out.add(frequencyLine(r.gridHz()));
        }

        switch (r.kind()) {
            case GENERATOR -> {
                out.add(Component.translatable("readout.kilovolt.output", Units.watts(r.outputWatts())));
                if (Math.abs(r.vars()) > 1) {
                    out.add(reactiveLine(r.outputWatts(), r.vars()));
                }
            }
            case HEATER, FE_OUTLET, LAMP -> {
                double sat = r.demandWatts() > 0 ? r.servedWatts() / r.demandWatts() : 1;
                out.add(Component.translatable("readout.kilovolt.load",
                        Units.watts(r.servedWatts()), Units.watts(r.demandWatts()))
                        .withStyle(sat >= 0.99 ? ChatFormatting.RESET : ChatFormatting.GOLD));
                if (Math.abs(r.vars()) > 1) {
                    out.add(reactiveLine(r.servedWatts(), r.vars()));
                }
            }
            case CAPACITOR -> out.add(Component.translatable("readout.kilovolt.capacitor", Units.vars(-r.vars()))
                    .withStyle(r.vars() < -1 ? ChatFormatting.AQUA : ChatFormatting.GRAY));
            default -> { }
        }
        if (r.phase() >= 0) {
            out.add(Component.translatable("readout.kilovolt.phase",
                    io.github.grumpydrago.kilovolt.sim.Phase.byOrdinal(r.phase()).label()).withStyle(ChatFormatting.GRAY));
        }
        if (r.kind() == Reading.Kind.FE_OUTLET) {
            out.add(Component.translatable("readout.kilovolt.fe_delivered", Units.fe(r.fePerTick())));
        }
        if (r.gridReactiveLimited()) {
            out.add(Component.translatable("readout.kilovolt.reactive_limited").withStyle(ChatFormatting.GOLD));
        }
        if (detailed) {
            out.add(gridLine(r));
            if (Math.abs(r.gridVars()) > 1) {
                out.add(Component.translatable("readout.kilovolt.grid_pf",
                        String.format(java.util.Locale.ROOT, "%.2f",
                                Reading.powerFactor(r.gridGenerationWatts(), r.gridVars())),
                        Units.vars(r.gridVars())).withStyle(ChatFormatting.GRAY));
            }
            if (r.gridHz() > 0) {
                out.add(frequencyLine(r.gridHz()));
            }
        }
        return out;
    }

    /** System frequency: green within 0.2 Hz of nominal, yellow within 0.8 Hz, red beyond. */
    public static Component frequencyLine(double hz) {
        return Component.translatable("readout.kilovolt.frequency", coloured(Units.hertz(hz), frequencyColour(hz)));
    }

    public static ChatFormatting frequencyColour(double hz) {
        double dev = Math.abs(hz - Units.NOMINAL_HZ);
        return dev <= 0.2 ? ChatFormatting.GREEN : dev <= 0.8 ? ChatFormatting.YELLOW : ChatFormatting.RED;
    }

    private static void plantLines(CompoundTag t, List<Component> out) {
        if (!t.getBoolean("formed")) {
            out.add(Component.translatable("readout.kilovolt.plant.incomplete").withStyle(ChatFormatting.RED));
        } else {
            double outW = t.getDouble("out");
            if (outW < -1) {
                out.add(Component.translatable("readout.kilovolt.plant.absorbing", Units.watts(-outW),
                        Units.watts(t.getDouble("rated"))).withStyle(ChatFormatting.AQUA));
            } else {
                out.add(Component.translatable("readout.kilovolt.plant.output", Units.watts(outW),
                        Units.watts(t.getDouble("avail")), Units.watts(t.getDouble("rated")))
                        .withStyle(outW > 1 ? ChatFormatting.GREEN : ChatFormatting.GOLD));
            }
            if (t.contains("volts")) {
                out.add(t.getBoolean("live")
                        ? Component.translatable("readout.kilovolt.plant.terminal", Units.volts(t.getDouble("volts")))
                        .withStyle(ChatFormatting.GRAY)
                        : Component.translatable("readout.kilovolt.plant.dead").withStyle(ChatFormatting.GOLD));
                if (t.getDouble("hz") > 0) {
                    out.add(frequencyLine(t.getDouble("hz")));
                }
            }
        }
        ListTag lines = t.getList("lines", Tag.TAG_COMPOUND);
        for (int i = 0; i < lines.size(); i++) {
            CompoundTag l = lines.getCompound(i);
            ListTag args = l.getList("a", Tag.TAG_STRING);
            List<String> a = new ArrayList<>();
            for (int j = 0; j < args.size(); j++) {
                a.add(args.getString(j));
            }
            out.add(PlantControllerBlockEntity.Line.component(l.getString("k"), a).withStyle(ChatFormatting.GRAY));
        }
    }

    private static void generatorLines(CompoundTag t, List<Component> out) {
        double outW = t.getDouble("out");
        double avail = t.getDouble("avail");
        if (t.getBoolean("following") && !t.getBoolean("grid") && avail > 0) {
            out.add(Component.translatable("readout.kilovolt.gen.no_grid").withStyle(ChatFormatting.RED));
        } else {
            out.add(Component.translatable("readout.kilovolt.gen.output", Units.watts(outW), Units.watts(avail),
                    Units.watts(t.getDouble("rated"))).withStyle(outW > 1 ? ChatFormatting.GREEN : ChatFormatting.GOLD));
            if (t.getBoolean("following") && avail - outW > Math.max(10, 0.05 * avail) && outW > 0) {
                out.add(Component.translatable("readout.kilovolt.gen.curtailed").withStyle(ChatFormatting.GRAY));
            }
        }
        ListTag args = t.getList("ca", Tag.TAG_STRING);
        Object[] a = new Object[args.size()];
        for (int i = 0; i < a.length; i++) {
            a[i] = args.getString(i);
        }
        out.add(Component.translatable("readout.kilovolt.gen." + t.getString("ck"), a).withStyle(ChatFormatting.GRAY));
    }

    private static void monitorLines(CompoundTag t, List<Component> out) {
        if (!t.getBoolean("watching")) {
            out.add(Component.translatable("readout.kilovolt.monitor.unconnected").withStyle(ChatFormatting.GOLD));
        } else if (!t.getBoolean("live")) {
            out.add(Component.translatable("readout.kilovolt.monitor.blackout").withStyle(ChatFormatting.RED,
                    ChatFormatting.BOLD));
        } else {
            out.add(frequencyLine(t.getDouble("hz")));
            double cap = t.getDouble("cap");
            double gen = t.getDouble("gen");
            double load = cap > 0 ? gen / cap : 1;
            out.add(Component.translatable("readout.kilovolt.monitor.generation", Units.watts(gen), Units.watts(cap),
                    coloured(Units.percent(load), loadColour(load))));
            out.add(Component.translatable("readout.kilovolt.monitor.reserve", Units.watts(t.getDouble("reserve")))
                    .withStyle(t.getDouble("reserve") < 0.1 * cap ? ChatFormatting.GOLD : ChatFormatting.RESET));
            out.add(Component.translatable("readout.kilovolt.monitor.demand", Units.watts(t.getDouble("served")),
                    Units.watts(t.getDouble("demand")), Units.watts(t.getDouble("losses")), t.getInt("nodes"))
                    .withStyle(ChatFormatting.GRAY));
            if (Math.abs(t.getDouble("vars")) > 1) {
                out.add(Component.translatable("readout.kilovolt.grid_pf",
                        String.format(java.util.Locale.ROOT, "%.2f", Reading.powerFactor(gen, t.getDouble("vars"))),
                        Units.vars(t.getDouble("vars"))).withStyle(ChatFormatting.GRAY));
            }
            if (t.getBoolean("qlim")) {
                out.add(Component.translatable("readout.kilovolt.reactive_limited").withStyle(ChatFormatting.GOLD));
            }
            if (t.getBoolean("short")) {
                out.add(Component.translatable("readout.kilovolt.monitor.shortage").withStyle(ChatFormatting.RED));
            }
        }
        out.add(Component.translatable("readout.kilovolt.monitor.output",
                Component.translatable("readout.kilovolt.monitor.mode." + t.getString("mode")), t.getInt("signal"))
                .withStyle(ChatFormatting.DARK_GRAY));
    }

    private static void deviceLines(CompoundTag t, List<Component> out) {
        InlineDeviceBlock.Type type = InlineDeviceBlock.Type.values()[
                Math.floorMod(t.getByte("type"), InlineDeviceBlock.Type.values().length)];
        boolean closed = t.getBoolean("closed");
        if (t.getBoolean("shed")) {
            out.add(Component.translatable("readout.kilovolt.state.shed").withStyle(ChatFormatting.GOLD));
        } else if (t.getBoolean("blown")) {
            out.add(Component.translatable("readout.kilovolt.state.blown").withStyle(ChatFormatting.RED));
        } else if (t.getBoolean("tripped")) {
            out.add(Component.translatable("readout.kilovolt.state.tripped").withStyle(ChatFormatting.RED));
        } else {
            out.add(Component.translatable(closed ? "readout.kilovolt.state.on" : "readout.kilovolt.state.off")
                    .withStyle(closed ? ChatFormatting.GREEN : ChatFormatting.GOLD));
        }
        if (t.contains("spec")) {
            ProtectionSpec spec = ProtectionSpec.fromTag(t.getCompound("spec"), ProtectionSpec.DEFAULT_MCB);
            double f = t.getDouble("amps") / spec.amps();
            out.add(Component.translatable("readout.kilovolt.protected_current", Units.amps(t.getDouble("amps")),
                    poleLabel(spec, t), coloured(Units.percent(f), loadColour(f))));
            Component oversized = oversized(spec, t.getDouble("cableAmps"));
            if (oversized != null) {
                out.add(oversized);
            }
            double progress = t.getDouble("progress");
            if (progress > 0.01 && closed) {
                out.add(Component.translatable("readout.kilovolt.trip_progress", Units.percent(progress))
                        .withStyle(ChatFormatting.GOLD));
            }
        } else if (closed) {
            out.add(Component.translatable("readout.kilovolt.current", Units.amps(t.getDouble("amps"))));
        }
        if (t.contains("vin")) {
            Component vin = t.getBoolean("live") ? Component.literal(Units.volts(t.getDouble("vin")))
                    : Component.translatable("readout.kilovolt.no_supply");
            out.add(Component.translatable("readout.kilovolt.line_load", vin, Units.volts(t.getDouble("vout")))
                    .withStyle(ChatFormatting.GRAY));
            if (t.contains("vmax") && Math.max(t.getDouble("vin"), t.getDouble("vout")) > t.getDouble("vmax") * 1.1) {
                out.add(overstressLine(VoltageClass.forVolts(t.getDouble("vmax"))));
            }
        }
        if (t.getDouble("hz") > 0) {
            out.add(frequencyLine(t.getDouble("hz")));
        }
        if (t.contains("lock")) {
            out.add(Component.translatable("readout.kilovolt.lockout", t.getString("lock"))
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        }
        if (type == InlineDeviceBlock.Type.RCD) {
            out.add(Component.translatable("readout.kilovolt.rcd").withStyle(ChatFormatting.GRAY));
        }
        if (type == InlineDeviceBlock.Type.RECLOSER) {
            if (t.getBoolean("lockout")) {
                out.add(Component.translatable("readout.kilovolt.recloser.lockout").withStyle(ChatFormatting.RED));
            } else if (t.getDouble("reclose") >= 0) {
                out.add(Component.translatable("readout.kilovolt.recloser.reclosing",
                        Units.seconds(t.getDouble("reclose")), t.getInt("shot")).withStyle(ChatFormatting.GOLD));
            } else if (t.getInt("shot") > 0) {
                out.add(Component.translatable("readout.kilovolt.recloser.shots", t.getInt("shot"))
                        .withStyle(ChatFormatting.GRAY));
            }
        }
        if (type == InlineDeviceBlock.Type.FREQUENCY_RELAY) {
            out.add(Component.translatable("readout.kilovolt.relay", Units.hertz(t.getDouble("setpoint"))));
        }
        if (type == InlineDeviceBlock.Type.METER) {
            out.add(Component.translatable("readout.kilovolt.meter", Units.energy(t.getDouble("energy")),
                    Units.watts(t.getDouble("watts"))));
            if (t.getDouble("export") > 0) {
                out.add(Component.translatable("readout.kilovolt.meter_export", Units.energy(t.getDouble("export"))));
            }
        }
    }

    private static void boardLines(CompoundTag t, List<Component> out) {
        out.add(t.getBoolean("live")
                ? Component.translatable("readout.kilovolt.board_supply", Units.volts(t.getDouble("bus")))
                : Component.translatable("readout.kilovolt.board_supply_dead").withStyle(ChatFormatting.RED));
        ListTag ways = t.getList("ways", Tag.TAG_COMPOUND);
        for (int i = 0; i < ways.size(); i++) {
            CompoundTag w = ways.getCompound(i);
            WayState state = WayState.values()[Math.floorMod(w.getByte("state"), WayState.values().length)];
            if (state == WayState.EMPTY) {
                out.add(Component.translatable("readout.kilovolt.way_empty", i + 1).withStyle(ChatFormatting.DARK_GRAY));
                continue;
            }
            ProtectionSpec spec = ProtectionSpec.fromTag(w.getCompound("spec"), ProtectionSpec.DEFAULT_MCB);
            Component status = switch (state) {
                case ON -> {
                    double f = w.getDouble("amps") / spec.amps();
                    yield Component.translatable("readout.kilovolt.way_on", Units.amps(w.getDouble("amps")),
                            coloured(Units.percent(f), loadColour(f)));
                }
                case TRIPPED -> Component.translatable("readout.kilovolt.state.tripped").withStyle(ChatFormatting.RED);
                default -> Component.translatable("readout.kilovolt.state.off").withStyle(ChatFormatting.GOLD);
            };
            out.add(Component.translatable("readout.kilovolt.way", i + 1, poleLabel(spec, w), status));
            Component oversized = oversized(spec, w.getDouble("cableAmps"));
            if (oversized != null) {
                out.add(Component.literal("  ").append(oversized));
            }
        }
    }

    /** The device's rating, and for a single-pole breaker the phase it's on: "16 A B 1P L2". */
    private static String poleLabel(ProtectionSpec spec, CompoundTag t) {
        return spec.label() + (spec.singlePole() && t.contains("phase")
                ? " " + io.github.grumpydrago.kilovolt.sim.Phase.byOrdinal(t.getByte("phase")).label() : "");
    }

    /**
     * A warning when a protective device is rated above the conductor it feeds ({@code cableAmps}, 0 if
     * unknown): the conductor can overheat before the device trips.
     */
    public static @Nullable Component oversized(ProtectionSpec spec, double cableAmps) {
        if (cableAmps <= 0 || spec.amps() <= cableAmps * 1.0001) {
            return null;
        }
        return Component.translatable("readout.kilovolt.oversized", spec.label(), Units.amps(cableAmps))
                .withStyle(ChatFormatting.GOLD);
    }

    private static void transformerLines(CompoundTag t, List<Component> out) {
        out.add(Component.translatable("readout.kilovolt.transformer.rating", Units.voltAmps(t.getDouble("va")),
                Units.volts(t.getDouble("vpn")), Units.volts(t.getDouble("vsn")))
                .withStyle(ChatFormatting.GRAY));
        if (!t.getBoolean("live")) {
            out.add(Component.translatable("readout.kilovolt.dead").withStyle(ChatFormatting.RED));
        } else {
            double ppu = t.getDouble("vp") / t.getDouble("vpn");
            double spu = t.getDouble("vs") / t.getDouble("vsn");
            out.add(Component.translatable("readout.kilovolt.transformer.volts",
                    coloured(Units.volts(t.getDouble("vp")), voltageColour(ppu)),
                    coloured(Units.volts(t.getDouble("vs")), voltageColour(spu))));
            double f = t.getDouble("amps") / t.getDouble("rated");
            out.add(Component.translatable("readout.kilovolt.transformer.load",
                    Units.voltAmps(t.getDouble("amps") * t.getDouble("vs")), Units.amps(t.getDouble("amps")),
                    coloured(Units.percent(f), loadColour(f))));
            ThermalStage stage = ThermalStage.values()[Math.floorMod(t.getByte("stage"), ThermalStage.values().length)];
            if (stage != ThermalStage.NORMAL) {
                out.add(stageLine(stage));
            }
            VoltageClass primary = VoltageClass.forVolts(t.getDouble("vpn"));
            VoltageClass secondary = VoltageClass.forVolts(t.getDouble("vsn"));
            if (t.getDouble("vs") > secondary.maxVolts() * 1.1) {
                out.add(overstressLine(secondary));
            } else if (t.getDouble("vp") > primary.maxVolts() * 1.1) {
                out.add(overstressLine(primary));
            }
        }
        out.add(Component.translatable(t.getBoolean("auto") ? "readout.kilovolt.transformer.tap_auto"
                : "readout.kilovolt.transformer.tap", t.getString("tap")).withStyle(ChatFormatting.GRAY));
    }

    private static Component chargeLine(double energyWh, double capWh) {
        double soc = capWh > 0 ? energyWh / capWh : 0;
        return Component.translatable("readout.kilovolt.battery.charge", Units.energy(energyWh * 3600),
                Units.energy(capWh * 3600), coloured(Units.percent(soc),
                        soc >= 0.5 ? ChatFormatting.GREEN : soc >= 0.2 ? ChatFormatting.YELLOW : ChatFormatting.RED));
    }

    private static Component supplyState(boolean live) {
        return Component.translatable(live ? "readout.kilovolt.ats.live" : "readout.kilovolt.ats.dead")
                .withStyle(live ? ChatFormatting.GREEN : ChatFormatting.RED);
    }

    private static Component overstressLine(VoltageClass insulation) {
        return Component.translatable("readout.kilovolt.overstress", insulation.name())
                .withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
    }

    private static Component stageLine(ThermalStage stage) {
        return Component.translatable("readout.kilovolt.stage." + stage.name().toLowerCase(java.util.Locale.ROOT))
                .withStyle(stage == ThermalStage.WARM ? ChatFormatting.YELLOW : ChatFormatting.RED);
    }

    /** "Reactive: 7.5 kvar (PF 0.80)". */
    private static Component reactiveLine(double watts, double vars) {
        double pf = Reading.powerFactor(watts, vars);
        return Component.translatable("readout.kilovolt.reactive", Units.vars(vars),
                coloured(String.format(java.util.Locale.ROOT, "%.2f", pf),
                        pf >= 0.95 ? ChatFormatting.GREEN : pf >= 0.85 ? ChatFormatting.YELLOW : ChatFormatting.GOLD))
                .withStyle(ChatFormatting.GRAY);
    }

    private static Component gridLine(Reading r) {
        return Component.translatable("readout.kilovolt.grid", r.gridNodes(), Units.watts(r.gridDemandWatts()),
                Units.watts(r.gridGenerationWatts()), Units.watts(r.gridLossWatts())).withStyle(ChatFormatting.GRAY);
    }

    private static MutableComponent coloured(String text, ChatFormatting colour) {
        return Component.literal(text).withStyle(colour);
    }

    /** Green within 5 % of nominal, yellow within 10 %, red beyond. */
    static ChatFormatting voltageColour(double pu) {
        double dev = Math.abs(1 - pu);
        return dev <= 0.05 ? ChatFormatting.GREEN : dev <= 0.10 ? ChatFormatting.YELLOW : ChatFormatting.RED;
    }

    /** Green up to 80 % of rating, yellow up to 100 %, red when overloaded. */
    static ChatFormatting loadColour(double fraction) {
        return fraction <= 0.8 ? ChatFormatting.GREEN : fraction <= 1.0 ? ChatFormatting.YELLOW : ChatFormatting.RED;
    }
}
