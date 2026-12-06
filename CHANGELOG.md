# Changelog

## [Unreleased]

### Added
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

### Changed
- Recipes take common `c:` tags instead of vanilla items (copper and iron ingots, nuggets, redstone, glass,
  dyes, quartz, leather, obsidian, buckets, any wool, any stripped log), so other mods' materials work.
- New item tags accepted in recipes: `kilovolt:insulation` (dried kelp, or any mod's rubber / plastic),
  `kilovolt:reductants` (coal, charcoal, coke, coal dust), `kilovolt:silica` (quartz, quartz dust),
  `kilovolt:lithium` (lithium carbonate, other mods' lithium), `kilovolt:circuits` (our circuit board, or a
  `c:circuits/basic`). Electrical steel is tagged `c:ingots/electrical_steel` and lithium carbonate
  `c:dusts/lithium_carbonate`.
- The water intake takes any water (`c:water`) and can be filled with a bucket.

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
