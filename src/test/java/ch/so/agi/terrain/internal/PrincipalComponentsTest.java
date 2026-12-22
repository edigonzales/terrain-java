package ch.so.agi.terrain.internal;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PrincipalComponentsTest {
    @Test
    void repeatedEigenvaluesUseProjectedCoordinateAxesInInputOrder() {
        var stats = new PrincipalComponents(3);
        // The six permutations span the plane normal to (1,1,1).
        double[][] rows = {{1,0,-1},{-1,1,0},{0,-1,1},{-1,0,1},{1,-1,0},{0,1,-1}};
        for (var row : rows) stats.add(row, 0);
        var basis = stats.finish();
        double a = 1 / Math.sqrt(6), b = 1 / Math.sqrt(2);
        assertArrayEquals(new double[]{2*a, -a, -a}, basis.axes()[0], 1e-12);
        assertArrayEquals(new double[]{0, b, -b}, basis.axes()[1], 1e-12);
        assertArrayEquals(new double[]{Math.sqrt(1.2), Math.sqrt(1.2), 0}, basis.sigma(), 1e-12);
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) {
            double sum = 0;
            for (int k = 0; k < 2; k++) sum += basis.axes()[k][i] * basis.axes()[k][j];
            assertEquals((i == j ? 1 : 0) - 1.0/3, sum, 1e-12);
        }
        for (var row : rows) {
            assertEquals(0, basis.score(row, 0, 2));
            for (int i = 0; i < 3; i++) {
                double x = 0;
                for (int k = 0; k < 3; k++) x += basis.score(row, 0, k) * basis.axes()[k][i];
                assertEquals(row[i], x, 1e-12);
            }
        }
    }

    @Test
    void centringOrderingAndSignFollowTheLargestLoading() {
        var stats = new PrincipalComponents(3);
        for (double[] row : new double[][]{{0,5,1},{2,1,1},{1,3,2},{1,3,0}}) stats.add(row, 0);
        var basis = stats.finish();
        assertArrayEquals(new double[]{1,3,1}, basis.mean(), 1e-14);
        assertEquals(Math.sqrt(5), basis.score(new double[]{0,5,1}, 0, 0), 1e-14);
        assertEquals(1, basis.score(new double[]{1,3,2}, 0, 1), 1e-14);
        assertEquals(0, basis.sigma()[2]);
    }

    @Test
    void opacityUsesOriginalBackgroundAndContinuousPalette() {
        assertEquals(.325, Archaeology.mix(.25, .8, .5), 1e-15);
        assertEquals(.385, Archaeology.mix(.25, .8, .9), 1e-15);
        assertEquals(.6, Archaeology.mix(.75, .2, 1), 1e-15);
        assertEquals(234.5/255, Archaeology.redChannel(55.0/16, 1));
        assertEquals(13.0/255, Archaeology.redChannel(80, 2));
    }
}
