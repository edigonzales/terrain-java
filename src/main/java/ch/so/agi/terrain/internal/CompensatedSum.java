package ch.so.agi.terrain.internal;

import static ch.so.agi.terrain.internal.Operation.finite;

// Neumaier compensation retains small residuals even when large cut and fill cancel.
public final class CompensatedSum {
    private double sum, correction;

    public void add(double value) {
        double next = finite(sum + value);
        correction += Math.abs(sum) >= Math.abs(value) ? (sum - next) + value : (value - next) + sum;
        sum = next;
    }

    public double value() {
        return finite(sum + correction) + 0.0;
    }
}
