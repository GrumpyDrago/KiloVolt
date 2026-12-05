package io.github.grumpydrago.kilovolt.sim;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Keeps the simulation core free of Minecraft/NeoForge code, so it stays unit-testable
 * and safe to run on the background solver thread.
 */
class SimPurityTest {
    private static final Path SIM_DIR = Path.of("src/main/java/io/github/grumpydrago/kilovolt/sim");
    private static final List<String> FORBIDDEN = List.of("net.minecraft", "net.neoforged", "com.mojang");

    @Test
    void simPackageHasNoGameImports() throws IOException {
        assertTrue(Files.isDirectory(SIM_DIR), "sim source dir not found: " + SIM_DIR.toAbsolutePath());
        List<String> violations = new ArrayList<>();
        try (Stream<Path> files = Files.walk(SIM_DIR)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                List<String> lines = Files.readAllLines(file);
                for (int i = 0; i < lines.size(); i++) {
                    String line = lines.get(i).trim();
                    if (line.startsWith("import ") && FORBIDDEN.stream().anyMatch(line::contains)) {
                        violations.add(SIM_DIR.relativize(file) + ":" + (i + 1) + "  " + line);
                    }
                }
            }
        }
        assertTrue(violations.isEmpty(), "sim/ must stay pure Java:\n" + String.join("\n", violations));
    }
}
