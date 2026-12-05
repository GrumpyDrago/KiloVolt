package io.github.grumpydrago.kilovolt.sim.util;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;

class LongIntMapTest {
    @Test
    void behavesLikeHashMap() {
        LongIntMap map = new LongIntMap(2);
        Map<Long, Integer> reference = new HashMap<>();
        Random rnd = new Random(7);
        for (int i = 0; i < 10_000; i++) {
            long key = rnd.nextLong() >> rnd.nextInt(60);
            if (key == Long.MIN_VALUE) {
                continue;
            }
            map.put(key, i);
            reference.put(key, i);
        }
        assertEquals(reference.size(), map.size());
        reference.forEach((k, v) -> assertEquals(v, map.get(k)));
        assertEquals(-1, map.get(123456789012345L));
        assertEquals(-1, map.get(Long.MIN_VALUE));
    }

    @Test
    void reservedKeyRejected() {
        assertThrows(IllegalArgumentException.class, () -> new LongIntMap(4).put(Long.MIN_VALUE, 1));
    }
}
