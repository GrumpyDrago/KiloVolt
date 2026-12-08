# KiloVolt

Realistic electricity for Minecraft **NeoForge 1.21.1** — power stations, transmission lines, transformers,
distribution panels, breakers and batteries, with real voltage drop and losses. Delivers standard **FE**, so it
powers machines from any tech mod.

Simulates AC power, *But thats heavy on tick time! How?!* All power calculations run in there own SEPARATE background
Thread instead of on the main server thread so heavy power setups wont break or lag the server! The main thread
simply asks the background thread for the answer to the mods power calculations with only a 1 tick delay!

> Alpha (0.1.0). See [CHANGELOG.md](CHANGELOG.md) for what's in it.

## Current content
- **Light / Standard / Heavy LV Cable**: 16 A / 32 A / 100 A, with real resistance and voltage drop
- **Cable Tray / Cable Trench / Catwalk / Conduit**: run up to 4 (conduit 2) *independent* circuits through one
  block; right-click with cable to lay it in the lane you click, sneak-right-click with an empty hand to take
  out the cable you click. A route joins the run you lay it along and any route pointing at it, so runs turn
  corners and branch, while runs laid side by side or stacked stay separate circuits. Bundled cables are derated
  like the real thing.
- **Junction Box**: connects one slot of a route to ordinary cables and machines (right-click to pick the slot).
  It takes the class of the cable in that slot, so an MV slot breaks out to MV cable only.
- Cables only fit equipment rated for their voltage: an MV cable won't connect to an LV breaker, outlet or
  machine (it does to transformer primaries, MV switchgear and power-station terminals).
- **LV Wire Connector + LV Aerial Cable**: string overhead lines up to 32 blocks between connectors;
  **Utility Pole** to put them on. While stringing, a preview shows where the wire will hang and whether it
  fits (green) or not (red, with the reason). **Wire Cutters** take down the span you aim at and give the
  cable back; sneak-right-click a device with them to turn it
- **Circuit Breaker / Fuse**: real MCB (types B, C, D) and gG fuse trip curves; set the rating in hand
- **Machine upgrades** (Speed, Efficiency, Yield, Soft Starter, Power Factor Corrector) in two slots per machine;
  motor-driven machines draw an **inrush current** of 3–7× when they start, which can trip a B-type breaker
- **Power factor and three phases**: motors and arc furnaces draw reactive power, generators run out of vars and
  sag, and **LV / MV Capacitor Banks** correct it. LV loads sit on L1, L2 or L3 (balance them with a multimeter);
  an unbalanced cable overloads one phase and its neutral. Both can be turned off in the config
- **Distribution Board**: 4 breaker ways, each feeding one circuit of a cable tray / trench / conduit. Click a
  way to switch it, or the board's frame to open its screen (fit, remove and switch breakers, live currents).
  A breaker rated above the cable it feeds is flagged
- **Isolator Switch, Contactor** (redstone-controlled), **Energy Meter** (counts import and export separately)
- **Lighting**: a **Lamp**, **Light Fitting** (ceiling, wall or floor), **Fluorescent Batten**, **Floodlight**,
  **Street Light** (its own photocell) and **Emergency Light** (runs from its battery in a blackout), switched by a
  **Light Switch** or **Photocell Switch**. Fittings take lamps: carbon filament, incandescent, halogen and LED
  bulbs, fluorescent and LED tubes, and halogen, sodium and LED floodlight lamps. Each behaves like the real one:
  filament lamps dim on a long cable and burn out fast on overvoltage, fluorescent battens flicker as they strike and
  draw at 0.5 power factor, LEDs hold their light until the driver drops out, and sodium lamps take a minute to warm up
  and must cool before they relight after a dip. Lamps wear while lit (`bulbLifeScale`). Floodlights and street lights
  light where their beam lands
- **Fuel Cell** (10 kW alkaline): hydrogen in, electricity and water out, 45-60 % efficient; with the electrolyser it
  stores energy as hydrogen
- **Pole gear**: a **Pole-Mounted Recloser** (an MV breaker that closes again after 1 s, 5 s and 15 s, then locks out),
  a **Drop-Out Fuse** (the carrier drops when it blows) and a **Fault Passage Indicator** (shows red after a fault
  passed it), so a lightning strike on a line costs a blink rather than a blackout
- **Drilling Rig**: a 15 kW three-phase machine that drills out a square under it down to bedrock (quarry or
  ores-only), with steel or diamond drill bits, upgrades and motor inrush
- **Transformers**: Pole-Mount and Pad-Mount (11 kV / 230 V, 50 kVA and 500 kVA, off-circuit taps ±5 %) and the
  substation **Power Transformer** (132 kV / 11 kV, 30 MVA, automatic on-load tap changer). They work both
  ways: feed the low side to step up
- **MV Cable**, **MV / HV Overhead Lines** on **MV Pin Insulators** and **HV Insulator Strings** (spans up to
  48 / 64 blocks, with clearance rules: keep trees and buildings away from bare conductors)
- **MV / HV Circuit Breakers** (adjustable overcurrent relay) and **Disconnectors** for substations;
  **Lattice Mast** and **Tower Cross-Arm** to build transmission towers
- **Batteries**: Lead-Acid, Nickel-Iron and LiFePO₄ modules with real charge rates, efficiency and ageing;
  stack them into a rack
- **Hybrid Inverter** (charges from the grid, takes over in a blackout), **Grid-Tie Inverter** (exports
  battery power; never islands), **UPS** and **Automatic Transfer Switch** for backup supplies
- **Solar Panels** with a **Solar Inverter** (grid-tie) or **MPPT Charge Controller** (straight into a battery
  rack); output follows the sun and the weather
- **Small Wind Turbine** (more wind up high and in storms), **Micro-Hydro Turbine** (power from the water
  column above it), **Geothermal Generator** (lava), **Biomass Generator** (burns furnace fuel, runs an
  island on its own), **Diesel Generator** (20 kW from any mod's liquid fuel: diesel, biodiesel, gasoline,
  ethanol...)
- Off-grid: a hybrid inverter forming the grid soaks up surplus solar and wind into its batteries
- **Power stations** (multiblocks, 11 kV output): a 1 MW coal / biomass / oil **Steam Plant** (raises steam, needs
  feed water; its firebox also burns liquid fuel, crude oil and creosote included), **Hydro Plant** (head from the water above it), **Pumped Storage**, a 2 MW **Wind Turbine** on
  a tower, a 1.5 MW **Gas Turbine** (engine fuels or hydrogen; full power 15 s after a start, so it covers
  sudden demand), and a **Battery Energy Storage System** (2 MW, 40 kWh per rack). Right-click an unbuilt
  controller to see ghost blocks of what's missing and where it goes (red where something is in the way)
- **Grid frequency**: generators have inertia and governors, so a big load step dips the frequency and an
  overloaded island sags until something gives. **Under-Frequency Relays** (LV / MV) shed feeders in stages
  and restore them once the frequency recovers; steam and hydro plants trip below 47.5 Hz and need a reset.
  Steam plants need **station supply** to light up (black start them from hydro, a battery or a gen set).
  Circuit breakers **sync-check** before tying two live islands together
- **Hazards** (scaled by the realism preset): touching live bare MV / HV lines and insulators, or cutting into
  live gear, electrocutes; **arc flash** when you open a disconnector on load, close out of phase or cut into
  live MV / HV gear. Protect yourself with **Insulating Gloves** (Class 0 / 2), **arc-rated clothing**, an
  **RCD** on LV circuits, and a **Lockout Padlock** on the switch you're working behind. **Lightning** strikes
  the tallest pole or mast nearby and the surge trips protection down the line, unless a **Surge Arrester**
  clamps it
- **Grid Monitor**: island summary (frequency, generation, reserve, demand) and a comparator output for
  frequency, loading, reserve or alarm
- Wire something to a higher voltage than it's rated for and its insulation **flashes over**
- Overloaded cables and transformers without protection **burn out** (configurable realism preset)
- **Ores and refining**: bauxite, galena (lead), nickel, spodumene (lithium) and rock salt ores. An **Electric
  Arc Furnace** (20 kW) makes silicon, steel, electrical steel and calcium carbide; an **Electrolytic Cell**
  (20 kW) makes aluminium and electrowins copper and nickel. All machines run on grid power and slow down on a
  weak supply; right-click with an empty hand for their screen
- **Processing machines** (LV unless marked): **Jaw Crusher** and **Froth Flotation Cell** (ore processing,
  2.25 ingots per raw ore, with gold and sulfur byproducts), **Induction Furnace** (any furnace recipe, plus
  rubber and quicklime), **Wire Drawing Machine**, **Rolling Mill** (sheet, laminations), **Coil Winder**,
  **Cable Extruder** (the only source of MV cable), **Hydrogen Electrolyser**, **Wafer Saw**, **PCB Etcher**,
  **Battery Assembler**, and on 11 kV the **Chlor-Alkali Cell**, **Polymer Reactor** (PVC) and **Crystal
  Puller**. An **Electric Pump** supplies water. Machines with tanks take buckets and pipes and push their
  fluid output into the next tank. A 1 MW **Large Arc Furnace** multiblock runs arc-furnace recipes 16 at a time
- **Insulation**: dried kelp still makes LV cable by hand; rubber (dandelion latex + sulfur) and PVC (carbide +
  chlorine) make more of it in the extruder
- **Tech tree**: LV gear is vanilla copper and iron; electronics need silicon circuit boards, transformers and
  generators need copper coils and transformer cores, towers need steel and casings steel sheet, MV/HV
  conductors need aluminium wire, and batteries need lead, nickel or lithium. Nothing at 11 kV is needed to
  build an 11 kV supply (a GameTest checks every item is reachable in survival). Recipes take common `c:` tags (ingots, nuggets, dusts, gems,
  glass, dyes...), so other mods' materials work: any mod's rubber or plastic insulates cables, coke and coal
  dust work as carbon, and other mods' lead / nickel / aluminium / steel dusts smelt into ingots
- **Liquid fuels** come from the `kilovolt:liquid_fuels` data map, keyed by fluid tags (`c:diesel`, `c:ethanol`,
  `c:crude_oil`...), so any mod's fuels burn; pack makers can change heat values or add fluids with a datapack
- **Advancements** from your first cable to black-starting a power station
- **FE Outlet**: turns grid power into Forge Energy for any mod's machines (up to 7.36 kW)
- **Resistive Heater**: test load; right-click to change power (0.5–5 kW)
- **Multimeter**: right-click any KiloVolt block for voltage, current, load and grid totals; while held, it
  shows a live readout of whatever you look at
- **Comparators** read generators and power stations (output), batteries, UPSs and storage (charge), machines
  (progress) and transfer switches (on backup)
- Creative: **Creative Generator** (230 V, 1 MW), **FE Load Bank** (FE sink that shows what it receives)
- Jade shows live readings; sneak for the whole-grid summary
- Client options (Mods → KiloVolt → Config): wire render distance, the multimeter readout and the wire preview

## Servers and multiplayer
- Cables, lines, switchgear and transformers stay in the grid when their chunks unload, and the network is
  saved with the world: a line through chunks nobody is near still carries power, also after a restart.
  Generators and machines only run while their chunk is loaded. Breakers, fuses and board ways in unloaded
  chunks still trip (the grid watches them in their place), and overloaded equipment there still burns out:
  it drops out of the grid at once and is destroyed when its chunk next loads.
- Overhead wires are only sent to players near them.
- Formed power stations keep their chunks loaded so they keep generating (`chunkLoadPowerStations` in
  `serverconfig/kilovolt-server.toml`).
- The solver runs on a background thread (one per dimension). `/kilovolt stats` (operators) shows
  KiloVolt's load over the last 5 seconds in two parts:
  - **Server thread**: grid upkeep plus KiloVolt's block entities, as ms per tick (average and worst) and
    as a share of the 50 ms tick budget. This is the only part that costs TPS.
  - **Solver threads**: time per solve, solves per second and how busy each thread is. These run beside
    the server. If one is nearly always busy, power readings update late, but TPS doesn't drop.

  It also shows each dimension's grid size.
- Other options in the same file: `fePerJoule` (FE value of power), `fuelEnergyScale` (how much heat fuel
  gives: 1.0 is the real heating value, where a coal is 24 MJ; the default 0.05 brings fuel in line with other
  mods, about 360k FE per coal from a biomass set), `solverIntervalTicks`, `threadedSolver` and `realism`
  (casual / standard / hardcore).

## Building
Requires JDK 21.

```
gradlew build                # compile + unit tests
gradlew runGameTestServer    # headless in-world tests
gradlew runClient            # play in a dev client
gradlew runScreenshots       # build a test scene, screenshot it, quit (run-screenshots/screenshots)
```

No GPU? Point `mesaDir` in `~/.gradle/gradle.properties` at Mesa's x64 folder
([mesa-dist-win](https://github.com/pal1000/mesa-dist-win)) to render on the CPU: `runClient` and
`runScreenshots` then preload Mesa's `opengl32.dll` through a dev-only Java agent (`src/softgl`). Expect
15-40 FPS, enough for checking things.

## Optional integrations
- **Jade**: live readings on hover
- **JEI / EMI**: a 3D page for each power station (blocks needed, what it does), the cable chart, every
  machine's recipes (fluids, byproduct chances), and every liquid fuel (from any mod) with its heat and diesel-set runtime
- **Patchouli**: the *KiloVolt Field Guide* (book + copper ingot), with in-world previews of every power station
- **CC: Tweaked**: KiloVolt blocks are peripherals, for SCADA:
  ```lua
  local mon = peripheral.find("grid_monitor")
  print(mon.getFrequency(), mon.getIsland().reserveWatts)
  local cb = peripheral.wrap("left")          -- a circuit breaker
  local ok, why = cb.close()                  -- refused if locked out or out of sync
  ```
- **KubeJS**: `KiloVoltEvents` and the `KiloVoltScada` binding in server scripts:
  ```js
  KiloVoltEvents.protectionOperated(e => e.server.tell(`${e.device} ${e.cause} at ${e.amps.toFixed(0)} A`))
  KiloVoltEvents.electricShock(e => { if (e.player && e.player.creative) e.cancel() })
  ```
  and recipe schemas for every machine (result, ingredients, energy in joules; then optional extras):
  ```js
  ServerEvents.recipes(e => {
    e.recipes.kilovolt.crushing('2x kilovolt:crushed_iron_ore', ['minecraft:raw_iron'], 40000)
      .byproduct({item: 'minecraft:flint', chance: 0.25})
    e.recipes.kilovolt.water_electrolysis('', [], 200000)
      .fluid(Fluid.of('minecraft:water', 500)).fluidResult(Fluid.of('kilovolt:hydrogen', 500))
  })
  ```
- Other mods: listen to `io.github.grumpydrago.kilovolt.api.event.*` on the NeoForge bus, or use
  `io.github.grumpydrago.kilovolt.api.Scada`
