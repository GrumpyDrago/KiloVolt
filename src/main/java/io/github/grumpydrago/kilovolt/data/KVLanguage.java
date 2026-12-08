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
        lighting();
        drillingRig();
        poleGear();

        add(KVBlocks.LIGHT_LV_CABLE.get(), "Light LV Cable");
        add(KVBlocks.STANDARD_LV_CABLE.get(), "Standard LV Cable");
        add(KVBlocks.LIGHT_LV_TWIN_CABLE.get(), "Light LV Twin Cable");
        add(KVBlocks.STANDARD_LV_TWIN_CABLE.get(), "Standard LV Twin Cable");
        add("tooltip.kilovolt.cable.two_core",
                "Two-core: one phase and the neutral. A run carries one phase; three-phase machines won't run on it");
        add(KVBlocks.HEAVY_LV_CABLE.get(), "Heavy LV Cable");
        add(KVBlocks.CREATIVE_GENERATOR.get(), "Creative Generator");
        add(KVBlocks.RESISTIVE_HEATER.get(), "Resistive Heater");
        add(KVBlocks.FE_OUTLET.get(), "FE Outlet");
        add(KVBlocks.FE_LOAD_BANK.get(), "FE Load Bank");
        add(KVItems.MULTIMETER.get(), "Multimeter");
        add(KVItems.WIRE_CUTTERS.get(), "Wire Cutters");
        add("gui.kilovolt.machine.power", "Power: %s / %s");
        add("gui.kilovolt.machine.status.idle", "Idle: load a recipe");
        add("gui.kilovolt.machine.status.working", "Working");
        add("gui.kilovolt.machine.status.no_power", "Waiting for power");
        add("gui.kilovolt.machine.status.output_full", "Output full");
        add("gui.kilovolt.board.way", "Way %s: %s");
        add("gui.kilovolt.board.way_empty", "Way %s: no breaker");
        add("gui.kilovolt.board.on", "%s (%s)");
        add("gui.kilovolt.board.switch_on", "On");
        add("gui.kilovolt.board.switch_off", "Off");
        add("gui.kilovolt.board.reset", "Reset");
        add("readout.kilovolt.oversized", "⚠ %s is larger than the %s cable it feeds: the cable can overheat before it trips");
        add("message.kilovolt.board.way_warning", "Way %s: %s");
        add("hud.kilovolt.wire.aim", "Aim at a connector to finish the wire");
        add("hud.kilovolt.wire.ok", "%s m: uses %s cable");
        add("hud.kilovolt.cutters.target", "Cut: %s (%s back)");
        add("tooltip.kilovolt.wire_cutters", "Right-click an overhead wire to take that span down and get its cable back. "
                + "Sneak-right-click a device to turn it");
        add("message.kilovolt.cutters.nothing", "Aim at an overhead wire to cut it");
        add("message.kilovolt.cutters.cut", "Cut the span: %s × %s back");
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
        add("message.kilovolt.meter.reading_export", "Energy used: %s, exported: %s");
        add("message.kilovolt.protection.set", "Set to %s");
        add("message.kilovolt.board.installed", "%s fitted in way %s");
        add("message.kilovolt.board.occupied", "Way %s already has a breaker");
        add("message.kilovolt.board.empty", "Way %s is empty: click it with a circuit breaker");
        add("message.kilovolt.board.help",
                "Click a way on the front to switch it; sneak-click to take the breaker out; click elsewhere for the panel");

        add("readout.kilovolt.state.on", "On");
        add("readout.kilovolt.state.off", "Off");
        add("readout.kilovolt.state.tripped", "TRIPPED");
        add("readout.kilovolt.state.blown", "Fuse blown");
        add("readout.kilovolt.protected_current", "Current: %s on %s (%s)");
        add("readout.kilovolt.trip_progress", "Overloaded: %s of the way to tripping");
        add("readout.kilovolt.line_load", "Line %s, load %s");
        add("readout.kilovolt.no_supply", "no supply");
        add("readout.kilovolt.meter", "Energy in: %s, power: %s (negative = exporting)");
        add("readout.kilovolt.meter_export", "Energy out: %s");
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
        add("message.kilovolt.route_removed", "Cable taken out of slot %s");
        add("message.kilovolt.route_contents",
                "%s of %s slots in use. Sneak-right-click with an empty hand to take a cable out");
        add("message.kilovolt.wire.start", "Wire started: right-click another connector to finish");
        add("message.kilovolt.wire.connected", "Wire strung (%s m)");
        add("message.kilovolt.wire.cancelled", "Wire cancelled");
        add("message.kilovolt.wire.restarted", "The first end was in another dimension: wire started here instead");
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
        add("readout.kilovolt.phases", "L1 %s · L2 %s · L3 %s · N %s");
        add("readout.kilovolt.phase", "Phase: %s");
        add("readout.kilovolt.reactive", "Reactive: %s (power factor %s)");
        add("readout.kilovolt.capacitor", "Supplying %s reactive");
        add("readout.kilovolt.grid_pf", "Grid power factor %s (generators supplying %s)");
        add("readout.kilovolt.reactive_limited", "Generators out of reactive power: voltage sagging. Add capacitor banks");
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
        add(KVBlocks.FREQUENCY_RELAY.get(), "Under-Frequency Relay");
        add(KVBlocks.MV_FREQUENCY_RELAY.get(), "MV Under-Frequency Relay");
        add(KVBlocks.GRID_MONITOR.get(), "Grid Monitor");
        add(KVBlocks.RCD.get(), "RCD (30 mA)");
        add(KVBlocks.SURGE_ARRESTER.get(), "Surge Arrester");
        add(KVItems.PADLOCK.get(), "Lockout Padlock");
        add(KVItems.CLASS_0_GLOVES.get(), "Insulating Gloves (Class 0)");
        add(KVItems.CLASS_2_GLOVES.get(), "Insulating Gloves (Class 2)");
        add(KVItems.ARC_FLASH_HOOD.get(), "Arc Flash Hood");
        add(KVItems.ARC_FLASH_JACKET.get(), "Arc-Rated Jacket");
        add(KVItems.ARC_FLASH_TROUSERS.get(), "Arc-Rated Trousers");
        add(KVItems.ARC_FLASH_BOOTS.get(), "Arc-Rated Boots");
        add("readout.kilovolt.lockout", "LOCKED OUT by %s");
        add("readout.kilovolt.rcd", "Trips on 30 mA earth leakage");
        add("message.kilovolt.lockout.locked", "Locked out by %s");
        add("message.kilovolt.lockout.not_yours", "Locked out by %s: only they can remove the lock");
        add("message.kilovolt.lockout.open_first", "Switch it off before locking it out");
        add("message.kilovolt.lockout.not_lockable", "Nowhere to put a padlock on this");
        add("message.kilovolt.lockout.on", "Locked out");
        add("message.kilovolt.lockout.off", "Lock removed");
        add("message.kilovolt.hazard.live", "LIVE: %s");
        add("message.kilovolt.hazard.on_load", "Opened on load: the disconnector drew an arc!");
        add("message.kilovolt.hazard.out_of_phase", "Closed out of phase: flashover!");
        add("death.attack.kilovolt.electrocution", "%1$s was electrocuted");
        add("death.attack.kilovolt.electrocution.player", "%1$s was electrocuted whilst fighting %2$s");
        add("death.attack.kilovolt.arc_flash", "%1$s was caught in an arc flash");
        add("death.attack.kilovolt.arc_flash.player", "%1$s was caught in an arc flash whilst fighting %2$s");
        add("tooltip.kilovolt.gloves.rating", "Class %s: protects up to %s");
        add("tooltip.kilovolt.gloves.use", "Hold in either hand when touching live gear");
        add("tooltip.kilovolt.arc_rated", "Arc rating %s cal/cm²");
        add("tooltip.kilovolt.arc_rated.set", "Full set: 8 cal/cm² (PPE category 2)");
        add("tooltip.kilovolt.padlock.0", "Use on an open breaker, isolator or RCD to lock it open");
        add("tooltip.kilovolt.padlock.1", "Only you can take it off: sneak-right-click the device");
        add("tooltip.kilovolt.surge_arrester", "Place against a line's insulator or a transformer: clamps lightning surges");
        add("readout.kilovolt.frequency", "Frequency: %s");
        add("readout.kilovolt.state.shed", "SHED (under-frequency), waiting to restore");
        add("readout.kilovolt.relay", "Sheds below %s");
        add("message.kilovolt.relay.setting", "Sheds below %s, restores after %s at 49.8 Hz or more");
        add("message.kilovolt.device.sync_fail", "Sync check: %s vs %s, voltage %s apart. Out of step, will not close");
        add("message.kilovolt.monitor.mode", "Comparator output: %s");
        add("readout.kilovolt.monitor.mode.frequency", "frequency (48–52 Hz)");
        add("readout.kilovolt.monitor.mode.load", "loading");
        add("readout.kilovolt.monitor.mode.reserve", "spare capacity");
        add("readout.kilovolt.monitor.mode.alarm", "alarm");
        add("readout.kilovolt.monitor.unconnected", "Not touching anything on the grid");
        add("readout.kilovolt.monitor.blackout", "BLACKOUT");
        add("readout.kilovolt.monitor.generation", "Generating %s of %s available (%s)");
        add("readout.kilovolt.monitor.reserve", "Reserve %s");
        add("readout.kilovolt.monitor.demand", "Serving %s of %s demand, %s losses, %s nodes");
        add("readout.kilovolt.monitor.shortage", "SHORT OF SUPPLY: loads shed");
        add("readout.kilovolt.monitor.output", "Comparator: %s = %s");
        add("tooltip.kilovolt.grid_monitor.0", "Watches the grid of the block it touches; right-click for a summary");
        add("tooltip.kilovolt.grid_monitor.1", "Comparator: frequency, loading, reserve or alarm (sneak-click)");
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
        add(KVBlocks.DIESEL_GENERATOR.get(), "Diesel Generator");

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
        add("tooltip.kilovolt.generator.diesel",
                "Burns liquid fuel from any mod (diesel, biodiesel, gasoline, ethanol...); 10 B tank, keeps its fuel");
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
        add("readout.kilovolt.gen.liquid_fuel", "Fuel: %s B in the tank, about %s at this load");
        add("message.kilovolt.diesel.not_fuel", "That isn't an engine fuel");
        add("readout.kilovolt.mppt.charging", "Charging batteries at %s");
        add("readout.kilovolt.mppt.idle", "Idle");
        add("readout.kilovolt.mppt.array", "Panels %s/%s in sun, irradiance %s (%s)");

        // ---- Phase 8 ----
        add(KVBlocks.BOILER_CASING.get(), "Boiler Casing");
        add(KVBlocks.TURBINE_CASING.get(), "Turbine Casing");
        add(KVBlocks.HYDRO_CASING.get(), "Hydro Turbine Casing");
        add(KVBlocks.PENSTOCK_INTAKE.get(), "Penstock Intake");
        add(KVBlocks.FIREBOX_HATCH.get(), "Firebox Hatch");
        add(KVBlocks.WATER_INTAKE.get(), "Feed-Water Intake");
        add(KVBlocks.GENERATOR_TERMINAL.get(), "Generator Terminal (11 kV)");
        add(KVBlocks.WIND_TOWER.get(), "Wind Tower Section");
        add(KVBlocks.BESS_RACK.get(), "BESS Battery Rack");
        add(KVBlocks.STEAM_PLANT_CONTROLLER.get(), "Steam Power Plant Controller");
        add(KVBlocks.HYDRO_PLANT_CONTROLLER.get(), "Hydro Power Plant Controller");
        add(KVBlocks.PUMPED_STORAGE_CONTROLLER.get(), "Pumped Storage Controller");
        add(KVBlocks.WIND_NACELLE.get(), "Wind Turbine Nacelle (2 MW)");
        add(KVBlocks.BESS_CONTROLLER.get(), "BESS Power Conversion System");

        add("tooltip.kilovolt.firebox_hatch",
                "Steam plant fuel: any furnace fuel, or liquid fuel (oil, diesel, creosote...) by bucket or pipe");
        add("tooltip.kilovolt.water_intake",
                "Steam plant feed water: fill by pipe or bucket, or place it touching water source blocks");
        add("tooltip.kilovolt.generator_terminal", "A power station's 11 kV output: connect MV cable here");
        add("tooltip.kilovolt.steam_plant_controller.0", "1 MW coal / biomass / oil steam station, 11 kV, grid-forming");
        add("tooltip.kilovolt.steam_plant_controller.1",
                "3×3×3 boiler (firebox hatch bottom front, water intake bottom left of the third row) "
                        + "behind the controller, then a 3×3×2 turbine hall with the generator terminal at the back");
        add("tooltip.kilovolt.steam_plant_controller.2",
                "Takes about a minute to raise steam; ~35 % efficient; redstone banks the fires");
        add("tooltip.kilovolt.hydro_plant_controller.0", "Up to 1 MW hydro station, 11 kV, grid-forming");
        add("tooltip.kilovolt.hydro_plant_controller.1",
                "3×3×3 hydro casing; penstock intake top centre, generator terminal at the back");
        add("tooltip.kilovolt.hydro_plant_controller.2",
                "Head = water column above the intake (≤ 64 m); full flow from a 1000-block reservoir");
        add("tooltip.kilovolt.pumped_storage_controller.0", "Pumped-storage hydro: the same structure as a hydro plant");
        add("tooltip.kilovolt.pumped_storage_controller.1",
                "The water above it is the upper basin, starting empty. It pumps from surplus or on a redstone signal");
        add("tooltip.kilovolt.pumped_storage_controller.2", "Generates whatever it has pumped up; ~81 % round trip");
        add("tooltip.kilovolt.wind_nacelle.0", "2 MW wind turbine at 11 m/s, grid-following; rotor 10 blocks across");
        add("tooltip.kilovolt.wind_nacelle.1",
                "On top of at least 8 wind tower sections standing on a generator terminal");
        add("tooltip.kilovolt.wind_nacelle.2", "Keep the rotor disc (5 blocks around the hub) clear");
        add("tooltip.kilovolt.bess_controller.0", "2 MW battery storage, 40 kWh per rack, 11 kV");
        add("tooltip.kilovolt.bess_controller.1", "Battery racks behind it; AC out of the face you placed it from");
        add("tooltip.kilovolt.bess_controller.2",
                "Charges from the grid; redstone: exports. Forms the grid alone when nothing else does");

        add("readout.kilovolt.plant.checking", "Checking structure...");
        add("readout.kilovolt.plant.tripped", "TRIPPED on frequency: right-click to reset");
        add("readout.kilovolt.plant.reset", "Protection reset");
        add("readout.kilovolt.plant.no_station_supply", "No station supply: auxiliaries need a live terminal to fire"
                + " (black start from hydro, a battery or a gen set)");
        add("readout.kilovolt.plant.incomplete", "Structure incomplete");
        add("readout.kilovolt.plant.missing", "Needs %s at %s");
        add("readout.kilovolt.plant.output", "Output %s of %s available (rated %s)");
        add("readout.kilovolt.plant.terminal", "Terminal %s");
        add("readout.kilovolt.plant.absorbing", "Taking in %s (rated %s)");
        add("readout.kilovolt.plant.dead", "Terminal dead (nothing to synchronise to)");
        add("readout.kilovolt.plant.pressure", "Steam pressure %s");
        add("readout.kilovolt.plant.banked", "Fires banked by redstone");
        add("readout.kilovolt.plant.no_water", "NO FEED WATER");
        add("readout.kilovolt.plant.no_fuel", "Out of fuel");
        add("readout.kilovolt.plant.fuel_time", "Fuel for about %s");
        add("readout.kilovolt.plant.no_head", "No water above the penstock intake");
        add("readout.kilovolt.plant.hydro", "Head %s m, reservoir %s m³");
        add("readout.kilovolt.plant.small_reservoir", "Small reservoir: %s of full flow");
        add("readout.kilovolt.plant.reservoir", "Upper basin %s full (%s)");
        add("readout.kilovolt.plant.pumping", "Pumping at %s");
        add("readout.kilovolt.plant.pumping_surplus", "Pumping surplus at %s");
        add("readout.kilovolt.plant.generating", "Generating %s");
        add("readout.kilovolt.plant.tower_short", "Tower too short: %s sections, needs %s");
        add("readout.kilovolt.plant.wind", "Wind %s m/s (exposure %s)");
        add("readout.kilovolt.plant.calm", "Too calm: %s m/s (exposure %s)");
        add("readout.kilovolt.plant.storm", "Feathered for storm: %s m/s (exposure %s)");
        add("readout.kilovolt.plant.tower", "Hub %s m above the terminal");
        add("readout.kilovolt.plant.no_racks", "No battery racks behind it");
        add("readout.kilovolt.plant.bess_off", "Standby");
        add("readout.kilovolt.plant.bess_charging", "Grid up: charging");
        add("readout.kilovolt.plant.bess_forming", "Supplying the grid (no other supply)");
        add("readout.kilovolt.plant.bess_exporting", "Exporting to the grid");
        add("readout.kilovolt.plant.bess_charge", "Charge %s of %s (%s), %s rack(s)");

        add("config.jade.plugin_kilovolt.electrical", "KiloVolt electrical readings");

        // Recipe viewers (JEI / EMI) and the guide book
        add("category.kilovolt.power_station", "Power Station");
        add("category.kilovolt.conductors", "Cables & Lines");
        add("emi.category.kilovolt.power_station", "Power Station");
        add("emi.category.kilovolt.conductors", "Cables & Lines");
        add("info.kilovolt.structure.size", "%s × %s × %s (w × h × d) · %s");
        add("info.kilovolt.conductor.class", "%s, %s");
        add("info.kilovolt.conductor.rating", "%s · ≈%s");
        add("info.kilovolt.conductor.run", "Runs ~%s m at 5 %% drop");
        add("info.kilovolt.conductor.span", "Spans up to %s blocks");
        add("info.kilovolt.conductor.size", "%s, %s mΩ/m");
        KVGuideBook.addTranslations(this::add);

        // Phase 12: ores, materials, machines and advancements
        add(KVBlocks.BAUXITE_ORE.get(), "Bauxite Ore");
        add(KVBlocks.DEEPSLATE_BAUXITE_ORE.get(), "Deepslate Bauxite Ore");
        add(KVBlocks.GALENA_ORE.get(), "Galena Ore");
        add(KVBlocks.DEEPSLATE_GALENA_ORE.get(), "Deepslate Galena Ore");
        add(KVBlocks.NICKEL_ORE.get(), "Nickel Ore");
        add(KVBlocks.DEEPSLATE_NICKEL_ORE.get(), "Deepslate Nickel Ore");
        add(KVBlocks.SPODUMENE_ORE.get(), "Spodumene Ore");
        add(KVBlocks.DEEPSLATE_SPODUMENE_ORE.get(), "Deepslate Spodumene Ore");
        add(KVBlocks.ALUMINIUM_BLOCK.get(), "Block of Aluminium");
        add(KVBlocks.LEAD_BLOCK.get(), "Block of Lead");
        add(KVBlocks.NICKEL_BLOCK.get(), "Block of Nickel");
        add(KVBlocks.STEEL_BLOCK.get(), "Block of Steel");
        add(KVBlocks.ARC_FURNACE.get(), "Electric Arc Furnace");
        add(KVBlocks.ELECTROLYTIC_CELL.get(), "Electrolytic Cell");
        add(KVItems.BAUXITE.get(), "Bauxite");
        add(KVItems.RAW_LEAD.get(), "Raw Lead");
        add(KVItems.RAW_NICKEL.get(), "Raw Nickel");
        add(KVItems.SPODUMENE.get(), "Spodumene");
        add(KVItems.ALUMINA.get(), "Alumina");
        add(KVItems.ALUMINIUM_INGOT.get(), "Aluminium Ingot");
        add(KVItems.LEAD_INGOT.get(), "Lead Ingot");
        add(KVItems.NICKEL_INGOT.get(), "Nickel Ingot");
        add(KVItems.STEEL_INGOT.get(), "Steel Ingot");
        add(KVItems.LITHIUM_CARBONATE.get(), "Lithium Carbonate");
        add(KVItems.SILICON.get(), "Silicon");
        add(KVItems.ELECTRICAL_STEEL.get(), "Electrical Steel");
        add(KVItems.COPPER_COIL.get(), "Copper Coil");
        add(KVItems.CIRCUIT_BOARD.get(), "Circuit Board");
        add("tooltip.kilovolt.arc_furnace.0", "Silicon, steel, electrical steel and calcium carbide");
        add("tooltip.kilovolt.electrolytic_cell.0", "Aluminium from alumina; copper and nickel by electrowinning");
        add("tooltip.kilovolt.machine.supply_standard", "Draws %s at 230 V: standard cable will do");
        add("tooltip.kilovolt.machine.supply_heavy", "Draws %s at 230 V: needs heavy cable");
        add("tooltip.kilovolt.machine.supply_mv", "Draws %s at 11 kV: feed it with MV cable");
        add("gui.kilovolt.machine.status.needs_fluid", "Needs fluid");
        add("gui.kilovolt.machine.tank", "%s / %s mB");
        add("gui.kilovolt.machine.tank_empty", "Empty");
        add("gui.kilovolt.machine.chance", "%s %% chance");
        add("message.kilovolt.machine.needs_fluid", "Needs %s mB of %s");

        // Processing machines
        String[][] machines = {
                {"jaw_crusher", "Jaw Crusher", "crushing", "Crushing", "Ore to crushed ore (half again), rock salt, latex"},
                {"induction_furnace", "Induction Furnace", "induction_smelting", "Induction Smelting",
                        "Smelts anything a furnace does, plus vulcanising rubber and burning lime"},
                {"wire_drawing_machine", "Wire Drawing Machine", "wire_drawing", "Wire Drawing",
                        "Copper and aluminium ingots to wire"},
                {"flotation_cell", "Froth Flotation Cell", "flotation", "Froth Flotation",
                        "Crushed ore in water to concentrate, with byproducts"},
                {"rolling_mill", "Rolling Mill", "rolling", "Rolling", "Ingots to sheet; electrical steel to laminations"},
                {"coil_winder", "Coil Winder", "coil_winding", "Coil Winding", "Copper wire round laminations: coils"},
                {"cable_extruder", "Cable Extruder", "cable_extrusion", "Cable Extrusion",
                        "Wire sheathed in rubber or PVC: LV and MV cable"},
                {"hydrogen_electrolyser", "Hydrogen Electrolyser", "water_electrolysis", "Water Electrolysis",
                        "Water to hydrogen fuel (pushed into the next tank or pipe)"},
                {"chlor_alkali_cell", "Chlor-Alkali Cell", "chlor_alkali", "Chlor-Alkali",
                        "Salt and water to caustic soda and chlorine"},
                {"polymer_reactor", "Polymer Reactor", "polymerisation", "Polymerisation",
                        "Calcium carbide and chlorine to PVC"},
                {"crystal_puller", "Crystal Puller", "crystal_growing", "Crystal Growing",
                        "Grows single-crystal silicon boules"},
                {"wafer_saw", "Wafer Saw", "wafer_sawing", "Wafer Sawing", "Slices boules into wafers"},
                {"pcb_etcher", "PCB Etcher", "pcb_etching", "PCB Etching",
                        "Circuit boards, advanced circuits and solar cells"},
                {"battery_assembler", "Battery Assembler", "battery_assembly", "Battery Assembly",
                        "Cells, battery modules and BESS racks"},
        };
        for (String[] m : machines) {
            add("block.kilovolt." + m[0], m[1]);
            add("tooltip.kilovolt." + m[0] + ".0", m[4]);
            add("category.kilovolt." + m[2], m[3]);
            add("emi.category.kilovolt." + m[2], m[3]);
        }
        add(KVBlocks.ELECTRIC_PUMP.get(), "Electric Pump");
        add("tooltip.kilovolt.electric_pump.0", "Set on a water source: pumps 100 mB a tick into the tank or pipe beside it");
        add("message.kilovolt.pump.no_water", "No water source block underneath");
        add("message.kilovolt.pump.stopped", "Stopped by redstone");
        add("message.kilovolt.pump.running", "Drawing %s of %s · tank %s / %s mB");
        add(KVBlocks.ROCK_SALT_ORE.get(), "Rock Salt Ore");

        add(KVItems.CRUSHED_IRON_ORE.get(), "Crushed Iron Ore");
        add(KVItems.CRUSHED_COPPER_ORE.get(), "Crushed Copper Ore");
        add(KVItems.CRUSHED_GOLD_ORE.get(), "Crushed Gold Ore");
        add(KVItems.CRUSHED_LEAD_ORE.get(), "Crushed Galena");
        add(KVItems.CRUSHED_NICKEL_ORE.get(), "Crushed Nickel Ore");
        add(KVItems.IRON_CONCENTRATE.get(), "Iron Concentrate");
        add(KVItems.COPPER_CONCENTRATE.get(), "Copper Concentrate");
        add(KVItems.GOLD_CONCENTRATE.get(), "Gold Concentrate");
        add(KVItems.LEAD_CONCENTRATE.get(), "Lead Concentrate");
        add(KVItems.NICKEL_CONCENTRATE.get(), "Nickel Concentrate");
        add(KVItems.SULFUR.get(), "Sulfur");
        add(KVItems.SALT.get(), "Salt");
        add(KVItems.QUICKLIME.get(), "Quicklime");
        add(KVItems.CALCIUM_CARBIDE.get(), "Calcium Carbide");
        add(KVItems.CAUSTIC_SODA.get(), "Caustic Soda");
        add(KVItems.LATEX.get(), "Latex");
        add(KVItems.RUBBER.get(), "Rubber");
        add(KVItems.PVC.get(), "PVC");
        add(KVItems.COPPER_WIRE.get(), "Copper Wire");
        add(KVItems.ALUMINIUM_WIRE.get(), "Aluminium Wire");
        add(KVItems.STEEL_SHEET.get(), "Steel Sheet");
        add(KVItems.COPPER_SHEET.get(), "Copper Sheet");
        add(KVItems.ALUMINIUM_SHEET.get(), "Aluminium Sheet");
        add(KVItems.LEAD_SHEET.get(), "Lead Sheet");
        add(KVItems.LAMINATION.get(), "Electrical Steel Lamination");
        add(KVItems.TRANSFORMER_CORE.get(), "Transformer Core");
        add(KVItems.SILICON_BOULE.get(), "Silicon Boule");
        add(KVItems.SILICON_WAFER.get(), "Silicon Wafer");
        add(KVItems.SOLAR_CELL.get(), "Solar Cell");
        add(KVItems.ADVANCED_CIRCUIT_BOARD.get(), "Advanced Circuit Board");
        add(KVItems.LFP_CELL.get(), "LFP Cell");
        for (var gas : io.github.grumpydrago.kilovolt.registry.KVFluids.GASES) {
            String name = Character.toUpperCase(gas.name().charAt(0)) + gas.name().substring(1);
            add("fluid_type.kilovolt." + gas.name(), name);
            add(gas.bucket().get(), "Bucket of " + name);
        }

        // Gas turbine station
        add(KVBlocks.COMPRESSOR_CASING.get(), "Compressor Casing");
        add(KVBlocks.COMBUSTION_CHAMBER.get(), "Combustion Chamber");
        add(KVBlocks.FUEL_INTAKE.get(), "Fuel Intake");
        add("tooltip.kilovolt.fuel_intake", "Takes engine fuels (diesel, kerosene, LPG, ethanol, hydrogen) by pipe or bucket");
        add(KVBlocks.GAS_TURBINE_CONTROLLER.get(), "Gas Turbine Controller");
        add("tooltip.kilovolt.gas_turbine_controller.0", "1.5 MW open-cycle gas turbine, 11 kV, grid-forming");
        add("tooltip.kilovolt.gas_turbine_controller.1", "Up to full output in 15 s: the station to call on when demand jumps");
        add("tooltip.kilovolt.gas_turbine_controller.2", "The starter needs a live terminal; redstone shuts it down");
        add("readout.kilovolt.plant.turbine_speed", "Turbine speed %s");
        add("readout.kilovolt.plant.shut_down", "Shut down by redstone");
        add("readout.kilovolt.plant.spinning_up", "Spinning up: lights at half speed");
        // Large arc furnace
        add(KVBlocks.REFRACTORY_CASING.get(), "Refractory Casing");
        add(KVBlocks.GRAPHITE_ELECTRODE.get(), "Graphite Electrode");
        add(KVBlocks.FURNACE_TRANSFORMER.get(), "Furnace Transformer");
        add("tooltip.kilovolt.furnace_transformer", "The large arc furnace's 11 kV supply: connect MV cable here");
        add(KVBlocks.LARGE_ARC_FURNACE_CONTROLLER.get(), "Large Arc Furnace Controller");
        add("tooltip.kilovolt.large_arc_furnace_controller.0", "1 MW arc furnace on 11 kV: 16 at a time, 20 % less energy each");
        add("tooltip.kilovolt.large_arc_furnace_controller.1", "Runs every arc furnace recipe; load it through the controller or by hopper");
        add("tooltip.kilovolt.large_arc_furnace_controller.2", "Use with an empty hand to open it; sneak-use for status");
        add("message.kilovolt.large_arc_furnace.making", "Batch of %s %s: %s (drawing %s of %s)");
        add("readout.kilovolt.plant.batch", "Batch of %s %s: %s");
        add("tooltip.kilovolt.machine.use", "Right-click with an item to load it, with an empty hand to open · sneak + empty hand to take · hoppers work");
        add("message.kilovolt.machine.idle", "Idle");
        add(KVItems.SPEED_UPGRADE.get(), "Speed Upgrade");
        add(KVItems.EFFICIENCY_UPGRADE.get(), "Efficiency Upgrade");
        add(KVItems.YIELD_UPGRADE.get(), "Yield Upgrade");
        add(KVItems.SOFT_STARTER.get(), "Soft Starter");
        add("tooltip.kilovolt.upgrade.speed", "Bigger drive: 1.5× the power, 1.1× the energy per item (about 27% faster). Past 7.4 kW the machine needs a three-phase supply");
        add("tooltip.kilovolt.upgrade.efficiency", "Better drive: 0.75× the power, 0.8× the energy per item (a little slower)");
        add("tooltip.kilovolt.upgrade.yield",
                "Finer separation: 1.5× the byproduct chance, 1.3× the energy per item. Only in machines with a byproduct");
        add("message.kilovolt.machine.upgrade_useless.yield", "This machine has no byproduct to recover");
        add("message.kilovolt.machine.upgrade_useless.soft_starter", "This machine has no motor to soft-start");
        add("message.kilovolt.machine.upgrade_useless.power_factor", "This machine's power factor is already good");
        add("tooltip.kilovolt.upgrade.soft_starter", "Ramps a motor up gently: starting current held to 2× instead of 5–7×");
        add(KVItems.POWER_FACTOR_CORRECTOR.get(), "Power Factor Corrector");
        add("tooltip.kilovolt.upgrade.power_factor", "Capacitors at the motor: the machine draws at 0.95 power factor, so less current for the same work");
        add("tooltip.kilovolt.machine.pf_single", "Power factor %s · single-phase (sneak-use a multimeter to change phase)");
        add("tooltip.kilovolt.machine.pf_single_or_three", "Power factor %s · single-phase, or 3φ for speed upgrades (sneak-use a multimeter to change)");
        add("tooltip.kilovolt.machine.pf_three", "Power factor %s · three-phase, balanced");
        add(KVBlocks.LV_CAPACITOR_BANK.get(), "LV Capacitor Bank");
        add(KVBlocks.MV_CAPACITOR_BANK.get(), "MV Capacitor Bank");
        add("tooltip.kilovolt.lv_capacitor_bank.0", "Supplies up to 40 kvar at 230 V in four steps, correcting the power factor of motors and furnaces");
        add("tooltip.kilovolt.mv_capacitor_bank.0", "Supplies up to 2 Mvar at 11 kV in four steps, for power stations and big industry");
        add("tooltip.kilovolt.capacitor_bank.1", "Right-click: automatic or a fixed number of steps · redstone switches it out");
        add("message.kilovolt.capacitor_setting", "Capacitor bank: %s");
        add("message.kilovolt.capacitor_auto", "automatic (%s × %s)");
        add("message.kilovolt.capacitor_fixed", "%s steps fixed (%s)");
        add("message.kilovolt.multimeter.phase", "Load moved to phase %s");
        add("message.kilovolt.multimeter.phase_off", "Load moved to phase %s (phases are not modelled in this world)");
        add("message.kilovolt.multimeter.phase_none",
                "Only a single-phase LV consumer or a single-pole breaker can be moved to another phase");
        add("message.kilovolt.multimeter.phase_fixed",
                "On %s: its circuit only carries that phase (a single-pole breaker). Move the breaker instead");
        add("message.kilovolt.multimeter.way_phase", "Way %s moved to phase %s");
        add("message.kilovolt.multimeter.way_phase_off",
                "Way %s moved to phase %s (phases are not modelled in this world)");
        add("message.kilovolt.multimeter.way_phase_none",
                "Only a way with a single-pole breaker can be moved to another phase");
        add("message.kilovolt.multimeter.pole_phase", "Breaker moved to phase %s");
        add("message.kilovolt.multimeter.pole_phase_off", "Breaker moved to phase %s (phases are not modelled in this world)");
        add("readout.kilovolt.machine.no_phase", "No supply: needs all three phases, its circuit carries one");
        add("tooltip.kilovolt.protection.single_pole",
                "Single-pole: carries one phase (sneak-use a multimeter on it to choose which)");
        add("tooltip.kilovolt.protection.three_pole", "Three-pole: switches all three phases");
        add("tooltip.kilovolt.upgrade.use", "Fits a machine's upgrade slots: use it on the machine, or place it in its screen. Two of a kind stack");
        add("tooltip.kilovolt.machine.inrush", "Motor start: %s× its current for a moment (a B-type breaker may trip)");
        add("gui.kilovolt.machine.upgrade", "Upgrade slot");
        add("gui.kilovolt.machine.upgrade.hint", "Speed, efficiency, yield, soft starter or power factor corrector");
        add("message.kilovolt.machine.upgrade_no_room", "No free upgrade slot that takes this");
        add("message.kilovolt.machine.needs_three_phase", "Speed upgrades off: %s is over the 7.4 kW single-phase limit. Sneak-use a multimeter to wire it to 3φ");
        add("message.kilovolt.machine.needs_three_phase_circuit", "Speed upgrades off: %s is over the 7.4 kW single-phase limit, and its circuit carries one phase. Feed it through a three-pole breaker and four-core cable");
        add("gui.kilovolt.machine.needs_three_phase", "Speed upgrades off: needs 3φ");
        add("gui.kilovolt.machine.needs_three_phase.hint", "With its upgrades this machine draws more than one phase can give (7.4 kW, 32 A). Sneak-use a multimeter on it until it's on 3φ; the speed upgrades work from then on. On a single-phase circuit (a single-pole breaker, twin cable) feed it from a three-pole breaker and four-core cable first");
        add("message.kilovolt.machine.no_recipe", "Nothing it can make from that");
        add("message.kilovolt.machine.output_full", "Output full");
        add("message.kilovolt.machine.making", "Making %s: %s (drawing %s of %s)");
        add("readout.kilovolt.machine.making", "Making %s: %s");
        add("category.kilovolt.arc_furnace", "Electric Arc Furnace");
        add("category.kilovolt.electrolysis", "Electrolysis");
        add("emi.category.kilovolt.arc_furnace", "Electric Arc Furnace");
        add("emi.category.kilovolt.electrolysis", "Electrolysis");
        add("category.kilovolt.liquid_fuels", "Liquid Fuels");
        add("emi.category.kilovolt.liquid_fuels", "Liquid Fuels");
        add("info.kilovolt.fuel.heat", "Heat: %s per bucket");
        add("info.kilovolt.fuel.engine", "Diesel set: %s electric per bucket");
        add("info.kilovolt.fuel.runtime", "A bucket runs it %s at full load");
        add("info.kilovolt.fuel.boiler_only", "Boilers only: too heavy for an engine");
        add("info.kilovolt.machine.energy", "%s at %s · %s");
        advancement("root", "KiloVolt", "Get some LV cable: electricity, done properly");
        advancement("safety", "Protection First", "Get a circuit breaker");
        advancement("shocked", "Learning the Hard Way", "Get hurt by electricity");
        advancement("lockout", "Lock Out, Tag Out", "Padlock a device open before working on it");
        advancement("dressed", "Dressed for the Arc", "Carry a full set of arc-rated clothing");
        advancement("outlet", "Plugged In", "Get an FE outlet to power other mods' machines");
        advancement("arc_furnace", "Three Thousand Degrees", "Build an electric arc furnace");
        advancement("silicon", "Sand to Semiconductor", "Reduce quartz to silicon in the arc furnace");
        advancement("solar", "Here Comes the Sun", "Make a solar panel");
        advancement("steel", "Man of Steel", "Make steel in the arc furnace");
        advancement("electrical_steel", "Low Loss", "Make electrical steel for transformer cores");
        advancement("transformer", "More Than Meets the Eye", "Build a transformer");
        advancement("electrolysis", "Hall–Héroult", "Build an electrolytic cell");
        advancement("aluminium", "Once Worth More Than Gold", "Smelt aluminium out of alumina");
        advancement("mv_cable", "Medium Voltage", "Extrude aluminium MV cable");
        advancement("hv_line", "High Tension", "Make a coil of HV overhead line");
        advancement("batteries", "Stored Energy", "Make a battery module");
        advancement("powerhouse", "Powerhouse", "Form a power station");
        advancement("black_start", "Black Start", "Fire a boiler and bring a power station up from cold");
        advancement("megawatt", "Megawatt", "Have a grid monitor read a megawatt of generation");
        advancement("synchronised", "In Phase", "Close a breaker between two live islands in sync");
        advancement("load_shed", "Shedding Load", "Have a frequency relay drop load to save the grid");
        advancement("plant_tripped", "Tripped Out", "Have a power station trip on under-frequency");
        advancement("lightning_clamped", "Ground Strike", "Have a surge arrester clamp a lightning surge");
        advancement("crusher", "Rock Bottom", "Build a jaw crusher");
        advancement("flotation", "Sink or Swim", "Float crushed ore into concentrate");
        advancement("rubber", "Vulcanised", "Make rubber from dandelion latex and sulfur");
        advancement("pvc", "Plastic Fantastic", "Make PVC from carbide and chlorine");
        advancement("wafer", "Thin Slices", "Saw a silicon boule into wafers");
        advancement("advanced_circuit", "Integrated", "Etch an advanced circuit board");
        advancement("gas_turbine", "Peaker", "Build a gas turbine controller");
        advancement("large_arc_furnace", "Melt Shop", "Build a large arc furnace controller");

        add("command.kilovolt.stats.header", "KiloVolt load over the last 5 seconds");
        add("command.kilovolt.stats.main", "Server thread: %s ms per tick on average, %s ms in the worst tick, %s "
                + "of the 50 ms tick budget. This is the part that affects TPS.");
        add("command.kilovolt.stats.background", "Solver threads (%s): together they use %s of one CPU core. "
                + "They run beside the server and don't affect TPS.");
        add("command.kilovolt.stats.background.off", "Solver: threadedSolver is off, so solving runs on the server "
                + "thread and is included in the figure above.");
        add("command.kilovolt.stats.level", "%s");
        add("command.kilovolt.stats.nodes", "  %s nodes (%s dormant in unloaded chunks), %s islands (%s live)");
        add("command.kilovolt.stats.level.main", "  Server thread: %s ms grid upkeep + %s ms in %s KiloVolt "
                + "machines per tick, worst tick %s ms");
        add("command.kilovolt.stats.level.solver", "  Solver thread: %s ms per solve (worst %s ms), %s solves/s, "
                + "busy %s of the time");
        add("command.kilovolt.stats.level.inline", "  Solver (on the server thread, included in grid upkeep): %s ms "
                + "per solve (worst %s ms), %s solves/s, %s of the time");
        add("command.kilovolt.stats.level.behind", "  The solver is nearly always busy: power readings may update "
                + "late, but TPS is not affected.");
        add("command.kilovolt.stats.error", "Last solver error: %s");
        add("command.kilovolt.stats.none", "No KiloVolt grid is running.");
        add("kilovolt.configuration.chunkLoadPowerStations", "Chunk-Load Power Stations");
        add("kilovolt.configuration.title", "KiloVolt Configs");
        add("kilovolt.configuration.section.kilovolt.server.toml", "KiloVolt Server Configs");
        add("kilovolt.configuration.section.kilovolt.server.toml.title", "KiloVolt Server Configs");
        add("kilovolt.configuration.fePerJoule", "FE per Joule");
        add("kilovolt.configuration.fuelEnergyScale", "Fuel Energy Scale");
        add("kilovolt.configuration.solverIntervalTicks", "Solver Interval (ticks)");
        add("kilovolt.configuration.threadedSolver", "Threaded Solver");
        add("kilovolt.configuration.realism", "Realism Preset");
        add("kilovolt.configuration.section.kilovolt.client.toml", "KiloVolt Client Configs");
        add("kilovolt.configuration.section.kilovolt.client.toml.title", "KiloVolt Client Configs");
        add("kilovolt.configuration.wireRenderDistance", "Wire Render Distance");
        add("kilovolt.configuration.multimeterHud", "Multimeter Readout");
        add("kilovolt.configuration.wirePreview", "Wire Preview");
    }

    private void lighting() {
        add(KVBlocks.LIGHT_FITTING.get(), "Light Fitting");
        add(KVBlocks.FLUORESCENT_BATTEN.get(), "Fluorescent Batten");
        add(KVBlocks.FLOODLIGHT.get(), "Floodlight");
        add(KVBlocks.STREET_LIGHT.get(), "Street Light");
        add(KVBlocks.EMERGENCY_LIGHT.get(), "Emergency Light");
        add(KVBlocks.LIGHT_BEAM.get(), "Light Beam");
        add(KVBlocks.LIGHT_SWITCH.get(), "Light Switch");
        add(KVBlocks.PHOTOCELL_SWITCH.get(), "Photocell Switch");
        add(KVItems.bulb(io.github.grumpydrago.kilovolt.sim.lighting.Bulb.CARBON_FILAMENT), "Carbon Filament Bulb");
        add(KVItems.bulb(io.github.grumpydrago.kilovolt.sim.lighting.Bulb.INCANDESCENT), "Incandescent Bulb");
        add(KVItems.bulb(io.github.grumpydrago.kilovolt.sim.lighting.Bulb.HALOGEN), "Halogen Bulb");
        add(KVItems.bulb(io.github.grumpydrago.kilovolt.sim.lighting.Bulb.LED), "LED Bulb");
        add(KVItems.bulb(io.github.grumpydrago.kilovolt.sim.lighting.Bulb.FLUORESCENT_TUBE), "Fluorescent Tube");
        add(KVItems.bulb(io.github.grumpydrago.kilovolt.sim.lighting.Bulb.LED_TUBE), "LED Tube");
        add(KVItems.bulb(io.github.grumpydrago.kilovolt.sim.lighting.Bulb.HALOGEN_FLOOD), "Halogen Floodlight Lamp");
        add(KVItems.bulb(io.github.grumpydrago.kilovolt.sim.lighting.Bulb.SODIUM), "Sodium Lamp");
        add(KVItems.bulb(io.github.grumpydrago.kilovolt.sim.lighting.Bulb.LED_MODULE), "LED Module");
        add("item.kilovolt.bulb.burnt_out", "Burnt-out %s");

        add("tooltip.kilovolt.bulb.rating", "%s, light level %s");
        add("tooltip.kilovolt.bulb.socket.e27", "Screw bulb: lamps and light fittings");
        add("tooltip.kilovolt.bulb.socket.t8", "T8 tube: fluorescent battens");
        add("tooltip.kilovolt.bulb.socket.hid", "High-power lamp: floodlights and street lights");
        add("tooltip.kilovolt.bulb.tech.filament",
                "Filament: dims on low voltage; 5 % overvoltage halves its life");
        add("tooltip.kilovolt.bulb.tech.halogen",
                "Halogen filament: brighter than a plain bulb, twice the life; dims on low voltage");
        add("tooltip.kilovolt.bulb.tech.fluorescent",
                "Fluorescent: flickers as it strikes; 0.5 power factor unless the fitting is corrected");
        add("tooltip.kilovolt.bulb.tech.led", "LED: full light down to 75 % voltage, then off; long life");
        add("tooltip.kilovolt.bulb.tech.sodium",
                "Sodium: warms up for a minute; goes out in a dip and must cool before it restrikes");
        add("tooltip.kilovolt.bulb.life", "Rated life: %s lit hours");
        add("tooltip.kilovolt.bulb.life_left", "%s of %s lit hours left");
        add("tooltip.kilovolt.bulb.burnt_out", "Burnt out");

        add("tooltip.kilovolt.lamp.0", "Standing lamp: takes a screw bulb");
        add("tooltip.kilovolt.light_fitting.0", "Mounts on the face you click: ceiling, wall or floor");
        add("tooltip.kilovolt.batten.0", "Fluorescent tube fitting on a magnetic ballast");
        add("tooltip.kilovolt.floodlight.0", "Aims where you face; right-click to tilt it. Lights up to 32 blocks away");
        add("tooltip.kilovolt.street_light.0",
                "Put it on the side of a pole: lights the ground below, switched by its own photocell");
        add("tooltip.kilovolt.emergency_light.0",
                "Lights from its own battery when the supply fails (30 min), recharges when it returns");
        add("tooltip.kilovolt.light.takes", "Takes: %s");
        add("tooltip.kilovolt.light.use",
                "Right-click with a lamp to fit it; sneak-right-click to take it out. Fittings with a ballast take a Power Factor Corrector");

        add("message.kilovolt.light.wrong_socket", "That lamp doesn't fit: this takes a %s");
        add("message.kilovolt.light.capacitor_fitted", "Correction capacitor fitted: the ballast now draws at 0.92 power factor");
        add("message.kilovolt.light.capacitor_already", "It already has a correction capacitor");
        add("message.kilovolt.light.hot", "Ouch! The bulb is hot (wear gloves)");
        add("message.kilovolt.light.tilt", "Tilted %s° down");
        add("message.kilovolt.light.empty", "No lamp fitted");
        add("message.kilovolt.light.burnt_out", "%s has burnt out");
        add("message.kilovolt.light.photocell_day", "%s, off: daylight (photocell)");
        add("message.kilovolt.light.no_power", "%s, no power");
        add("message.kilovolt.light.dark", "%s at %s, dark: %s");
        add("message.kilovolt.light.cooling", "cooling before it can restrike (%s)");
        add("message.kilovolt.light.striking", "striking");
        add("message.kilovolt.light.too_low", "voltage too low");
        add("message.kilovolt.light.lit", "%s, %s at %s: light %s, %s hours left");
        add("message.kilovolt.light.warming", "(warming up, %s)");
        add("message.kilovolt.emergency.ready", "Ready: battery %s");
        add("message.kilovolt.emergency.charging", "Charging: battery %s");
        add("message.kilovolt.emergency.on_battery", "Supply failed, on battery: %s (%s left)");
        add("message.kilovolt.photocell.day", "Day (sky light %s): open");
        add("message.kilovolt.photocell.night", "Night (sky light %s): closed");
        add("tooltip.kilovolt.light_switch.0", "In-line: right-click to switch the lights after it");
        add("tooltip.kilovolt.photocell_switch.0", "In-line: closes at dusk, opens at dawn");
    }

    private void poleGear() {
        add(KVBlocks.FUEL_CELL.get(), "Fuel Cell");
        add("tooltip.kilovolt.generator.fuel_cell",
                "Alkaline fuel cell: hydrogen in (bucket or pipe), water out; 45-60 % efficient");
        add("readout.kilovolt.gen.fuel_cell", "%s efficient, %s B hydrogen (%s at this load), stack %s warm");
        add("readout.kilovolt.gen.no_hydrogen", "No hydrogen");
        add("message.kilovolt.fuel_cell.not_hydrogen", "It runs on hydrogen only");
        add(KVBlocks.POLE_RECLOSER.get(), "Pole-Mounted Recloser");
        add("tooltip.kilovolt.pole_recloser.0",
                "MV breaker that closes again by itself after a trip: 1 s, 5 s, 15 s, then locks out");
        add("tooltip.kilovolt.pole_recloser.1", "Right-click: open / close. Sneak-right-click: relay setting");
        add("message.kilovolt.recloser.setting", "Relay set to %s");
        add("readout.kilovolt.recloser.lockout", "Locked out: close it by hand");
        add("readout.kilovolt.recloser.reclosing", "Reclosing in %s (trip %s)");
        add("readout.kilovolt.recloser.shots", "Trips in this sequence: %s");
        add(KVBlocks.DROPOUT_FUSE.get(), "Drop-Out Fuse");
        add("tooltip.kilovolt.dropout_fuse.0", "MV fuse cutout: the carrier drops when the fuse link blows");
        add("tooltip.kilovolt.dropout_fuse.1",
                "Right-click with a fuse to re-fuse it. Don't pull it under load: it draws an arc");
        add(KVBlocks.FAULT_INDICATOR.get(), "Fault Passage Indicator");
        add("tooltip.kilovolt.fault_indicator.0",
                "Clip it to an insulator or cable: shows red after a fault current passed it and the line went dead");
        add("tooltip.kilovolt.fault_indicator.1",
                "Resets after a minute back on. Right-click: setting. Sneak-right-click: reset. Comparator: 15 when red");
        add("message.kilovolt.fault_indicator.fault", "FAULT PASSED");
        add("message.kilovolt.fault_indicator.normal", "Normal");
        add("message.kilovolt.fault_indicator.info", "(trips at %s, now %s)");
    }

    private void drillingRig() {
        add(KVBlocks.DRILLING_RIG.get(), "Drilling Rig");
        add(KVItems.STEEL_DRILL_BIT.get(), "Steel Drill Bit");
        add(KVItems.DIAMOND_DRILL_BIT.get(), "Diamond Drill Bit");
        add("tooltip.kilovolt.drilling_rig.0", "Drills out the ground under it, layer by layer, down to bedrock");
        add("tooltip.kilovolt.drilling_rig.1",
                "Needs a drill bit. Spoil goes to a container beside or above it. Redstone stops it");
        add("tooltip.kilovolt.drilling_rig.supply", "Draws %s, three-phase 400 V: needs heavy cable");
        add("tooltip.kilovolt.drill_bit.steel", "Cuts what an iron pickaxe can");
        add("tooltip.kilovolt.drill_bit.diamond", "Cuts what a diamond pickaxe can, with 30 % less energy");
        add("tooltip.kilovolt.drill_bit.life", "%s of %s blocks left");
        add("gui.kilovolt.drilling_rig.status.drilling", "Drilling");
        add("gui.kilovolt.drilling_rig.status.no_power", "Waiting for power");
        add("gui.kilovolt.drilling_rig.status.no_bit", "Needs a drill bit");
        add("gui.kilovolt.drilling_rig.status.stopped", "Stopped by redstone");
        add("gui.kilovolt.drilling_rig.status.output_full", "Spoil hopper full");
        add("gui.kilovolt.drilling_rig.status.finished", "Reached the bottom");
        add("gui.kilovolt.drilling_rig.bit", "Bit");
        add("gui.kilovolt.drilling_rig.info", "%s×%s · layer y %s · %s cut");
        add("gui.kilovolt.drilling_rig.smaller", "Smaller area (starts again from the top)");
        add("gui.kilovolt.drilling_rig.bigger", "Bigger area (starts again from the top)");
        add("gui.kilovolt.drilling_rig.mode.quarry", "Quarry");
        add("gui.kilovolt.drilling_rig.mode.ore", "Ores only");
        add("gui.kilovolt.drilling_rig.mode.hint",
                "Quarry takes everything out. Ores only bores through rock (15 % of the energy) and takes out ores");
        add("gui.kilovolt.drilling_rig.restart", "Restart");
        add("gui.kilovolt.drilling_rig.restart.hint", "Start again from the top layer");
        add("gui.kilovolt.drilling_rig.upgrade.hint", "Speed, efficiency, soft starter or power factor corrector");
        add("message.kilovolt.drilling_rig.info", "(layer y %s, %s cut, %s of %s)");
        add("menu.kilovolt.drilling_rig", "Drilling Rig");
    }

    private void advancement(String id, String title, String description) {
        add("advancements.kilovolt." + id + ".title", title);
        add("advancements.kilovolt." + id + ".description", description);
    }
}
