package io.github.jmcjm.bte.gen.noise;

import java.util.Arrays;

/**
 * Accumulates weights per distinct (keyA, keyB) pair while blending biome values over a
 * smoothing radius. Used for settings that must not be averaged directly, such as noise
 * frequencies, where the column instead samples once per distinct value and blends the results.
 * Usually holds one to three entries.
 */
public final class WeightedKeyBlend {
    private double[] keyA = new double[4];
    private double[] keyB = new double[4];
    private double[] weight = new double[4];
    private int size;

    public void add(double a, double b, double w) {
        for (int i = 0; i < this.size; i++) {
            if (this.keyA[i] == a && this.keyB[i] == b) {
                this.weight[i] += w;
                return;
            }
        }
        if (this.size == this.keyA.length) {
            int capacity = this.size * 2;
            this.keyA = Arrays.copyOf(this.keyA, capacity);
            this.keyB = Arrays.copyOf(this.keyB, capacity);
            this.weight = Arrays.copyOf(this.weight, capacity);
        }
        this.keyA[this.size] = a;
        this.keyB[this.size] = b;
        this.weight[this.size] = w;
        this.size++;
    }

    public int size() {
        return this.size;
    }

    public double keyA(int i) {
        return this.keyA[i];
    }

    public double keyB(int i) {
        return this.keyB[i];
    }

    public double weight(int i) {
        return this.weight[i];
    }

    public double totalWeight() {
        double total = 0;
        for (int i = 0; i < this.size; i++) {
            total += this.weight[i];
        }
        return total;
    }
}
