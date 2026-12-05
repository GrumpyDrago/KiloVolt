/**
 * KiloVolt's electrical simulation core.
 *
 * <p><b>Rules for this package (enforced by {@code SimPurityTest}):</b>
 * <ul>
 *   <li>Pure Java: never import {@code net.minecraft}, {@code net.neoforged} or {@code com.mojang}.</li>
 *   <li>SI units internally: volts, amps, ohms, watts, joules, metres (1 block = 1 m).</li>
 *   <li>Must be safe to run on the background solver thread: no access to world state.</li>
 * </ul>
 */
package io.github.grumpydrago.kilovolt.sim;
