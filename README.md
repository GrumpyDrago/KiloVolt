# KiloVolt

Realistic electricity for Minecraft **NeoForge 1.21.1** — power stations, transmission lines, transformers,
distribution panels, breakers and batteries, with real voltage drop and losses. Delivers standard **FE**, so it
powers machines from any tech mod.

> Early development. See [PLAN.md](PLAN.md) for the roadmap and design decisions.

## Current content (early alpha)
- **Light / Standard / Heavy LV Cable**: 16 A / 32 A / 100 A, with real resistance and voltage drop
- **Cable Tray / Cable Trench / Catwalk / Conduit**: run up to 4 (conduit 2) *independent* circuits through one
  block; right-click with cable to lay it. Bundled cables are derated like the real thing.
- **Junction Box**: connects one slot of a route to ordinary cables and machines (right-click to pick the slot)
- **LV Wire Connector + LV Aerial Cable**: string overhead lines up to 32 blocks between connectors;
  **Utility Pole** to put them on
- **Circuit Breaker / Fuse**: real MCB (types B, C, D) and gG fuse trip curves; set the rating in hand
- **Distribution Board**: 4 breaker ways, each feeding one circuit of a cable tray / trench / conduit
- **Isolator Switch, Contactor** (redstone-controlled), **Energy Meter**, **Lamp**
- Overloaded cables without protection **burn out** (configurable realism preset)
- **FE Outlet**: turns grid power into Forge Energy for any mod's machines (up to 7.36 kW)
- **Resistive Heater**: test load; right-click to change power (0.5–5 kW)
- **Multimeter**: right-click any KiloVolt block for voltage, current, load and grid totals
- Creative: **Creative Generator** (230 V, 1 MW), **FE Load Bank** (FE sink that shows what it receives)
- Jade shows live readings; sneak for the whole-grid summary

## Building
Requires JDK 21.

```
gradlew build                # compile + unit tests
gradlew runGameTestServer    # headless in-world tests
gradlew runClient            # play in a dev client
gradlew runScreenshots       # build a test scene, screenshot it, quit (run-screenshots/screenshots)
```

No GPU? Point `mesaDir` in `~/.gradle/gradle.properties` at Mesa's x64 folder
([mesa-dist-win](https://github.com/pal1000/mesa-dist-win)) to render on the CPU. See PLAN.md, "Testing".

## Optional integrations
Jade · JEI · EMI
