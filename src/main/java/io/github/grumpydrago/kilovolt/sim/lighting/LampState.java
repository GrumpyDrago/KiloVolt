package io.github.grumpydrago.kilovolt.sim.lighting;

/**
 * One lamp's running state, ticked with the voltage it sees: whether it is lit, how far a discharge lamp has
 * warmed up, and how long it must cool before it will strike again. After {@link #tick} read {@link #demand()}
 * (fraction of rated power to ask the grid for next tick), {@link #flux()} (fraction of rated light) and
 * {@link #started()} (it struck this tick, which wears a discharge lamp).
 */
public final class LampState {
    /** A sodium lamp's run-up from a dull red glow to full light, ticks (real ones take 3–5 minutes). */
    public static final int SODIUM_WARMUP_TICKS = 1200;
    /** How long a hot sodium lamp must cool after going out before it will restrike, ticks. */
    public static final int SODIUM_RESTRIKE_TICKS = 900;
    /** A glow starter's tries before a fluorescent tube strikes, ticks (the random part is added on top). */
    public static final int STARTER_TICKS = 16;
    /** Voltage a discharge lamp needs to strike. */
    public static final double STRIKE_VOLTS = 0.85;
    /** Ticks below the dropout voltage before an arc goes out (a flicker of a tick or two rides through). */
    public static final int DROPOUT_TICKS = 2;

    private boolean lit;
    private int warmTicks;
    private int coolTicks;
    private int strikeTicks;
    private int strikeDelay = -1;
    private int lowTicks;
    private double demand;
    private double flux;
    private boolean started;

    /**
     * Advances one tick.
     *
     * @param tech   the lamp's technology
     * @param v      supply voltage as a fraction of nominal; 0 when dead
     * @param on     whether the fitting is switched on (photocell, no bulb...)
     * @param random a uniform random number in [0, 1), for flicker and starter timing
     */
    public void tick(LampTechnology tech, double v, boolean on, double random) {
        started = false;
        if (coolTicks > 0) {
            coolTicks--;
        }
        if (!on) {
            if (lit && tech == LampTechnology.SODIUM) {
                coolTicks = SODIUM_RESTRIKE_TICKS;
            }
            reset();
            return;
        }
        switch (tech) {
            case FILAMENT, HALOGEN -> {
                lit = v > 0.05;
                demand = tech.power(Math.max(v, lit ? v : 1));
                flux = lit ? tech.flux(v) : 0;
            }
            case LED -> {
                // The driver drops out below 75 % and comes back above 80 %.
                lit = lit ? v >= LampTechnology.LED_DROPOUT : v >= LampTechnology.ARC_DROPOUT;
                demand = 1;
                flux = lit ? tech.flux(v) : 0;
            }
            case FLUORESCENT -> fluorescent(tech, v, random);
            case SODIUM -> sodium(tech, v);
        }
    }

    private void fluorescent(LampTechnology tech, double v, double random) {
        if (lit) {
            if (dropped(v)) {
                lit = false;
            } else {
                demand = tech.power(v);
                flux = tech.flux(v);
                return;
            }
        }
        if (v < STRIKE_VOLTS) {
            strikeTicks = 0;
            strikeDelay = -1;
            demand = 0;
            flux = 0;
            return;
        }
        // The starter heats the electrodes and kicks the tube: it flickers before it holds.
        if (strikeDelay < 0) {
            strikeDelay = STARTER_TICKS + (int) (random * 24);
        }
        if (++strikeTicks >= strikeDelay) {
            lit = true;
            started = true;
            strikeTicks = 0;
            strikeDelay = -1;
            demand = tech.power(v);
            flux = tech.flux(v);
        } else {
            demand = 0.6;
            flux = random < 0.3 ? 0.5 : 0;
        }
    }

    private void sodium(LampTechnology tech, double v) {
        if (lit && dropped(v)) {
            lit = false;
            coolTicks = SODIUM_RESTRIKE_TICKS;
        }
        if (!lit) {
            warmTicks = 0;
            if (v >= STRIKE_VOLTS && coolTicks == 0) {
                lit = true; // the ignitor strikes it
                started = true;
            } else {
                demand = 0;
                flux = 0;
                return;
            }
        }
        warmTicks = Math.min(SODIUM_WARMUP_TICKS, warmTicks + 1);
        double warm = warmTicks / (double) SODIUM_WARMUP_TICKS;
        demand = tech.power(v) * (0.6 + 0.4 * warm);
        flux = tech.flux(v) * (0.05 + 0.95 * warm * warm);
    }

    /** Counts ticks below the dropout voltage; true once the arc has gone out. */
    private boolean dropped(double v) {
        lowTicks = v < LampTechnology.ARC_DROPOUT ? lowTicks + 1 : 0;
        return lowTicks >= DROPOUT_TICKS;
    }

    private void reset() {
        lit = false;
        warmTicks = 0;
        strikeTicks = 0;
        strikeDelay = -1;
        lowTicks = 0;
        demand = 0;
        flux = 0;
    }

    /** Fraction of rated power to ask for. */
    public double demand() {
        return demand;
    }

    /** Fraction of rated light given. */
    public double flux() {
        return flux;
    }

    /** Whether the lamp struck this tick. */
    public boolean started() {
        return started;
    }

    public boolean lit() {
        return lit;
    }

    /** Ticks left before a hot sodium lamp will restrike (0 if it can). */
    public int coolTicks() {
        return coolTicks;
    }

    /** 0–1 through a sodium lamp's warm-up (1 for other lamps once lit). */
    public double warmth() {
        return warmTicks / (double) SODIUM_WARMUP_TICKS;
    }

    /** Puts the lamp out at once (bulb removed or burnt out). */
    public void extinguish() {
        reset();
    }

    /** For saving: ticks left to cool. */
    public void setCoolTicks(int ticks) {
        coolTicks = Math.max(0, ticks);
    }
}
