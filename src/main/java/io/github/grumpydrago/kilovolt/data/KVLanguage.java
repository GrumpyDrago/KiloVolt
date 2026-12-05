package io.github.grumpydrago.kilovolt.data;

import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.registry.KVBlocks;
import io.github.grumpydrago.kilovolt.registry.KVItems;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.common.data.LanguageProvider;

final class KVLanguage extends LanguageProvider {
    KVLanguage(PackOutput output) {
        super(output, KiloVolt.MOD_ID, "en_us");
    }

    @Override
    protected void addTranslations() {
        add("itemGroup.kilovolt", "KiloVolt");

        add(KVBlocks.LIGHT_LV_CABLE.get(), "Light LV Cable");
        add(KVBlocks.STANDARD_LV_CABLE.get(), "Standard LV Cable");
        add(KVBlocks.HEAVY_LV_CABLE.get(), "Heavy LV Cable");
        add(KVBlocks.CREATIVE_GENERATOR.get(), "Creative Generator");
        add(KVBlocks.RESISTIVE_HEATER.get(), "Resistive Heater");
        add(KVBlocks.FE_OUTLET.get(), "FE Outlet");
        add(KVBlocks.FE_LOAD_BANK.get(), "FE Load Bank");
        add(KVItems.MULTIMETER.get(), "Multimeter");
        add(KVBlocks.CABLE_TRAY.get(), "Cable Tray");
        add(KVBlocks.CABLE_TRENCH.get(), "Cable Trench");
        add(KVBlocks.CATWALK.get(), "Catwalk");
        add(KVBlocks.CONDUIT.get(), "Conduit");
        add(KVBlocks.JUNCTION_BOX.get(), "Junction Box");
        add(KVBlocks.LV_WIRE_CONNECTOR.get(), "LV Wire Connector");
        add(KVBlocks.UTILITY_POLE.get(), "Utility Pole");
        add(KVItems.LV_AERIAL_CABLE.get(), "LV Aerial Cable");
        add(KVItems.PORCELAIN_INSULATOR.get(), "Porcelain Insulator");

        add("tooltip.kilovolt.aerial_cable", "Overhead line, %s A. Spans up to %s blocks; uses 1 per block");
        add("tooltip.kilovolt.aerial_cable.start", "Wire started at %s, %s, %s");

        add("message.kilovolt.junction_tap", "Junction box taps slot %s");
        add("message.kilovolt.route_added", "Cable laid in slot %s of %s");
        add("message.kilovolt.route_full", "No free slots here");
        add("message.kilovolt.route_contents",
                "%s of %s slots in use. Sneak-right-click with an empty hand to take a cable out");
        add("message.kilovolt.wire.start", "Wire started: right-click another connector to finish");
        add("message.kilovolt.wire.connected", "Wire strung (%s m)");
        add("message.kilovolt.wire.cancelled", "Wire cancelled");
        add("message.kilovolt.wire.not_enough", "You need %s m of aerial cable for that span");
        add("message.kilovolt.wire.ok", "OK");
        add("message.kilovolt.wire.same_point", "That's the same connector");
        add("message.kilovolt.wire.too_long", "Too far: spans can be at most 32 blocks");
        add("message.kilovolt.wire.connector_full", "That connector already has 4 wires");
        add("message.kilovolt.wire.already_connected", "Those connectors are already wired together");
        add("message.kilovolt.wire.not_a_connector", "The starting connector is gone");

        add("readout.kilovolt.route_used", "%s of %s slots in use");
        add("readout.kilovolt.slot", "Slot %s (%s): %s, %s of %s (%s)");
        add("readout.kilovolt.slot_dead", "Slot %s (%s): no power");
        add("readout.kilovolt.wires", "Wires: %s of %s");

        add("tooltip.kilovolt.cable.rating", "Max %s (≈%s at %s)");
        add("tooltip.kilovolt.cable.run", "Good for runs up to ~%s m");
        add("tooltip.kilovolt.cable.detail", "Equivalent to %s, %s mΩ/m");
        add("tooltip.kilovolt.hold_shift", "Hold Shift for details");

        add("message.kilovolt.heater_setting", "Heater set to %s");
        add("message.kilovolt.multimeter.nothing", "Nothing electrical here");

        add("readout.kilovolt.voltage", "Voltage: %s (%s)");
        add("readout.kilovolt.current_rated", "Current: %s of %s (%s)");
        add("readout.kilovolt.current", "Current: %s");
        add("readout.kilovolt.stage.warm", "Running hot");
        add("readout.kilovolt.stage.overloaded", "Overloaded: smoking!");
        add("readout.kilovolt.stage.critical", "Critical: about to burn!");
        add("readout.kilovolt.output", "Output: %s");
        add("readout.kilovolt.load", "Load: %s of %s requested");
        add("readout.kilovolt.fe_delivered", "Delivering: %s FE/t");
        add("readout.kilovolt.fe_received", "Receiving: %s FE/t");
        add("readout.kilovolt.dead", "No power: this grid has no generator");
        add("readout.kilovolt.grid", "Grid: %s nodes, %s demand, %s generated, %s lost");

        add("config.jade.plugin_kilovolt.electrical", "KiloVolt electrical readings");

        add("kilovolt.configuration.title", "KiloVolt Configs");
        add("kilovolt.configuration.section.kilovolt.server.toml", "KiloVolt Server Configs");
        add("kilovolt.configuration.section.kilovolt.server.toml.title", "KiloVolt Server Configs");
        add("kilovolt.configuration.fePerJoule", "FE per Joule");
        add("kilovolt.configuration.solverIntervalTicks", "Solver Interval (ticks)");
        add("kilovolt.configuration.threadedSolver", "Threaded Solver");
        add("kilovolt.configuration.realism", "Realism Preset");
    }
}
