package org.telegram.messenger;

/** Relative transition weights, independent of Android and the animation renderer. */
public final class OriGramTransitionWeights {
    private OriGramTransitionWeights() {}

    public static int clamp(int weight) {
        return Math.max(0, Math.min(100, weight));
    }

    public static int total(int[] weights) {
        int total = 0;
        for (int weight : weights) total += clamp(weight);
        return total;
    }

    /** A uniform ticket in [0, total) maps to a weighted index. Empty mixes use index 0. */
    public static int pick(int[] weights, int ticket) {
        if (ticket < 0) return 0;
        for (int i = 0; i < weights.length; i++) {
            ticket -= clamp(weights[i]);
            if (ticket < 0) return i;
        }
        return 0;
    }

    public static float probability(int[] weights, int index, int candidate) {
        int weight = clamp(candidate);
        int sum = total(weights) - clamp(weights[index]) + weight;
        return sum == 0 ? (index == 0 ? 100f : 0f) : 100f * weight / sum;
    }
}
