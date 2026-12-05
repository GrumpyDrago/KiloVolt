# KiloVolt

Realistic electricity for Minecraft **NeoForge 1.21.1** — power stations, transmission lines, transformers,
distribution panels, breakers and batteries, with real voltage drop and losses. Delivers standard **FE**, so it
powers machines from any tech mod.

> Early development. See [PLAN.md](PLAN.md) for the roadmap and design decisions.

## Building
Requires JDK 21.

```
gradlew build                # compile + unit tests
gradlew runGameTestServer    # headless in-world tests
gradlew runClient            # play in a dev client (needs a GPU)
```

## Optional integrations
Jade · JEI · EMI
