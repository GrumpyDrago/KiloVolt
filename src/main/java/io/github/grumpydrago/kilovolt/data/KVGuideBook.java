package io.github.grumpydrago.kilovolt.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.grumpydrago.kilovolt.KiloVolt;
import io.github.grumpydrago.kilovolt.compat.info.StructureGuide;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.world.level.block.Block;

/**
 * The KiloVolt guide, a Patchouli book. Everything is generated from here: book.json (data), categories and
 * entries (assets), and the English text (added to the language file by {@link KVLanguage}). The power-station
 * pages take their multiblock straight from {@link StructureGuide}, so they always match what forms.
 * Without Patchouli installed these files are simply unused.
 */
public final class KVGuideBook implements DataProvider {
    public static final String BOOK = "guide";
    private static final String KEY = "book.kilovolt." + BOOK + ".";

    private final PackOutput output;

    public KVGuideBook(PackOutput output) {
        this.output = output;
    }

    // ---- content ----------------------------------------------------------------------------

    private record Category(String id, String name, String description, String icon) {}

    private record Entry(String category, String id, String name, String icon, List<Page> pages) {}

    /** A page: type plus fields; text-like fields are translated. */
    private record Page(String type, Map<String, Object> fields) {}

    private static Page text(String title, String text) {
        Map<String, Object> f = new LinkedHashMap<>();
        if (title != null) {
            f.put("title", title);
        }
        f.put("text", text);
        return new Page("patchouli:text", f);
    }

    private static Page spotlight(String item, String text) {
        Map<String, Object> f = new LinkedHashMap<>();
        f.put("item", item.contains(":") ? item : "kilovolt:" + item);
        f.put("text", text);
        return new Page("patchouli:spotlight", f);
    }

    private static Page multiblock(String structure, String text) {
        Map<String, Object> f = new LinkedHashMap<>();
        f.put("structure", structure);
        f.put("text", text);
        return new Page("patchouli:multiblock", f);
    }

    private static final List<Category> CATEGORIES = List.of(
            new Category("basics", "Getting Started", "Volts, amps and watts, your first circuit, and how to "
                    + "see what's going on.", "kilovolt:multimeter"),
            new Category("materials", "Materials and Machines", "New ores, and the electric furnaces that refine "
                    + "them into the metals and parts higher-voltage gear is made from.", "kilovolt:arc_furnace"),
            new Category("wiring", "Cables and Lines", "Choosing a cable, running many circuits through one block, "
                    + "and stringing overhead lines.", "kilovolt:standard_lv_cable"),
            new Category("protection", "Protection and Switching", "Breakers, fuses, RCDs, isolators and the rest "
                    + "of the switchgear that keeps a fault from burning your base down.", "kilovolt:circuit_breaker"),
            new Category("transmission", "Transformers and Transmission", "Stepping the voltage up to send power "
                    + "a long way, and back down to use it.", "kilovolt:pole_transformer"),
            new Category("storage", "Storage and Backup", "Batteries, inverters, UPSs and transfer switches.",
                    "kilovolt:lfp_battery"),
            new Category("renewables", "Small Generation", "Solar, wind, water, lava and biomass, from a few hundred "
                    + "watts to a few kilowatts.", "kilovolt:solar_panel"),
            new Category("power_stations", "Power Stations", "Megawatt multiblocks at 11 kV. Each page shows the "
                    + "structure; click the eye to see it in the world.", "kilovolt:steam_plant_controller"),
            new Category("grid", "Running a Grid", "Frequency, inertia, load shedding, black starts and keeping two "
                    + "grids in step.", "kilovolt:grid_monitor"),
            new Category("safety", "Electrical Safety", "Shock, arc flash, lightning, and the gear and habits that "
                    + "keep electricians alive.", "kilovolt:class_0_gloves"),
            new Category("automation", "Automation", "Watching and switching the grid from CC: Tweaked computers "
                    + "and KubeJS scripts.", "kilovolt:grid_monitor"));

    private static List<Entry> entries() {
        List<Entry> e = new ArrayList<>();
        // -- basics
        e.add(new Entry("basics", "welcome", "Welcome to KiloVolt", "kilovolt:multimeter", List.of(
                text("KiloVolt", "KiloVolt is electricity that behaves like the real thing. Power flows from "
                        + "generators through cables, transformers and switchgear to whatever uses it, and "
                        + "every block on the way has a voltage, a current and limits.$(br2)At the end of the "
                        + "line, an $(item)FE Outlet$() turns it into Forge Energy for any mod's machines."),
                text("Three numbers", "$(l)Volts$() (V) push. $(l)Amps$() (A) are how much flows. "
                        + "$(l)Watts$() (W) are the power: volts × amps.$(br2)Cables are rated in amps, so "
                        + "the same cable carries ten times the power at ten times the voltage. That is why "
                        + "long lines run at 11 kV or 132 kV.$(br2)By default 1 FE is 1 joule, so 1 FE/t is 20 W."),
                text("Too much current", "Every cable has a rating. Push more through it and it heats up: "
                        + "smoke first, then sparks, then it burns out. A $(l:kilovolt:protection/breakers)"
                        + "breaker or fuse$() opens before that happens.$(br2)Long runs also lose voltage. "
                        + "If the far end sags below what a machine needs, use a thicker cable or a higher "
                        + "voltage."))));
        e.add(new Entry("basics", "first_circuit", "Your First Circuit", "kilovolt:fe_outlet", List.of(
                text("A small island", "The smallest working grid: a $(item)Biomass Generator$(), a run of "
                        + "$(item)Light LV Cable$(), a $(item)Circuit Breaker$() and an $(item)FE Outlet$() "
                        + "next to your machine.$(br2)The biomass generator burns furnace fuel and forms an "
                        + "island on its own at 230 V."),
                spotlight("biomass_generator", "Insert fuel by hand or with a hopper; sneak-use to take it "
                        + "out. A redstone signal stops it."),
                spotlight("fe_outlet", "Pushes up to 7.36 kW of FE into the machines around it. It never "
                        + "stores energy and never accepts it back: it only asks the grid for what the "
                        + "machines will take."))));
        e.add(new Entry("basics", "readings", "Seeing the Grid", "kilovolt:multimeter", List.of(
                spotlight("multimeter", "Right-click any KiloVolt block for its voltage, current, load and "
                        + "the totals for its whole grid. While you hold it, a live readout of whatever you "
                        + "look at shows on screen."),
                text("Jade", "With Jade installed, looking at a block shows the same readings live. Sneak for "
                        + "the whole-grid summary: demand, generation, losses and frequency."))));
        // -- materials
        e.add(new Entry("materials", "ores", "Ores", "kilovolt:bauxite_ore", List.of(
                text("Where to dig", "$(l)Bauxite$() (aluminium ore) is a weathered clay: common, and high up, "
                        + "from Y 16 to 112.$(br)$(l)Galena$() (lead) runs in veins around Y -24 to 56."
                        + "$(br)$(l)Nickel$() ore lies deep, below Y 24.$(br)$(l)Spodumene$() (lithium) forms "
                        + "small, scarce crystals between Y -48 and 32.$(br)$(l)Rock salt$() lies in big beds in "
                        + "stone between Y 0 and 64.$(br2)Bauxite and galena need a stone "
                        + "pickaxe; nickel and spodumene need iron."),
                text("Smelting", "Raw lead and raw nickel smelt into ingots; bauxite roasts to $(item)alumina$(); "
                        + "spodumene roasts to $(item)lithium carbonate$().$(br2)Alumina won't smelt into "
                        + "aluminium. That takes an electrolytic cell."))));
        e.add(new Entry("materials", "arc_furnace", "Electric Arc Furnace", "kilovolt:arc_furnace", List.of(
                spotlight("arc_furnace", "Draws 20 kW at 230 V (about 87 A), so feed it with heavy LV cable. "
                        + "Right-click with an item to load it, with an empty hand for its screen; sneak with an "
                        + "empty hand to take the product. Hoppers work."),
                text("What it makes", "$(l)Silicon$(): quartz and coal (carbothermic reduction).$(br)"
                        + "$(l)Steel$(): iron and coal, or nine iron nuggets of scrap and coal.$(br)"
                        + "$(l)Electrical steel$(): steel and silicon, for low-loss transformer cores.$(br2)"
                        + "It works at whatever power it gets: on a weak supply it is slow, not stopped."))));
        e.add(new Entry("materials", "electrolysis", "Electrolytic Cell", "kilovolt:electrolytic_cell", List.of(
                spotlight("electrolytic_cell", "Draws 20 kW. Needs steel to build, so make the arc furnace "
                        + "first."),
                text("What it makes", "$(l)Aluminium$(): two alumina and a coal anode, the Hall–Héroult "
                        + "process.$(br)$(l)Copper$() and $(l)nickel$(): three raw ore electrowon into four "
                        + "ingots, a better yield than smelting."))));
        e.add(new Entry("materials", "ore_processing", "Ore Processing", "kilovolt:jaw_crusher", List.of(
                spotlight("jaw_crusher", "5 kW. Crushes raw ore into crushed ore, half as much again on "
                        + "average; a whole ore block (silk touch) gives three and a half. Also rock salt into salt, cobble to gravel to sand, bones to bone "
                        + "meal, and four dandelions into a lump of $(item)latex$()."),
                spotlight("flotation_cell", "10 kW, needs water (bucket, pump or pipe). Two crushed ore and "
                        + "250 mB of water make three concentrate, plus a chance of gold from copper and sulfur "
                        + "from galena and nickel. Concentrate smelts like raw ore: 2.25 ingots per raw ore, 5.25 per "
                        + "ore block."),
                spotlight("electric_pump", "2 kW. Stand it on a water source block (it never runs dry) and it "
                        + "pushes 100 mB a tick into whatever is beside it. Redstone stops it."),
                spotlight("induction_furnace", "10 kW. Runs every furnace recipe in 5 s, plus vulcanising "
                        + "rubber (two latex and a sulfur or gunpowder), burning limestone (calcite or "
                        + "dripstone) to quicklime, and the Bayer process for alumina."))));
        e.add(new Entry("materials", "metalwork", "Wire, Sheet and Coils", "kilovolt:rolling_mill", List.of(
                spotlight("wire_drawing_machine", "5 kW. One copper or aluminium ingot draws into two wire."),
                spotlight("rolling_mill", "15 kW. Ingots into sheet; electrical steel into three laminations. "
                        + "Steel sheet frames every casing and the bigger machines."),
                spotlight("coil_winder", "3 kW. Four copper wire round a lamination make two coils: half the "
                        + "copper of winding them by hand. Four laminations stack into a transformer core."),
                spotlight("cable_extruder", "10 kW. Sheathes wire in rubber or PVC. PVC goes further. The "
                        + "only way to make $(item)MV cable$(): three aluminium wire and two rubber make four."))));
        e.add(new Entry("materials", "chemistry", "Salt, Chlorine and PVC", "kilovolt:chlor_alkali_cell", List.of(
                spotlight("hydrogen_electrolyser", "20 kW. Splits water into hydrogen, which it pushes into the "
                        + "next tank or pipe (or a bucket). Hydrogen fuels gas turbines and diesel sets at about a "
                        + "fifth of the power it took: a way to store energy, not make it."),
                spotlight("chlor_alkali_cell", "100 kW on $(l)11 kV$(). Two salt and a bucket of water make "
                        + "caustic soda and 500 mB of chlorine."),
                spotlight("polymer_reactor", "50 kW on 11 kV. Calcium carbide (quicklime and coal in the arc "
                        + "furnace) with 250 mB of chlorine makes two PVC. Pipe the chlorine across, or carry it "
                        + "in buckets."))));
        e.add(new Entry("materials", "electronics", "Semiconductors and Batteries", "kilovolt:pcb_etcher", List.of(
                spotlight("crystal_puller", "50 kW on 11 kV. Four silicon grow one single-crystal boule."),
                spotlight("wafer_saw", "5 kW. One boule slices into eight wafers."),
                spotlight("pcb_etcher", "10 kW. A wafer and copper sheet make four circuit boards; a board and "
                        + "two wafers make an $(item)advanced circuit$(); a wafer makes two solar cells (four "
                        + "panels from three cells)."),
                spotlight("battery_assembler", "20 kW. Lead-acid and nickel-iron batteries two at a time; "
                        + "LFP cells from lithium and aluminium sheet; LFP modules from four cells; BESS racks "
                        + "from 32 cells and an advanced circuit."))));
        e.add(new Entry("materials", "upgrades", "Upgrades and Inrush", "kilovolt:speed_upgrade", List.of(
                text("Two slots", "Every single-block machine has two upgrade slots, on the tab at the right of "
                        + "its screen (or use the upgrade on the machine). Two of a kind stack.$(br2)$(item)Speed$(): "
                        + "1.5× the power for 1.1× the energy per item, about 27 % faster. Mind the cable and "
                        + "breaker: a 10 kW machine becomes 15 kW, or 22.5 kW with two.$(br2)One phase gives at most "
                        + "7.4 kW (32 A). A single-phase machine that speed upgrades would take past that runs "
                        + "without them until you wire it to all three: sneak-use a multimeter on it, L1 → L2 → L3 → "
                        + "3φ. Its screen says so in red."),
                spotlight("efficiency_upgrade", "0.75× the power, 0.8× the energy per item: a little slower, "
                        + "but 20 % less to pay for, and the circuit has room to spare."),
                spotlight("yield_upgrade", "1.5× the chance of a recipe's byproduct (gold from copper "
                        + "concentrate, and so on), for 1.3× the energy per item: grinding finer costs. Two in "
                        + "a jaw crusher take raw ore to 3 ingots each. Only fits machines with a byproduct."),
                text("Motor starts", "A motor at rest is nearly a short circuit until it turns: the crusher, "
                        + "rolling mill, wire drawer, extruder, flotation cell, coil winder, wafer saw, battery "
                        + "assembler and the pump draw 3–7× their running current when they start, dying away "
                        + "over about a second. The tooltip gives the figure.$(br2)A $(item)B-type$() breaker trips "
                        + "instantly at 4× its rating, so a crusher on a B32 trips each time it starts. Use a "
                        + "C-type (7.5×), a bigger breaker, or..."),
                spotlight("soft_starter", "...a $(item)Soft Starter$(): it ramps the motor up and holds the "
                        + "start to 2× its running current. A motor that loses power for more than half a second "
                        + "has run down, so after an outage every motor starts again at once."),
                spotlight("power_factor_corrector", "Capacitors at the motor: the machine runs at 0.95 power "
                        + "factor, so it draws less current for the same work. See $(l:kilovolt:grid/power_factor)Power "
                        + "Factor$()."))));
        e.add(new Entry("materials", "tech_tree", "What Needs What", "kilovolt:circuit_board", List.of(
                text("Tiers", "$(l)LV$(): copper, iron and dried kelp. Cables, breakers, outlets, the arc "
                        + "furnace, crusher and induction furnace.$(br)$(l)Steel$(): the rolling mill, "
                        + "extruder, flotation cell and the other LV machines; rubber from dandelions.$(br)"
                        + "$(l)MV$(): extruded MV cable and a transformer open the 11 kV machines: PVC, "
                        + "crystal pulling and advanced circuits."),
                text("More tiers", "$(l)MV and HV$(): aluminium conductors with a steel core.$(br)"
                        + "$(l)Structures$(): steel for masts, towers and power-station casings.$(br)"
                        + "$(l)Batteries$(): lead for lead-acid, nickel for nickel-iron, lithium carbonate "
                        + "for LiFePO₄.$(br2)Metals match by c: tag, so another mod's lead or steel works."))));
        // -- wiring
        e.add(new Entry("wiring", "cables", "Cables", "kilovolt:standard_lv_cable", List.of(
                text("The cable chart", "$(l)Light LV$(): 16 A, about 3.7 kW at 230 V. Lighting and small "
                        + "loads.$(br)$(l)Standard LV$(): 32 A, about 7.4 kW. Sockets and most machines."
                        + "$(br)$(l)Heavy LV$(): 100 A, about 23 kW. Feeders and big loads.$(br2)Those are "
                        + "per phase: a balanced three-phase load gets three times as much (Heavy LV about "
                        + "69 kW).$(br)$(l)MV$(): "
                        + "200 A at 11 kV, about 2.2 MW.$(br2)A cable's tooltip says how far it can run "
                        + "before the voltage drop gets too large; sneak for its real size."),
                text("Twin cable", "$(l)Twin$() Light and Standard cable is two-core: one phase and "
                        + "the neutral, for half the copper. A run of it carries one phase (the grid spreads runs "
                        + "over L1, L2 and L3), so it suits lights and small machines; three-phase machines won't "
                        + "run on it. It doesn't fit in trays: there, a "
                        + "$(l:kilovolt:protection/breakers)single-pole breaker$() makes a circuit single-phase."),
                text("Voltage classes", "Insulation is rated for a voltage class. Connect an LV cable to "
                        + "11 kV and it $(l)flashes over$(). Match the cable to the system, and use a "
                        + "transformer between classes.$(br2)JEI and EMI show the whole chart under "
                        + "$(l)Cables & Lines$()."))));
        e.add(new Entry("wiring", "routes", "Trays, Trenches and Conduit", "kilovolt:cable_tray", List.of(
                text("Many circuits, one block", "A $(item)Cable Tray$(), $(item)Cable Trench$(), "
                        + "$(item)Catwalk$() or $(item)Conduit$() carries up to four (conduit: two) "
                        + "independent circuits. Right-click with a cable to lay it in the lane you click "
                        + "(or the next free one); sneak-right-click with an empty hand to take out the cable "
                        + "you click. A route joins the run you lay it along, so runs turn corners and branch; "
                        + "runs side by side or stacked stay separate.$(br2)Bundled cables can't shed heat as well, so they are derated like the real "
                        + "thing."),
                spotlight("junction_box", "Connects one slot of a route to ordinary cables and machines. "
                        + "Right-click to choose the slot."),
                spotlight("distribution_board", "Four breaker ways, each feeding one circuit of a tray, "
                        + "trench or conduit. Click a way to switch it, the frame for its screen."))));
        e.add(new Entry("wiring", "overhead", "Overhead Lines", "kilovolt:lv_aerial_cable", List.of(
                text("Poles and wires", "Put $(item)LV Wire Connectors$() on $(item)Utility Poles$() and "
                        + "string $(item)LV Aerial Cable$() between them: use it on one connector, then the "
                        + "next. Spans run up to 32 blocks, using one cable per block.$(br2)MV and HV lines "
                        + "use $(item)MV Pin Insulators$() and $(item)HV Insulator Strings$(), with spans up to "
                        + "48 and 64 blocks.$(br2)While stringing, a preview shows the wire green if it "
                        + "fits and red if not. $(item)Wire Cutters$() take a span down again."),
                text("Clearance", "MV and HV conductors are bare. Keep trees, buildings and players clear "
                        + "of them: the tooltip says how far. Anything that gets too close can be "
                        + "$(l:kilovolt:safety/shock)electrocuted$().$(br2)Build tall towers from "
                        + "$(item)Lattice Masts$() and $(item)Tower Cross-Arms$()."))));
        // -- protection
        e.add(new Entry("wiring", "lighting", "Lighting", "kilovolt:incandescent_bulb", List.of(
                text("Lamps and Fittings", "A fitting takes a lamp: right-click it with one to fit it, sneak-right-click to "
                        + "take it out (a lit filament lamp is hot: wear gloves). Screw bulbs go in lamps and light "
                        + "fittings, tubes in battens, and high-power lamps in floodlights and street lights. Its light "
                        + "follows the lamp's real output, so a lamp at the end of a long, loaded cable glows dimmer."),
                text("Lamp Types", "$(bold)Filament$() lamps dim fast on low voltage and wear fast on high: 5 % over "
                        + "halves their life. $(bold)Fluorescent$() tubes flicker as they strike and draw at 0.5 power "
                        + "factor (fit a Power Factor Corrector to the batten). $(bold)LED$() holds full light down to "
                        + "75 % voltage, then goes out. $(bold)Sodium$() takes a minute to warm up, and after a dip it "
                        + "must cool before it relights."),
                spotlight("street_light", "Put it on the side of a pole: it lights the ground below and switches "
                        + "itself at dusk and dawn. The floodlight throws its light up to 32 blocks where it aims "
                        + "(right-click to tilt it)."),
                spotlight("emergency_light", "Dark while the supply is healthy; when it fails, its LEDs run from its "
                        + "own battery for half an hour."),
                spotlight("light_switch", "In-line, like a breaker: right-click to switch the lights after it. The "
                        + "$(item)Photocell Switch$() does it at dusk and dawn."))));
        e.add(new Entry("renewables", "fuel_cell", "Fuel Cell", "kilovolt:fuel_cell", List.of(
                spotlight("fuel_cell", "10 kW. An alkaline fuel cell: hydrogen (bucket or pipe) and the air make "
                        + "electricity and water, which it pushes into any tank or pipe beside it. 60 % efficient at "
                        + "light load, 45 % flat out. It holds an island up on its own; a cold stack gives a fifth of "
                        + "its rating and warms up over half a minute."),
                text("Storing Energy as Hydrogen", "Surplus power into the $(item)Hydrogen Electrolyser$(), hydrogen "
                        + "into a tank, and back out through a fuel cell when you need it: about 37 % comes back, against "
                        + "about 22 % burning it in a gas turbine. Its water can go straight back to the electrolyser."))));
        e.add(new Entry("transmission", "pole_gear", "Pole Gear", "kilovolt:pole_recloser", List.of(
                spotlight("pole_recloser", "An MV breaker that closes again by itself: most faults on an overhead "
                        + "line (a lightning flashover, a branch blown against it) clear once the power is off. It "
                        + "recloses after 1 s, 5 s and 15 s; a fourth trip locks it out until someone closes it. "
                        + "Sneak-right-click to set its relay."),
                spotlight("dropout_fuse", "An MV fuse cutout: when the link blows the carrier swings down, easy to "
                        + "see from the ground. Re-fuse it with a fuse; pulling it under load draws an arc."),
                spotlight("fault_indicator", "Clip it to an insulator or cable. When a current over its setting is "
                        + "followed by the line going dead, it shows red. Walk the line: the fault is between the last "
                        + "red indicator and the first one that isn't. It resets after a minute back on."))));
        e.add(new Entry("materials", "drilling_rig", "Drilling Rig", "kilovolt:drilling_rig", List.of(
                spotlight("drilling_rig", "15 kW, three-phase. Drills out a square under it, a layer at a time, down "
                        + "to bedrock; harder blocks take more energy. Fit a drill bit (steel cuts what an iron "
                        + "pickaxe does, diamond what a diamond one does, with less energy). Spoil goes into a chest "
                        + "or pipe beside or above it."),
                text("Ores Only", "In ore mode it bores through rock (15 % of the energy, leaving it in place) and takes "
                        + "out only ores. It leaves liquids and blocks with contents alone. Its motor starts direct on "
                        + "line at six times its current: a soft starter helps. Redstone stops it."))));
        e.add(new Entry("protection", "breakers", "Breakers and Fuses", "kilovolt:circuit_breaker", List.of(
                text("Trip curves", "A $(item)Circuit Breaker$() follows a real MCB curve. A small overload "
                        + "takes seconds or minutes to trip; a short circuit trips at once. Right-click in the "
                        + "air to change the rating; sneak-right-click for the curve (B, C or D).$(br2)Rate the breaker at or "
                        + "below the cable it protects."),
                text("Poles", "A $(l)three-pole$() breaker switches all three phases. A $(l)single-pole$() "
                        + "one (1P) is much cheaper but carries one phase: everything it feeds is on that "
                        + "phase, and a three-phase machine behind it won't run.$(br2)On a board, single-pole "
                        + "ways take L1, L2, L3 in turn; in a cable run, by position. $(l)Sneak-use a "
                        + "multimeter$() on one to move it to the next phase."),
                spotlight("fuse", "Like a breaker but slower to start and it blows: replace it by using a "
                        + "new fuse on the holder."),
                spotlight("mv_circuit_breaker", "MV and HV breakers have an adjustable overcurrent relay. "
                        + "They refuse to close two live grids together unless they are in step."))));
        e.add(new Entry("protection", "switchgear", "Other Switchgear", "kilovolt:isolator_switch", List.of(
                spotlight("isolator_switch", "Isolators and disconnectors open a circuit so you can work "
                        + "on it. They can't break load current: $(l:kilovolt:safety/arc_flash)open a "
                        + "loaded MV disconnector and it draws an arc$()."),
                spotlight("rcd", "Trips in 30 ms when current leaks to earth through someone on its load "
                        + "side. Put one on every LV circuit people work near."),
                spotlight("contactor", "Follows a redstone signal: on when powered."),
                spotlight("energy_meter", "Counts the energy through it. Sneak-use to reset."))));
        // -- transmission
        e.add(new Entry("transmission", "transformers", "Transformers", "kilovolt:pole_transformer", List.of(
                text("Up and down", "A transformer changes the voltage. Its high-voltage side is the back "
                        + "and top; the low-voltage side is the front. They work both ways: feed the low "
                        + "side to step up.$(br2)Power is the same on both sides, so the current goes down "
                        + "as the voltage goes up, and so do the losses."),
                spotlight("pole_transformer", "11 kV / 230 V, 100 kVA, for the end of a rural line or a workshop. "
                        + "Off-circuit taps ±5 %."),
                spotlight("pad_transformer", "11 kV / 230 V, 1000 kVA, for a neighbourhood or a factory. "
                        + "Its rating is shared by the three phases: balance them to get it all."),
                spotlight("power_transformer", "132 kV / 11 kV, 30 MVA, with an automatic on-load tap "
                        + "changer that holds the 11 kV side steady as the load changes."))));
        // -- storage
        e.add(new Entry("storage", "batteries", "Batteries", "kilovolt:lfp_battery", List.of(
                text("Chemistries", "$(l)Lead-Acid$(): cheap, slow to charge, wears out sooner.$(br)"
                        + "$(l)Nickel-Iron$(): almost indestructible, but loses more on the round trip.$(br)"
                        + "$(l)LiFePO₄$(): fast, efficient and long-lived.$(br2)Stack modules into a rack; "
                        + "the rack works as one battery."),
                spotlight("hybrid_inverter", "Batteries on the back, 230 V on the front. Charges from the "
                        + "grid and takes over in a blackout; off-grid it forms the island and soaks up "
                        + "surplus solar and wind."),
                spotlight("grid_tie_inverter", "Exports battery power into a live grid. It never forms "
                        + "an island of its own."))));
        e.add(new Entry("storage", "backup", "Backup Supplies", "kilovolt:ups", List.of(
                spotlight("ups", "Keeps up to 1 kW running for an hour from its own battery when the "
                        + "supply fails. Supply in at the back, load out at the front."),
                spotlight("automatic_transfer_switch", "Main supply at the back, backup on the right, "
                        + "load at the front. Switches to the backup when the main supply fails, and back "
                        + "when it returns."))));
        // -- renewables
        e.add(new Entry("renewables", "solar", "Solar", "kilovolt:solar_panel", List.of(
                spotlight("solar_panel", "Touching panels form an array. Each needs open sky; output "
                        + "follows the sun and the weather."),
                spotlight("solar_inverter", "Panels on the back, 230 V on the front, feeding a live grid."),
                spotlight("charge_controller", "MPPT: puts the array straight into a battery rack."))));
        e.add(new Entry("renewables", "small_generators", "Wind, Water, Lava, Fuel", "kilovolt:wind_turbine",
                List.of(
                        spotlight("wind_turbine", "Mount it high and in the open: more wind with height "
                                + "and in storms, less near anything solid."),
                        spotlight("micro_hydro_turbine", "Driven by the water column above it: about 157 W "
                                + "per metre of head, up to 16 m."),
                        spotlight("geothermal_generator", "800 W for each lava source block touching it."),
                        spotlight("biomass_generator", "Burns furnace fuel and forms an island on its own: "
                                + "a good black-start source."),
                        spotlight("diesel_generator", "20 kW from liquid fuel: diesel, biodiesel, gasoline, "
                                + "ethanol... from any mod. Fill it with a bucket or a pipe; it forms an island "
                                + "on its own and keeps its fuel when picked up."),
                        text("Liquid fuels", "Any mod's fuel works if it is in a common tag such as "
                                + "$(thing)c:diesel$() or $(thing)c:ethanol$(). A bucket of diesel runs the diesel "
                                + "generator flat out for about five minutes; a piece of coal runs a biomass set "
                                + "for about a minute (servers can change this with the fuel energy scale).$(br2)Crude oil, heavy oil and creosote "
                                + "are too dirty for an engine, but burn under a steam plant's boiler. Pack makers "
                                + "can change or add fuels with the $(thing)kilovolt:liquid_fuels$() data map."))));
        // -- power stations
        e.add(new Entry("power_stations", "about", "About Power Stations", "kilovolt:generator_terminal",
                List.of(
                        text("Building one", "Place the controller first, facing into where the structure "
                                + "will be, then build the rest around it. Right-click the controller to see "
                                + "ghost blocks of what is missing.$(br2)Power leaves through the $(item)Generator "
                                + "Terminal$() at 11 kV. Connect it with MV cable or an MV line, through an "
                                + "MV breaker."),
                        spotlight("generator_terminal", "Every station's 11 kV connection."))));
        e.add(new Entry("power_stations", "steam_plant", "Steam Plant", "kilovolt:steam_plant_controller", List.of(
                text("Coal, biomass and oil", "A 1 MW steam station. Fuel goes in the $(item)Firebox Hatch$(): "
                        + "any furnace fuel, or liquid fuel (oil, diesel, creosote...) by bucket or pipe. Feed "
                        + "water goes in the $(item)Water Intake$().$(br2)It takes about a minute to raise "
                        + "steam, and its feed pumps and fans need $(l)station supply$(): a cold plant can "
                        + "only light up while its terminal is live from something else. See "
                        + "$(l:kilovolt:grid/black_start)Black Start$()."),
                multiblock("steam_plant", "3 wide, 3 high, 5 deep: the boiler in front, the turbine hall "
                        + "behind."))));
        e.add(new Entry("power_stations", "hydro_plant", "Hydro Plant", "kilovolt:hydro_plant_controller", List.of(
                text("Head and flow", "Up to 1 MW. The $(item)Penstock Intake$() on top takes water from "
                        + "above: the taller the unbroken column (the head, up to 64 m) and the bigger the "
                        + "body of water connected to it, the more power.$(br2)Hydro starts at once, so it "
                        + "is the classic black-start plant."),
                multiblock("hydro_plant", "A 3 × 3 × 3 turbine house; water above the intake."))));
        e.add(new Entry("power_stations", "pumped_storage", "Pumped Storage", "kilovolt:pumped_storage_controller",
                List.of(
                        text("A water battery", "The same structure as a hydro plant, but the reservoir "
                                + "above is a closed basin that starts empty. It pumps water up with spare "
                                + "power, or on a redstone signal, and generates it back later at about 81 % "
                                + "round trip."),
                        multiblock("pumped_storage", "Build a closed basin above the intake."))));
        e.add(new Entry("power_stations", "large_wind", "Wind Turbine", "kilovolt:wind_nacelle", List.of(
                text("2 MW on a tower", "The nacelle sits on at least 8 $(item)Wind Tower$() sections, "
                        + "standing on a Generator Terminal. Rated 2 MW at 11 m/s; taller towers catch more "
                        + "wind.$(br2)The rotor is 10 blocks across. Anything solid within 5 blocks of the "
                        + "hub, one block in front, shelters it."),
                multiblock("large_wind", "The smallest working turbine: 8 tower sections."))));
        e.add(new Entry("power_stations", "gas_turbine", "Gas Turbine", "kilovolt:gas_turbine_controller", List.of(
                text("Fast power", "1.5 MW from engine fuels: diesel, kerosene, LPG, ethanol or hydrogen, fed "
                        + "into the $(item)Fuel Intake$() by pipe or bucket. About 33 % efficient.$(br2)No "
                        + "boiler to heat: the starter spins it up in 15 s, it lights at half speed, and it "
                        + "gives full power at full speed. The starter needs a live terminal, like a steam plant. "
                        + "Redstone on the controller shuts it down."),
                multiblock("gas_turbine", "Compressor in front (fuel intake under the controller, combustion "
                        + "chamber in the middle), turbine hall behind with the terminal at the back."))));
        e.add(new Entry("power_stations", "large_arc_furnace", "Large Arc Furnace",
                "kilovolt:large_arc_furnace_controller", List.of(
                text("A melt shop", "A 1 MW arc furnace on 11 kV through its own $(item)Furnace "
                        + "Transformer$(). It runs every arc furnace recipe 16 at a time, for 20 % less energy "
                        + "each.$(br2)Load it at the controller (by hand or hopper) and use it with an empty hand "
                        + "for its screen."),
                multiblock("large_arc_furnace", "Refractory shell, graphite electrode in the roof, furnace "
                        + "transformer at the bottom of the back."))));
        e.add(new Entry("power_stations", "bess", "Battery Storage (BESS)", "kilovolt:bess_controller", List.of(
                text("Megawatt batteries", "The Power Conversion System with $(item)BESS Battery Racks$() "
                        + "behind it, 40 kWh each (eight LFP modules), up to 256. 2 MW either way.$(br2)Grid up: it charges. "
                        + "Grid up with a redstone signal: it exports. No other supply: it forms the island "
                        + "itself."),
                multiblock("bess", "12 racks, 1.2 MWh. Any shape works as long as each rack touches "
                        + "another or the controller."))));
        // -- grid
        e.add(new Entry("grid", "frequency", "Frequency", "kilovolt:grid_monitor", List.of(
                text("50 Hz", "Every synchronous machine on an island spins together, and the grid "
                        + "frequency is their speed. Switch on a big load and they slow down until their "
                        + "governors open up; lose a generator and the rest have to catch it.$(br2)Heavy "
                        + "spinning machines (steam, hydro) have $(l)inertia$(): the frequency falls more "
                        + "slowly, giving the governors time."),
                text("Too far", "Steam and hydro plants trip off below 47.5 Hz or above 52.5 Hz, and stay "
                        + "off until you right-click the controller to reset them.$(br2)Keep "
                        + "$(l)reserve$(): more capacity running than you are using."),
                spotlight("grid_monitor", "Shows the island's frequency, generation, reserve and demand. "
                        + "Its comparator output can show frequency, loading, reserve or an alarm "
                        + "(sneak-click to choose)."))));
        e.add(new Entry("grid", "load_shedding", "Load Shedding", "kilovolt:frequency_relay", List.of(
                spotlight("frequency_relay", "Under-frequency load shedding: opens its feeder when the "
                        + "frequency stays below its setting (49.2 down to 48.4 Hz), and closes it again a "
                        + "while after the frequency recovers. Right-click to change the setting."),
                text("Stages", "Put relays with different settings on different feeders. As the frequency "
                        + "falls, the least important loads go first, and the island survives instead of "
                        + "collapsing.$(br2)Lower settings wait longer before restoring, so feeders come "
                        + "back one at a time."))));
        e.add(new Entry("grid", "black_start", "Black Start and Sync", "kilovolt:hydro_plant_controller", List.of(
                text("Black start", "After a total blackout, steam plants can't light without station "
                        + "supply. Start something that can run on its own (hydro, a battery, a biomass "
                        + "generator), energise the steam plant's terminal from it, and let the steam plant "
                        + "take over."),
                text("Synchronising", "Two live islands run at slightly different frequencies. Close a "
                        + "breaker between them and it checks first: within 0.5 Hz and 10 % voltage, or it "
                        + "refuses.$(br2)An isolator has no such check. Close one out of step and the "
                        + "contacts $(l:kilovolt:safety/arc_flash)flash over$()."))));
        // -- safety
        e.add(new Entry("grid", "power_factor", "Power Factor", "kilovolt:lv_capacitor_bank", List.of(
                text("Watts and vars", "A motor's magnetic field takes current that goes back and forth "
                        + "without doing work: $(l)reactive power$(), in vars. A crusher at 0.8 $(l)power "
                        + "factor$() draws 1.25× the current its watts need, and the cable and transformer heat "
                        + "with all of it. Arc furnaces are worse (0.75); heaters and lamps are 1. The machine's "
                        + "tooltip and the multimeter give the figure."),
                text("Generators", "Generators supply the vars, but only so many: a set can give about 0.75× "
                        + "its rating in vars at full load. Past that its voltage $(l)sags$(), up to 20 %, and "
                        + "the grid monitor and multimeter warn you. Long cables and lines also drop more "
                        + "voltage carrying vars than watts."),
                spotlight("lv_capacitor_bank", "Supplies vars so the generators don't have to: four 10 kvar "
                        + "steps. In $(l)automatic$() (right-click to change) it switches in what the island "
                        + "needs every second. Redstone switches it out. Put it near the motors: the current "
                        + "it saves is in the cables between."),
                spotlight("mv_capacitor_bank", "The same at 11 kV, four 500 kvar steps, for power stations "
                        + "and heavy industry. A $(item)Power Factor Corrector$() upgrade does the job inside "
                        + "one machine."))));
        e.add(new Entry("grid", "three_phase", "Three Phases", "kilovolt:multimeter", List.of(
                text("L1, L2, L3", "LV is three phases, 230 V each to neutral. A small consumer hangs on one "
                        + "phase; machines over 7.4 kW and everything at 11 kV take all three, a third of the "
                        + "current from each. Each phase of a cable carries its full rating, so a cable feeding "
                        + "loads spread over the phases carries three times what one phase could."),
                text("Balance", "Put every load on one phase and that phase overloads while the others idle, "
                        + "its voltage sags, and the whole current comes back in the $(l)neutral$(). Spread "
                        + "evenly, the neutral carries nothing. Transformers feel it too: a pole transformer "
                        + "gives a third of its rating to each phase."),
                text("Choosing a phase", "Single-phase consumers take L1, L2, L3 in turn along a row. "
                        + "$(l)Sneak-use a multimeter$() on one to move it to the next phase. The multimeter "
                        + "and Jade show L1/L2/L3/N amps in a cable, and which phase a consumer is on.$(br2)"
                        + "Server owners can turn phases or power factor off in the config."),
                text("Single-phase circuits", "Behind a $(l:kilovolt:protection/breakers)single-pole "
                        + "breaker$() there is only one phase: every consumer there is on it, whatever it "
                        + "asks for, and three-phase machines get nothing. A cheap way to wire light loads; "
                        + "balance them by putting circuits on different phases."))));
        e.add(new Entry("safety", "shock", "Electric Shock", "kilovolt:class_0_gloves", List.of(
                text("What hurts", "Cutting into live gear, or touching (or getting close to) bare MV and "
                        + "HV conductors, sends current through you. 230 V hurts; 11 kV kills, and sets you "
                        + "alight. Wet skin makes it worse.$(br2)Switch off and lock out before you work."),
                spotlight("class_0_gloves", "Insulating gloves in either hand stop the shock. Class 0 is "
                        + "good to 1 kV; Class 2 to 17 kV. Each save wears them a little."),
                spotlight("rcd", "On LV circuits, an RCD upstream cuts a shock to a jolt."))));
        e.add(new Entry("safety", "arc_flash", "Arc Flash", "kilovolt:arc_flash_hood", List.of(
                text("A short circuit in the air", "Cut into live MV gear, open a disconnector carrying "
                        + "load or close one out of step, and the fault current burns through the air as an "
                        + "arc: a blinding flash and a burst of heat that hurts everything nearby.$(br2)The "
                        + "bigger the grid behind it, the bigger the arc."),
                spotlight("arc_flash_hood", "Arc-rated clothing stops some of the heat: hood, jacket, "
                        + "trousers and boots together stop 8 cal/cm² (PPE category 2). The hood also "
                        + "saves your sight."))));
        e.add(new Entry("safety", "lockout", "Lockout", "kilovolt:lockout_padlock", List.of(
                spotlight("lockout_padlock", "Use it on an open breaker, isolator, RCD, fuse or frequency "
                        + "relay. Nothing closes it, not a person, not redstone, not a computer, until you "
                        + "take your padlock off (sneak-right-click with an empty hand)."))));
        e.add(new Entry("safety", "lightning", "Lightning", "kilovolt:surge_arrester", List.of(
                text("Strikes", "Lightning prefers the tallest pole, mast or insulator nearby. Its surge "
                        + "runs along the lines, trips protection, and on Hardcore destroys transformers and "
                        + "electronics."),
                spotlight("surge_arrester", "Place it touching a line's insulator or a transformer. It "
                        + "clamps the surge there."))));
        // -- automation
        e.add(new Entry("automation", "computercraft", "CC: Tweaked", "kilovolt:grid_monitor", List.of(
                text("Peripherals", "With CC: Tweaked, KiloVolt blocks are peripherals. Every one has "
                        + "$(l)read()$() (everything, as a table), $(l)getIsland()$() and "
                        + "$(l)getFrequency()$().$(br2)Types: grid_monitor, switchgear, power_plant, battery "
                        + "and kilovolt_node."),
                text("Commands", "$(l)switchgear$(): open(), close(), isClosed(), setSetpoint(hz), "
                        + "getSetpoints(). Only breakers and frequency relays have motors; the rest are "
                        + "hand-operated.$(br)$(l)power_plant$(): resetTrip().$(br)$(l)grid_monitor$(): "
                        + "setMode(name).$(br2)Commands return true, or false and the reason. Lockout and "
                        + "sync check still apply."))));
        e.add(new Entry("automation", "kubejs", "KubeJS", "minecraft:book", List.of(
                text("Events", "Server scripts can listen to $(l)KiloVoltEvents$(): protectionOperated, "
                        + "plantTripped, and the cancellable electricShock, arcFlash and lightningSurge."
                        + "$(br2)The $(l)KiloVoltScada$() binding reads blocks and operates switchgear, "
                        + "the same as a computer can."),
                text("Example", "KiloVoltEvents.protectionOperated(e => {$(br)  e.server.tell("
                        + "e.device + ' ' + e.cause)$(br)})$(br2)KiloVoltEvents.electricShock(e => {$(br)"
                        + "  e.damage = e.damage / 2$(br)})"))));
        return e;
    }

    // ---- language ---------------------------------------------------------------------------

    /** Adds every string in the book to the language file. */
    public static void addTranslations(BiConsumer<String, String> add) {
        add.accept(KEY + "name", "KiloVolt Field Guide");
        add.accept(KEY + "landing", "Everything an electrician needs: from a first circuit to a 132 kV grid, "
                + "and how to stay alive while building it.$(br2)Pick a chapter, or search.");
        for (Category c : CATEGORIES) {
            add.accept(KEY + "category." + c.id(), c.name());
            add.accept(KEY + "category." + c.id() + ".description", c.description());
        }
        for (Entry entry : entries()) {
            String base = KEY + entry.category() + "." + entry.id();
            add.accept(base, entry.name());
            for (int i = 0; i < entry.pages().size(); i++) {
                for (Map.Entry<String, Object> f : entry.pages().get(i).fields().entrySet()) {
                    if (translated(f.getKey())) {
                        add.accept(base + "." + i + "." + f.getKey(), (String) f.getValue());
                    }
                }
            }
        }
    }

    private static boolean translated(String field) {
        return field.equals("text") || field.equals("title");
    }

    // ---- output -----------------------------------------------------------------------------

    @Override
    public CompletableFuture<?> run(CachedOutput cache) {
        List<CompletableFuture<?>> writes = new ArrayList<>();
        Path data = output.getOutputFolder(PackOutput.Target.DATA_PACK).resolve(KiloVolt.MOD_ID)
                .resolve("patchouli_books").resolve(BOOK);
        Path assets = output.getOutputFolder(PackOutput.Target.RESOURCE_PACK).resolve(KiloVolt.MOD_ID)
                .resolve("patchouli_books").resolve(BOOK).resolve("en_us");

        JsonObject book = new JsonObject();
        book.addProperty("name", KEY + "name");
        book.addProperty("landing_text", KEY + "landing");
        book.addProperty("i18n", true);
        book.addProperty("use_resource_pack", true);
        book.addProperty("model", "patchouli:book_red");
        book.addProperty("book_texture", "patchouli:textures/gui/book_red.png");
        book.addProperty("creative_tab", "kilovolt:main");
        book.addProperty("show_progress", false);
        book.addProperty("version", 1);
        writes.add(DataProvider.saveStable(cache, book, data.resolve("book.json")));

        int sort = 0;
        for (Category c : CATEGORIES) {
            JsonObject json = new JsonObject();
            json.addProperty("name", KEY + "category." + c.id());
            json.addProperty("description", KEY + "category." + c.id() + ".description");
            json.addProperty("icon", c.icon());
            json.addProperty("sortnum", sort++);
            writes.add(DataProvider.saveStable(cache, json, assets.resolve("categories").resolve(c.id() + ".json")));
        }
        Map<String, StructureGuide> structures = new LinkedHashMap<>();
        for (StructureGuide s : StructureGuide.all()) {
            structures.put(s.id(), s);
        }
        Map<String, Integer> sorts = new LinkedHashMap<>();
        for (Entry entry : entries()) {
            String base = KEY + entry.category() + "." + entry.id();
            JsonObject json = new JsonObject();
            json.addProperty("name", base);
            json.addProperty("icon", entry.icon());
            json.addProperty("category", "kilovolt:" + entry.category());
            json.addProperty("sortnum", sorts.merge(entry.category(), 1, Integer::sum));
            JsonArray pages = new JsonArray();
            for (int i = 0; i < entry.pages().size(); i++) {
                Page page = entry.pages().get(i);
                JsonObject p = new JsonObject();
                p.addProperty("type", page.type());
                for (Map.Entry<String, Object> f : page.fields().entrySet()) {
                    if (f.getKey().equals("structure")) {
                        StructureGuide s = structures.get((String) f.getValue());
                        p.addProperty("name", base);
                        p.add("multiblock", multiblock(s));
                    } else if (translated(f.getKey())) {
                        p.addProperty(f.getKey(), base + "." + i + "." + f.getKey());
                    } else {
                        p.addProperty(f.getKey(), (String) f.getValue());
                    }
                }
                pages.add(p);
            }
            json.add("pages", pages);
            writes.add(DataProvider.saveStable(cache, json, assets.resolve("entries").resolve(entry.category())
                    .resolve(entry.id() + ".json")));
        }
        return CompletableFuture.allOf(writes.toArray(CompletableFuture[]::new));
    }

    /**
     * Patchouli's pattern: layers top first, rows north to south, characters west to east, {@code '0'} the
     * anchor, {@code '_'} anything. Ours are bottom first and front first; with the controller facing north
     * (the player looking north into it) the front row is the southern one, and left to right is west to east.
     */
    public static JsonObject multiblock(StructureGuide s) {
        JsonObject mapping = new JsonObject();
        Map<Character, Character> letters = new LinkedHashMap<>();
        letters.put('C', '0');
        mapping.addProperty("0", id(s.controller()) + "[facing=north]");
        char next = 'A';
        for (Map.Entry<Character, Block> k : s.key().entrySet()) {
            letters.put(k.getKey(), next);
            mapping.addProperty(String.valueOf(next), id(k.getValue()));
            next++;
        }
        letters.put(' ', '_');
        JsonArray pattern = new JsonArray();
        String[][] layers = s.layers();
        for (int y = layers.length - 1; y >= 0; y--) {
            JsonArray layer = new JsonArray();
            for (int z = s.depth() - 1; z >= 0; z--) {
                String row = z < layers[y].length ? layers[y][z] : "";
                StringBuilder out = new StringBuilder();
                for (int x = 0; x < s.width(); x++) {
                    out.append(x < row.length() ? letters.get(row.charAt(x)) : '_');
                }
                layer.add(out.toString());
            }
            pattern.add(layer);
        }
        JsonObject json = new JsonObject();
        json.add("mapping", mapping);
        json.add("pattern", pattern);
        return json;
    }

    private static String id(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).toString();
    }

    @Override
    public String getName() {
        return "KiloVolt guide book";
    }
}
