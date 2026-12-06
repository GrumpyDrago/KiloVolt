package io.github.grumpydrago.kilovolt.grid;

/**
 * Per-tick durations over the last {@link #SIZE} ticks (5 seconds), for {@code /kilovolt stats}. Server thread
 * only.
 */
public final class TickWindow {
    public static final int SIZE = 100;
    private final long[] nanos = new long[SIZE];
    private int head;
    private int filled;

    public void add(long ns) {
        nanos[head] = ns;
        head = (head + 1) % SIZE;
        if (filled < SIZE) {
            filled++;
        }
    }

    public double averageMillis() {
        if (filled == 0) {
            return 0;
        }
        long sum = 0;
        for (int i = 0; i < filled; i++) {
            sum += nanos[i];
        }
        return sum / (double) filled / 1e6;
    }

    public double peakMillis() {
        long max = 0;
        for (int i = 0; i < filled; i++) {
            max = Math.max(max, nanos[i]);
        }
        return max / 1e6;
    }
}
