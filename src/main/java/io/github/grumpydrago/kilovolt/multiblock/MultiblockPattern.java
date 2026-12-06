package io.github.grumpydrago.kilovolt.multiblock;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * A fixed-shape multiblock, described as text layers (bottom first). Each layer is a list of rows from front to
 * back; each row lists blocks from the player's left to right, standing in front of the controller and looking
 * into the structure. {@code 'C'} marks the controller, {@code ' '} means "anything". The structure turns with
 * the controller's {@code FACING} (the direction the player looked when placing it).
 */
public final class MultiblockPattern {
    /** A required block: a predicate plus a name for "missing X at ..." messages. */
    public record Part(Predicate<BlockState> test, String description, @Nullable Block block) {
        public static Part of(Block block) {
            return new Part(s -> s.is(block), block.getDescriptionId(), block);
        }
    }

    /** Where every lettered block of a formed structure is. */
    public record Match(Map<Character, List<BlockPos>> parts) {
        public List<BlockPos> all(char key) {
            return parts.getOrDefault(key, List.of());
        }

        public @Nullable BlockPos first(char key) {
            List<BlockPos> list = all(key);
            return list.isEmpty() ? null : list.get(0);
        }
    }

    /** The first block that is wrong. */
    public record Mismatch(BlockPos pos, Part expected) {}

    private final String[][] layers;
    private final Map<Character, Part> key;
    private final int cx;
    private final int cy;
    private final int cz;

    /**
     * @param layers {@code layers[y][z]} is a row; char {@code x} of the row is one block
     * @param key    the part for each letter other than {@code 'C'} and {@code ' '}
     */
    public MultiblockPattern(String[][] layers, Map<Character, Part> key) {
        this.layers = layers;
        this.key = Map.copyOf(key);
        int[] c = null;
        for (int y = 0; y < layers.length; y++) {
            for (int z = 0; z < layers[y].length; z++) {
                for (int x = 0; x < layers[y][z].length(); x++) {
                    char ch = layers[y][z].charAt(x);
                    if (ch == 'C') {
                        if (c != null) {
                            throw new IllegalArgumentException("two controllers");
                        }
                        c = new int[] {x, y, z};
                    } else if (ch != ' ' && !key.containsKey(ch)) {
                        throw new IllegalArgumentException("no part for '" + ch + "'");
                    }
                }
            }
        }
        if (c == null) {
            throw new IllegalArgumentException("no controller");
        }
        cx = c[0];
        cy = c[1];
        cz = c[2];
    }

    /** {@code layers()[y][z]} is a row, bottom layer first, front row first. */
    public String[][] layers() {
        String[][] copy = new String[layers.length][];
        for (int y = 0; y < layers.length; y++) {
            copy[y] = layers[y].clone();
        }
        return copy;
    }

    public Map<Character, Part> key() {
        return key;
    }

    /** World position of pattern cell (x, y, z) for a controller at {@code controller} facing {@code facing}. */
    public BlockPos locate(BlockPos controller, Direction facing, int x, int y, int z) {
        Direction right = facing.getClockWise();
        return controller.relative(right, x - cx).above(y - cy).relative(facing, z - cz);
    }

    /** Checks the world. Returns the first mismatch, or null and fills {@code out} when the structure is whole. */
    public @Nullable Mismatch check(Level level, BlockPos controller, Direction facing, Match[] out) {
        Map<Character, List<BlockPos>> parts = new HashMap<>();
        for (int y = 0; y < layers.length; y++) {
            for (int z = 0; z < layers[y].length; z++) {
                String row = layers[y][z];
                for (int x = 0; x < row.length(); x++) {
                    char ch = row.charAt(x);
                    if (ch == ' ' || ch == 'C') {
                        continue;
                    }
                    BlockPos pos = locate(controller, facing, x, y, z);
                    Part part = key.get(ch);
                    if (!level.isLoaded(pos) || !part.test().test(level.getBlockState(pos))) {
                        return new Mismatch(pos, part);
                    }
                    parts.computeIfAbsent(ch, k -> new ArrayList<>()).add(pos.immutable());
                }
            }
        }
        out[0] = new Match(parts);
        return null;
    }

    /** Every cell to place for a preview / the screenshot scene: (position, letter). */
    public void forEachCell(BlockPos controller, Direction facing, CellConsumer consumer) {
        for (int y = 0; y < layers.length; y++) {
            for (int z = 0; z < layers[y].length; z++) {
                String row = layers[y][z];
                for (int x = 0; x < row.length(); x++) {
                    char ch = row.charAt(x);
                    if (ch != ' ' && ch != 'C') {
                        consumer.accept(locate(controller, facing, x, y, z), ch);
                    }
                }
            }
        }
    }

    @FunctionalInterface
    public interface CellConsumer {
        void accept(BlockPos pos, char letter);
    }
}
