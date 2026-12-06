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

        add(KVBlocks.CIRCUIT_BREAKER.get(), "Circuit Breaker");
        add(KVBlocks.FUSE.get(), "Fuse");
        add(KVBlocks.ISOLATOR_SWITCH.get(), "Isolator Switch");
        add(KVBlocks.CONTACTOR.get(), "Contactor");
        add(KVBlocks.ENERGY_METER.get(), "Energy Meter");
        add(KVBlocks.DISTRIBUTION_BOARD.get(), "Distribution Board");
        add(KVBlocks.LAMP.get(), "Lamp");
        add("item.kilovolt.protection.named", "%s (%s)");

        add("tooltip.kilovolt.protection.magnetic", "Trips instantly above %s");
        add("tooltip.kilovolt.protection.thermal", "At %s: trips in about %s");
        add("tooltip.kilovolt.protection.use_mcb",
                "Right-click air: change rating. Sneak: change curve (B/C/D). Fits distribution boards");
        add("tooltip.kilovolt.protection.use_fuse",
                "Right-click air: change rating. Right-click a blown fuse with this to replace it");

        add("message.kilovolt.device.on", "Switched on");
        add("message.kilovolt.device.off", "Switched off");
        add("message.kilovolt.fuse.blown", "Fuse blown: right-click it with a new fuse");
        add("message.kilovolt.fuse.intact", "Switch the fuse off before changing it");
        add("message.kilovolt.fuse.replaced", "Fuse replaced");
        add("message.kilovolt.contactor", "Contactor: closed while it gets a redstone signal");
        add("message.kilovolt.meter.reading", "Energy used: %s");
        add("message.kilovolt.meter.reset", "Meter reset");
        add("message.kilovolt.protection.set", "Set to %s");
        add("message.kilovolt.board.installed", "%s fitted in way %s");
        add("message.kilovolt.board.occupied", "Way %s already has a breaker");
        add("message.kilovolt.board.empty", "Way %s is empty: click it with a circuit breaker");
        add("message.kilovolt.board.help",
                "Click a way on the front to switch it; sneak-click to take the breaker out");

        add("readout.kilovolt.state.on", "On");
        add("readout.kilovolt.state.off", "Off");
        add("readout.kilovolt.state.tripped", "TRIPPED");
        add("readout.kilovolt.state.blown", "Fuse blown");
        add("readout.kilovolt.protected_current", "Current: %s on %s (%s)");
        add("readout.kilovolt.trip_progress", "Overloaded: %s of the way to tripping");
        add("readout.kilovolt.line_load", "Line %s, load %s");
        add("readout.kilovolt.no_supply", "no supply");
        add("readout.kilovolt.meter", "Energy: %s, power: %s");
        add("readout.kilovolt.board_supply", "Supply: %s");
        add("readout.kilovolt.board_supply_dead", "No supply");
        add("readout.kilovolt.way", "Way %s (%s): %s");
        add("readout.kilovolt.way_on", "On, %s (%s)");
        add("readout.kilovolt.way_empty", "Way %s: empty");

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
        add("message.kilovolt.wire.too_long", "Too far: spans can be at most %s blocks");
        add("message.kilovolt.wire.wrong_insulator", "That line needs %s insulators at both ends");
        add("message.kilovolt.wire.obstructed",
                "Clearance: the line must stay %s block(s) from anything solid (blocked at %s)");
        add("message.kilovolt.wire.too_low",
                "Clearance: the line must hang at least %s blocks above anything below it (at %s)");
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

        // ---- Phase 5 ----
        add(KVBlocks.MV_CABLE.get(), "MV Cable");
        add(KVBlocks.MV_INSULATOR.get(), "MV Pin Insulator");
        add(KVBlocks.HV_INSULATOR.get(), "HV Insulator String");
        add(KVItems.MV_OVERHEAD_LINE.get(), "MV Overhead Line");
        add(KVItems.HV_OVERHEAD_LINE.get(), "HV Overhead Line");
        add(KVBlocks.POLE_TRANSFORMER.get(), "Pole-Mount Transformer");
        add(KVBlocks.PAD_TRANSFORMER.get(), "Pad-Mount Transformer");
        add(KVBlocks.POWER_TRANSFORMER.get(), "Power Transformer");
        add(KVBlocks.MV_CIRCUIT_BREAKER.get(), "MV Circuit Breaker");
        add(KVBlocks.MV_DISCONNECTOR.get(), "MV Disconnector");
        add(KVBlocks.HV_CIRCUIT_BREAKER.get(), "HV Circuit Breaker");
        add(KVBlocks.HV_DISCONNECTOR.get(), "HV Disconnector");
        add(KVBlocks.LATTICE_MAST.get(), "Lattice Mast");
        add(KVBlocks.TOWER_CROSSARM.get(), "Tower Cross-Arm");

        add("tooltip.kilovolt.aerial_cable.class", "%s line: runs at %s, ≈%s");
        add("tooltip.kilovolt.aerial_cable.clearance",
                "Bare conductor: keep %s block(s) clear around it and %s blocks clear below");
        add("tooltip.kilovolt.protection.use_relay",
                "Right-click air: change relay setting. Sneak: change curve. Switchgear for substations");
        add("tooltip.kilovolt.transformer.rating", "%s, %s / %s");
        add("tooltip.kilovolt.transformer.faces", "High-voltage side: back and top. Low-voltage side: front");
        add("tooltip.kilovolt.transformer.taps_manual",
                "Off-circuit taps ±%s × %s: right-click (sneak: down) while de-energised");
        add("tooltip.kilovolt.transformer.taps_auto", "On-load tap changer ±%s × %s with automatic regulation");
        add("tooltip.kilovolt.tower", "Decorative: build towers to carry MV and HV lines");

        add("message.kilovolt.transformer.tap", "Tap %s: secondary %s at no load");
        add("message.kilovolt.transformer.live",
                "Off-circuit tap changer: isolate the transformer before changing taps");
        add("message.kilovolt.transformer.limit", "The tap changer is at its limit");
        add("message.kilovolt.transformer.auto", "Automatic tap changer: tap %s, holding %s");

        add("readout.kilovolt.transformer.rating", "%s, %s / %s");
        add("readout.kilovolt.transformer.volts", "Primary %s, secondary %s");
        add("readout.kilovolt.transformer.load", "Load: %s, %s (%s)");
        add("readout.kilovolt.transformer.tap", "Tap %s");
        add("readout.kilovolt.transformer.tap_auto", "Tap %s (automatic)");
        add("readout.kilovolt.overstress", "INSULATION OVERSTRESSED: %s-rated equipment!");

        // ---- Phase 6 ----
        add(KVBlocks.LEAD_ACID_BATTERY.get(), "Lead-Acid Battery");
        add(KVBlocks.NICKEL_IRON_BATTERY.get(), "Nickel-Iron Battery");
        add(KVBlocks.LFP_BATTERY.get(), "LiFePO₄ Battery");
        add(KVBlocks.HYBRID_INVERTER.get(), "Hybrid Inverter");
        add(KVBlocks.GRID_TIE_INVERTER.get(), "Grid-Tie Inverter");
        add(KVBlocks.UPS.get(), "UPS");
        add(KVBlocks.AUTOMATIC_TRANSFER_SWITCH.get(), "Automatic Transfer Switch");

        add("tooltip.kilovolt.battery.spec", "%s module, discharges up to %s, charges up to %s");
        add("tooltip.kilovolt.battery.life", "%s round-trip efficiency, ~%s cycles");
        add("tooltip.kilovolt.battery.charge", "Charge %s, health %s");
        add("tooltip.kilovolt.battery.use", "Stack batteries into a rack; an inverter's back connects to it");
        add("tooltip.kilovolt.inverter.rating", "%s, 48 V battery to 230 V");
        add("tooltip.kilovolt.inverter.hybrid",
                "Charges its batteries from the grid; takes over as the supply when the grid fails");
        add("tooltip.kilovolt.inverter.grid_tie",
                "Exports battery power into a live grid; charges instead with a redstone signal. "
                        + "Shuts down if the grid fails");
        add("tooltip.kilovolt.inverter.faces", "Batteries on the back, AC on the front");
        add("tooltip.kilovolt.ups", "Keeps up to 1 kW running for an hour from its own battery during outages");
        add("tooltip.kilovolt.ups.faces", "Supply in at the back, load out at the front");
        add("tooltip.kilovolt.ats",
                "Switches the load to the backup supply when the main fails, and back 5 s after it returns");
        add("tooltip.kilovolt.ats.faces", "Main supply: back. Backup: right-hand side. Load: front");

        add("message.kilovolt.inverter.status", "%s; %s battery module(s), %s charged");
        add("message.kilovolt.ups.status", "%s; battery %s");
        add("message.kilovolt.ats.status", "%s");

        add("readout.kilovolt.battery.charge", "Charge: %s of %s (%s)");
        add("readout.kilovolt.battery.health", "Health: %s");
        add("readout.kilovolt.battery.remaining", "About %s left at this load");
        add("readout.kilovolt.inverter.off", "Standby");
        add("readout.kilovolt.inverter.charging", "Grid up: charging");
        add("readout.kilovolt.inverter.forming", "Supplying the grid (no other supply)");
        add("readout.kilovolt.inverter.exporting", "Exporting to the grid");
        add("readout.kilovolt.inverter.out", "Output: %s");
        add("readout.kilovolt.inverter.in", "Charging at %s");
        add("readout.kilovolt.inverter.surplus", "Charging at %s from surplus generation");
        add("readout.kilovolt.inverter.no_battery", "No batteries behind it");
        add("readout.kilovolt.inverter.modules", "%s battery module(s)");
        add("readout.kilovolt.ups.online", "On line");
        add("readout.kilovolt.ups.battery", "ON BATTERY");
        add("readout.kilovolt.ups.off", "Battery flat: load off");
        add("readout.kilovolt.ups.load", "Load: %s");
        add("readout.kilovolt.ats.main", "On main supply");
        add("readout.kilovolt.ats.backup", "On BACKUP supply");
        add("readout.kilovolt.ats.none", "No supply");
        add("readout.kilovolt.ats.supplies", "Main: %s, backup: %s");
        add("readout.kilovolt.ats.live", "live");
        add("readout.kilovolt.ats.dead", "dead");

        // ---- Phase 7 ----
        add(KVBlocks.SOLAR_PANEL.get(), "Solar Panel");
        add(KVBlocks.SOLAR_INVERTER.get(), "Solar Inverter");
        add(KVBlocks.CHARGE_CONTROLLER.get(), "MPPT Charge Controller");
        add(KVBlocks.WIND_TURBINE.get(), "Small Wind Turbine");
        add(KVBlocks.MICRO_HYDRO_TURBINE.get(), "Micro-Hydro Turbine");
        add(KVBlocks.GEOTHERMAL_GENERATOR.get(), "Geothermal Generator");
        add(KVBlocks.BIOMASS_GENERATOR.get(), "Biomass Generator");

        add("tooltip.kilovolt.solar_panel.rating", "%s peak in full sun");
        add("tooltip.kilovolt.solar_panel.array",
                "Touching panels form an array; each needs open sky. Feed it to a solar inverter or charge controller");
        add("tooltip.kilovolt.generator.rating", "Rated %s");
        add("tooltip.kilovolt.generator.solar_inverter", "Panels on the back, 230 V AC out of the front");
        add("tooltip.kilovolt.generator.wind_turbine",
                "Mount it high and in the open: more wind with height and in storms, less near anything solid");
        add("tooltip.kilovolt.generator.micro_hydro",
                "Driven by the water column above it: about 157 W per metre of head, up to 16 m");
        add("tooltip.kilovolt.generator.geothermal", "800 W for each lava source block touching it");
        add("tooltip.kilovolt.generator.biomass",
                "Burns furnace fuel (insert by hand or hopper; sneak-use to take it out). Redstone stops it");
        add("tooltip.kilovolt.generator.following",
                "Grid-following: needs a live grid (or hybrid inverter) to sync to; stops if it fails");
        add("tooltip.kilovolt.generator.forming", "Grid-forming: can start and run an island by itself");
        add("tooltip.kilovolt.charge_controller.rating", "%s, %s efficient, charges batteries straight from panels");
        add("tooltip.kilovolt.charge_controller.faces", "Panels on the back, battery rack on the front");

        add("message.kilovolt.generator.status", "Output %s of %s available; %s");
        add("message.kilovolt.charge_controller.status", "Charging at %s; panels %s in sun at %s; %s battery module(s), %s charged");

        add("readout.kilovolt.gen.output", "Output: %s of %s available (rated %s)");
        add("readout.kilovolt.gen.curtailed", "Curtailed: not enough load");
        add("readout.kilovolt.gen.no_grid", "No grid to follow: shut down");
        add("readout.kilovolt.gen.starting", "Starting up");
        add("readout.kilovolt.gen.no_panels", "No solar panels behind it");
        add("readout.kilovolt.gen.solar", "Panels %s in sun, irradiance %s");
        add("readout.kilovolt.gen.night", "Night: panels %s, no sun");
        add("readout.kilovolt.gen.no_wind", "No wind here");
        add("readout.kilovolt.gen.wind", "Wind %s m/s (exposure %s)");
        add("readout.kilovolt.gen.calm", "Too calm: %s m/s (exposure %s)");
        add("readout.kilovolt.gen.storm", "Cut out for storm: %s m/s (exposure %s)");
        add("readout.kilovolt.gen.no_head", "No water above it");
        add("readout.kilovolt.gen.hydro", "Head: %s m of water");
        add("readout.kilovolt.gen.no_lava", "No lava source touching it");
        add("readout.kilovolt.gen.geothermal", "%s lava source(s)");
        add("readout.kilovolt.gen.no_fuel", "Out of fuel");
        add("readout.kilovolt.gen.stopped", "Stopped by redstone");
        add("readout.kilovolt.gen.fuel", "Fuel: %s in stock, about %s at this load");
        add("readout.kilovolt.mppt.charging", "Charging batteries at %s");
        add("readout.kilovolt.mppt.idle", "Idle");
        add("readout.kilovolt.mppt.array", "Panels %s/%s in sun, irradiance %s (%s)");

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
