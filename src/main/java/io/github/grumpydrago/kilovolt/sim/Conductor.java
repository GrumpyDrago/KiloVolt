package io.github.grumpydrago.kilovolt.sim;

/** Conductor metals and their resistivity at 20 °C. */
public enum Conductor {
    COPPER("Cu", 1.68e-8),
    ALUMINIUM("Al", 2.82e-8);

    private final String symbol;
    private final double resistivityOhmMetres;

    Conductor(String symbol, double resistivityOhmMetres) {
        this.symbol = symbol;
        this.resistivityOhmMetres = resistivityOhmMetres;
    }

    public String symbol() {
        return symbol;
    }

    public double resistivityOhmMetres() {
        return resistivityOhmMetres;
    }

    /** Resistance of one metre of conductor with the given cross-section in mm². */
    public double ohmsPerMetre(double crossSectionMm2) {
        return resistivityOhmMetres / (crossSectionMm2 * 1e-6);
    }
}
