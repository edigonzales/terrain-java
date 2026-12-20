package ch.so.agi.terrain.internal;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import org.junit.jupiter.api.Test;

class ArchaeologyColourTest {
    @Test
    void interpolateBeforeMultiplicationAndRoundOnlyOnce() {
        check(-10, 0, 0, 211, 217);
        check(-7.79, 0, 0, 211, 217);
        check(-1, 0, 183, 183, 183);
        check(0, 0, 200, 201, 188);
        check(8.42, 0, 255, 255, 232);
        check(10, 25, 219, 147, 116);
        check(8.42, 50, 182, 39, 0);
        check(12, 70, 182, 39, 0);
    }

    private void check(double metres, double degrees, int r, int g, int b) {
        byte[] rgba = new byte[4];
        Archaeology.red(metres, degrees, rgba, 0);
        assertArrayEquals(new byte[]{(byte) r, (byte) g, (byte) b, -1}, rgba);
    }
}
