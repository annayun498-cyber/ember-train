package com.embertrain.domain;

import java.util.ArrayList;
import java.util.List;

/**
 * Deterministic PRNG (Mulberry32) ensuring identical seeds always produce identical shuffles and rewards.
 */
public class SeededRng {
    private int state;

    public SeededRng(long seed) {
        this.state = (int) seed;
    }

    public double nextDouble() {
        state += 0x6D2B79F5;
        int t = state;
        t = (t ^ (t >>> 15)) * (t | 1);
        t ^= t + (t ^ (t >>> 7)) * (t | 61);
        int result = t ^ (t >>> 14);
        return (result & 0xFFFFFFFFL) / 4294967296.0;
    }

    public int nextInt(int bound) {
        return (int) Math.floor(nextDouble() * bound);
    }

    public <T> List<T> shuffle(List<T> source) {
        List<T> copy = new ArrayList<>(source);
        for (int i = copy.size() - 1; i > 0; i--) {
            int j = nextInt(i + 1);
            T tmp = copy.get(i);
            copy.set(i, copy.get(j));
            copy.set(j, tmp);
        }
        return copy;
    }
}
