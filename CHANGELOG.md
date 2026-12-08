# Changelog

## [Unreleased]

### Changed
- **New realistic block models** for almost every machine, generator, grid device, switchgear, storage block,
  casing, port, ore and metal block, modelled in Blender (scripts in `blender/`) and loaded as OBJ models.
  Moving parts animate while the block runs: generator fans and flywheels, wind rotors, turbine couplings,
  pump and agitator couplings, crusher jaws, mill rolls, wire-drawing and winding drums, saw guides, conveyor
  rollers, gantries, crust breakers, cooling fans, the energy meter disc and the creative generator's gyroscope.
  Glowing parts (fireboxes, arcs, melts, lamps, screens) light up. Ores keep a blocky, vanilla-textured look
  with raised mineral grains; metal blocks are strapped ingot, cathode and billet bundles.
- Modelled blocks no longer hide the faces of the blocks next to them.
- **Cables lie against a surface**: the floor, a wall or the ceiling, whichever face you click when placing one
  (clicking another cable carries on along its surface). Where a run meets a cable on another surface it bends
  into the corner, so cables can climb walls and cross ceilings. They're drawn as laid, printed jackets (flat for
  twin-and-earth) and their hitboxes follow the cable. Existing cables lie on the floor.
- **Cables run into devices**: where a cable meets a device it reaches the device's actual surface, turns up to
  its entry point and ends in a cable gland (nylon for light cables, brass for heavy and MV), or goes straight into
  the junction box's glands and the FE outlet's sockets.
- **Cable trays and catwalks** use the new models: ladder rungs (always across the cables, at turns too), side
  rails and posts, a grating deck, and modelled cables in each lane.
- **Formed power stations are drawn as one machine**: once a gas turbine, steam plant, hydro plant, pumped-storage
  plant or large arc furnace forms, its controller draws the whole machine (with its moving parts) and the casings, ports and
  terminals are hidden. They still work as before (ports take fuel, the terminal connects) and come back when the
  station is broken.
- **Plant controllers** have their own models: each matches its station's casing, with a control panel on the
  front (screens, gauges, a sight glass, the pump/generate selector, electrode bars) and an amber "not ready" lamp.
  The pumped-storage plant forms into a vertical-shaft pump-turbine under a motor-generator.

### Added
- **Fuel Cell**: a 10 kW alkaline fuel cell. Hydrogen (bucket or pipe, any `c:hydrogen`) and air make electricity
  and water, which it pushes into any tank or pipe beside it. 60 % efficient at light load, 45 % at full load, so
  electrolyser + fuel cell returns about 37 % of the energy (a gas turbine about 22 %). Grid-forming through its
  inverter; a cold stack gives a fifth of its rating and warms up over 30 s. Redstone stops it.
- **Pole-Mounted Recloser**: an MV breaker with an overcurrent relay that closes again by itself after a trip
  (overload or lightning surge) after 1 s, 5 s and 15 s, and locks out on a fourth trip within its 60 s reset time.
  Sneak-right-click sets the relay; it takes a lockout padlock.
- **Drop-Out Fuse**: an MV fuse cutout. The carrier drops when the link blows; re-fuse it with a fuse. Opening it
  under load draws an arc.
- **Fault Passage Indicator**: clip it to an insulator or cable. It latches red (comparator 15) when current over its
  setting (10-800 A) is followed by the line going dead, and resets after a minute back on.
- Light switches, photocell switches, reclosers and drop-out fuses have tooltips.
- **Lighting**: the Lamp now takes a bulb, and there are new fittings: a **Light Fitting** (mounts on the face you
  click: ceiling, wall or floor), a **Fluorescent Batten**, a **Floodlight** (aims where you face; right-click tilts
  it) and a **Street Light** (on the side of a pole, switched by its own photocell), plus an **Emergency Light** that
  lights from its own battery for 30 minutes when the supply fails.
- **Lamps**: carbon filament, incandescent, halogen and LED bulbs; fluorescent and LED tubes; halogen floodlight,
  sodium and LED module lamps. Each behaves electrically like the real thing:
  - filament lamps draw about V^1.6, give light as V^3.4 (a lamp at the end of a long cable glows dimmer) and wear as
    V^13 (5 % overvoltage halves their life);
  - fluorescent tubes flicker while the starter strikes them, draw at 0.5 power factor on their magnetic ballast
    (a Power Factor Corrector in the batten brings it to 0.92) and go out below 80 % voltage;
  - LEDs are constant power, with full light down to 75 % voltage;
  - sodium lamps warm up over a minute, and after a dip must cool for 45 s before they restrike.
  Lamps wear while lit (rated life in lit in-game hours; `bulbLifeScale` in the server config, 0 = never) and burn
  out. A lit filament lamp burns a bare hand that takes it out. The fitting's light level follows the lamp's actual
  output, and floodlights and street lights also light the spot their beam lands on.
- **Light Switch** and **Photocell Switch**: in-line switches for lighting circuits (the photocell closes at dusk).
- **Drilling Rig**: a 15 kW, 400 V three-phase machine that drills out a square (1×1 to 9×9, `drillMaxSize`) under it,
  layer by layer, down to bedrock. Each block takes energy by its hardness. Quarry mode takes everything; ores-only
  mode bores through rock for 15 % of the energy and takes only ores. It leaves liquids and blocks with contents
  alone and asks protection mods before it breaks a block. **Steel and diamond drill bits** wear out and set what it
  can cut. Two upgrade slots (speed, efficiency, soft starter, power factor corrector); the motor starts direct on
  line at 6× its current. Spoil goes to a container or pipe beside or above it; redstone stops it.
- **Power factor**: the grid is solved as AC with reactive power. Motors draw at about 0.8 power factor, the arc
  furnaces at 0.75, rectifier cells at 0.9, heaters at 1 (each machine's tooltip says), so they take more current
  than their watts need. Cables, overhead lines and transformers have reactance, so vars drop more voltage than
  watts. Generators can supply about 0.75× their rating in vars; past that their voltage sags (up to 20 %).
- **Capacitor Banks** (LV: 4 × 10 kvar; MV: 4 × 500 kvar): supply vars locally. Automatic by default (switches
  in what its island needs every second), or a fixed number of steps; redstone switches them out.
- **Power Factor Corrector** upgrade: the machine draws at 0.95 power factor.
- **Three phases**: LV consumers sit on L1, L2 or L3 (rotating along a row; sneak-use a multimeter to move one).
  Machines over 7.4 kW and all 11 kV equipment are three-phase and draw a third from each. An unbalanced cable
  overloads its busy phase and carries the difference in its neutral (which can overheat it); a transformer
  gives a third of its rating to each phase. MV and HV lines carry the balanced equivalent.
- Readouts (multimeter, Jade): L1/L2/L3/N current in a cable, a consumer's phase, reactive power and power
  factor; the grid monitor and detailed multimeter show the grid's power factor and warn when generators run out
  of vars.
- Config: `powerFactor` and `threePhase` (both on by default) turn either model off.
- **Machine upgrades**: every single-block machine has two upgrade slots (a tab on the right of its screen, or
  use the upgrade on the machine). **Speed** (1.5× power, 1.1× energy per item), **Efficiency** (0.75× power,
  0.8× energy), **Yield** (1.5× byproduct chance) and **Soft Starter**; two of a kind stack. Dropped when the
  machine is broken.
- **Inrush current**: motor-driven machines (jaw crusher 6×, rolling mill 7×, wire drawer and cable extruder 5×,
  flotation cell, coil winder and wafer saw 4×, battery assembler 3×) and the electric pump (5×) draw that many
  times their running current when they start, dying away over about a second. A B-type breaker can trip on it
  (as in real life): use a C-type, a bigger breaker, or a soft starter (holds the start to 2×). A motor that has
  been without power for over half a second starts again from rest. The machine tooltip gives the multiple.
- **KubeJS recipe schemas** for every machine: `event.recipes.kilovolt.crushing(result, ingredients, joules)`,
  with `.fluid(...)`, `.fluidResult(...)`, `.byproduct({item, chance})` and `.fuelScaled(true)`.
- **Processing machines**: Jaw Crusher, Induction Furnace, Wire Drawing Machine, Froth Flotation Cell, Rolling
  Mill, Coil Winder, Cable Extruder, Hydrogen Electrolyser, Wafer Saw, PCB Etcher and Battery Assembler (LV), and
  Chlor-Alkali Cell, Polymer Reactor and Crystal Puller (11 kV, fed by MV cable). Machines can have an input and
  output tank (buckets, pipes; output is pushed into neighbouring tanks) and a chance byproduct.
- **Electric Pump**: 2 kW, pumps 100 mB/t from a water source block underneath without draining it.
- **Gas Turbine** power station: 1.5 MW at 11 kV, grid-forming, 33 % efficient, burns engine fuels (or hydrogen)
  from its fuel intake, full output 15 s after a start; needs station supply for a cold start.
- **Large Arc Furnace** multiblock: 1 MW on 11 kV through its furnace transformer, runs arc-furnace recipes 16 at
  a time for 20 % less energy each; loaded and opened at the controller.
- **Hydrogen** and **chlorine** gases (tanks, pipes and buckets only), tagged `c:hydrogen` / `c:chlorine`;
  hydrogen, natural gas and methane are engine fuels.
- **Rock salt ore** (stone, Y 0–64) and new materials: crushed ores, concentrates, sulfur, salt, quicklime,
  calcium carbide, caustic soda, latex, rubber, PVC, copper and aluminium wire, steel/copper/aluminium/lead
  sheet, laminations, transformer cores, silicon boules and wafers, solar cells, advanced circuit boards, LFP
  cells. New tags: `kilovolt:rubber`, `kilovolt:pvc`, `kilovolt:sulfur`, `kilovolt:limestone`,
  `kilovolt:advanced_circuits`, `c:wires/*`, `c:plates/*`, `c:dusts/salt`, `c:dusts/sulfur`, `c:ores/salt`.
- JEI and EMI pages for every machine (fluids and byproduct chances shown); the induction furnace is a catalyst
  for smelting and the large arc furnace for arc-furnace recipes. Guide book pages and advancements for the new
  machines.
- A GameTest that walks every recipe from vanilla items and checks each KiloVolt item can be made in survival,
  and that the 11 kV supply never needs an 11 kV machine first.
- **Diesel Generator**: a 20 kW grid-forming gen set that burns liquid fuel from any mod (diesel, biodiesel,
  gasoline, kerosene, ethanol, plant oil...). 10 B tank, filled by bucket or pipe (pipes can't drain it); keeps
  its fuel when picked up.
- **Liquid fuels data map** `kilovolt:liquid_fuels`: heat per bucket and whether an engine can run on it, keyed
  by common fluid tags (`c:diesel`, `c:ethanol`, `c:crude_oil`, `c:creosote`...). Datapacks can change or add
  entries.
- The steam plant's **Firebox Hatch** has a 16 B liquid-fuel tank: oil, diesel, creosote and other boiler fuels
  by bucket or pipe. Solid fuel is burnt first.
- Recipes for other mods' **lead, nickel, aluminium and steel dusts** (smelting and blasting), and steel from
  iron dust in the arc furnace. They only load when some mod adds those dusts.
- **JEI / EMI Liquid Fuels page**: every fluid in the liquid-fuels data map, with its heat per bucket, what a
  bucket makes in the diesel set and how long it runs it; boiler-only fuels are marked. Diesel generator and
  firebox hatch are its catalysts.
- Energy meters count **export** (power flowing back from the load side) separately from energy used; SCADA
  gets `exportWh`.

### Changed
- Recipes take common `c:` tags instead of vanilla items (copper and iron ingots, nuggets, redstone, glass,
  dyes, quartz, leather, obsidian, buckets, any wool, any stripped log), so other mods' materials work.
- New item tags accepted in recipes: `kilovolt:insulation` (dried kelp, or any mod's rubber / plastic),
  `kilovolt:reductants` (coal, charcoal, coke, coal dust), `kilovolt:silica` (quartz, quartz dust),
  `kilovolt:lithium` (lithium carbonate, other mods' lithium), `kilovolt:circuits` (our circuit board, or a
  `c:circuits/basic`). Electrical steel is tagged `c:ingots/electrical_steel` and lithium carbonate
  `c:dusts/lithium_carbonate`.
- The water intake takes any water (`c:water`) and can be filled with a bucket.
- Cables only connect to equipment of their voltage class or higher: an MV cable no longer joins (or draws an
  arm to) LV breakers, outlets, generators and machines. Cables of different classes touching still connect, and
  an LV one on live MV still flashes over.
- Junction boxes take the class of the cable in the slot they tap, so MV route slots can be broken out to MV
  cable.

- **Fuel energy scale** (`fuelEnergyScale` server config, default 0.05): fuel gives 1/20 of its real heating
  value, so a coal is about 360k FE from a biomass set instead of 7.2 M, in line with other mods. Renewables and
  storage are unchanged. Generators and boilers burn fuel 20× faster for the same power; 1.0 restores real values.
- Electric machines cost more: the arc furnace now draws 20 kW (87 A, still heavy LV cable) and recipes take
  about three times the energy (steel 240 kJ, silicon 360 kJ, aluminium 800 kJ, copper/nickel 300 kJ).
- **BESS racks** hold 40 kWh (eight LFP modules' worth) instead of 100 kWh, and are made in the battery
  assembler from 32 LFP cells and an advanced circuit. Existing racks shrink to 40 kWh.
- **Recipes reworked around the machines**: MV cable comes only from the cable extruder; LFP modules from the
  battery assembler; MV/HV overhead lines use aluminium wire; transformers use transformer cores; casings use
  steel sheet; the BESS controller needs advanced circuits; Class 2 gloves need rubber. Hand recipes for LV
  cable (kelp), copper coils, circuit boards, solar panels, and lead-acid and nickel-iron batteries stay, so
  nothing early depends on a machine; the machines make more from the same metal.

### Fixed
- Distribution board MCBs now post the protection event when they trip, trip in lightning surges like other
  breakers, and refuse to close between two live islands that are out of step.
- Closing a fuse between two out-of-step live islands draws an arc, as with an isolator.
- Two inverters (or an inverter and a charge controller) on the same batteries share each module's charge and
  discharge rating instead of each getting all of it.
- The UPS's load readout no longer includes its own battery charging.

## [0.1.0] - first alpha

KiloVolt is realistic electricity for NeoForge 1.21.1: power flows from generators through cables,
transformers and switchgear to whatever uses it, with real voltage drop, losses, grid frequency and
protection, and comes out as standard FE for any mod's machines.

This is an alpha. Worlds made with 0.1.0 are meant to keep working in later versions (saved grid data is
versioned), but balance and recipes will change.

### Content
- **Cables**: light, standard and heavy LV, and MV, with real resistance, current ratings and voltage drop.
  Cable trays, trenches, catwalks and conduit carry several independent circuits in one block.
- **Overhead lines**: LV aerial cable, MV and HV lines on poles, pin insulators, insulator strings and
  lattice towers, with span and clearance rules.
- **Protection and switching**: circuit breakers (B, C, D curves), fuses, RCDs, isolators, contactors,
  energy meters, distribution boards, MV/HV breakers and disconnectors, and under-frequency relays.
- **Transformers**: pole-mount and pad-mount (11 kV / 230 V) and a 132 kV / 11 kV power transformer with an
  automatic tap changer.
- **Storage and backup**: lead-acid, nickel-iron and LiFePO₄ batteries, hybrid and grid-tie inverters, UPS
  and automatic transfer switch.
- **Small generation**: solar panels with inverters or MPPT controllers, wind, micro-hydro, geothermal and
  biomass generators.
- **Power stations** (multiblocks at 11 kV): steam, hydro, pumped storage, a 2 MW wind turbine and a
  battery energy storage system.
- **Grid behaviour**: frequency and inertia, governors, load shedding, black starts and sync checks.
- **Hazards**: electrocution, arc flash, lightning surges and flashover, with insulating gloves, arc-rated
  clothing, surge arresters and lockout padlocks. A realism preset (casual / standard / hardcore) sets how
  harsh this is.
- **Ores and refining**: bauxite, galena, nickel and spodumene; an electric arc furnace and an electrolytic
  cell; a tech tree from vanilla copper to aluminium HV lines. Metals use `c:` tags.
- **Advancements**, and the *KiloVolt Field Guide* (with Patchouli).
- **FE Outlet** to power other mods' machines; the multimeter, Jade readouts and a grid monitor to see
  what's going on.

### Tools and quality of life
- **Wire Cutters** take down the overhead span you aim at and give the cable back (careful with live ones).
- Stringing a wire shows where it will hang and whether it fits, with the reason when it doesn't.
- Holding a multimeter shows a live readout of what you're looking at.
- Screens for the arc furnace, electrolytic cell and distribution board.
- Right-clicking an unbuilt power station's controller shows ghost blocks of the missing parts.
- Comparators read generators, power stations, batteries, storage, machines and transfer switches.
- Breakers and board ways rated above the cable they feed are flagged when placed and in their readouts.
- Cable trays, catwalks and conduit join into corners, T-junctions and crossings; you pick which cable to
  take out by clicking it. Runs laid side by side or stacked stay separate circuits.
- Sneak-right-click a device with wire cutters to turn it (no need to break and re-place it).
- Client options: wire render distance, the multimeter readout and the wire preview.

### Integrations (all optional)
Jade, JEI, EMI, Patchouli, CC: Tweaked (SCADA peripherals) and KubeJS (events and a SCADA binding).

### Multiplayer and servers
- Cables, lines, switchgear and transformers keep working when nobody is near them: their chunks can
  unload and the network still carries power. The network is saved with the world, so this holds after a
  restart too.
- Formed power stations keep their own chunks loaded, so they keep generating with nobody nearby. Turn this
  off with `chunkLoadPowerStations = false` in `kilovolt-server.toml`.
- The electrical solver runs on its own thread. `/kilovolt stats` (operators) shows each dimension's grid
  size and KiloVolt's load. The load is split into server-thread time, which is what affects TPS, and
  solver-thread time, which runs beside the server.
- Breakers, fuses and board ways in unloaded chunks still trip, and overloaded equipment there still burns
  out (it drops out of the grid at once and is destroyed when its chunk next loads).
- Overhead wires are only sent to players near them.
- Small generators (solar, wind, biomass...) and machines only run while their chunk is loaded.

### Known limitations
- No Create integration yet.
- No liquid fuels yet, so no gas turbine or diesel generator.
- Placeholder art.
