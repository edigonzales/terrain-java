import ch.so.agi.raster.RasterReader;
import ch.so.agi.terrain.measurement.Measurement.Contour;
import ch.so.agi.terrain.measurement.Measurement.Station;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/** Draw the station and contour lists at their actual coordinates. */
final class SurveyImages {
    private static final Color SEA = new Color(0x087879), CLAY = new Color(0xb74426), GRID = new Color(0xc0d0d5);
    private final BufferedImage image = new BufferedImage(1256, 620, BufferedImage.TYPE_INT_RGB);
    private final Graphics2D g = image.createGraphics();

    static void run(Path dir) throws IOException {
        new SurveyImages().bend(Survey.bend(dir));
        new SurveyImages().plane(Survey.plane(dir));
        new SurveyImages().saddle(Survey.saddle(dir));
        var site = Survey.solothurn();
        new SurveyImages().site(site, false);
        new SurveyImages().site(site, true);
    }

    private SurveyImages() {
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, image.getWidth(), image.getHeight());
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    }

    private void save(String name) throws IOException {
        g.dispose();
        DocImages.save("measurement/" + name, image);
    }

    private void title(String text, int x) {
        DocImages.label(g, text, x, 46, 30, true);
    }

    private void label(String text, int x, int y) {
        DocImages.label(g, text, x, y, 22, false);
    }

    private void line(Color color, int width, int x, int y, int u, int v) {
        g.setColor(color);
        g.setStroke(new BasicStroke(width));
        g.drawLine(x, y, u, v);
    }

    private void dot(Color color, int x, int y) {
        g.setColor(color);
        g.fillOval(x-6, y-6, 12, 12);
    }

    private void bend(Survey.Profiles section) throws IOException {
        title("Route · 1 m grid", 40);
        for (int i = 0; i <= 5; i++) {
            int pos = 88+84*i;
            line(GRID, 1, pos, 88, pos, 508);
            line(GRID, 1, 88, pos, 508, pos);
            label(""+(99+i), pos-16, 542);
            label(""+(205-i), 35, pos+7);
        }
        int x = 0, y = 0;
        for (Station s : section.bilinear()) {
            int u = 88+(int)((s.x()-99)*84), v = 88+(int)((205-s.y())*84);
            if (x != 0) line(SEA, 4, x, y, u, v);
            dot(SEA, u, v);
            label((int)s.distanceMetres()+" m", u-49, v-14);
            x = u;
            y = v;
        }
        dot(CLAY, 508, 424);
        label("NoData", 525, 432);
        label("Easting and northing (m)", 88, 590);
        title("Profile · height (m)", 668);
        chart(section.bilinear(), 0, 12, SEA);
        chart(section.nearest(), 0, 12, CLAY);
        line(SEA, 5, 718, 577, 766, 577);
        label("Bilinear", 776, 585);
        line(CLAY, 5, 970, 577, 1018, 577);
        label("Nearest", 1028, 585);
        save("bend");
    }

    private void chart(List<Station> stations, int min, int max, Color color) {
        double end = stations.getLast().distanceMetres();
        if (color == SEA) {
            for (int i = 0; i <= 4; i++) {
                int y = 476-95*i;
                line(GRID, 1, 700, y, 1204, y);
                label(""+(min+i*(max-min)/4), 643, y+6);
            }
            int tick = end == 7 ? 1 : 20;
            for (int d = 0; d <= end; d += tick) label(""+d, 690+(int)(504*d/end), 509);
            label("Distance (m)", 875, 544);
        }
        int prevX = 0, prevY = 0;
        for (Station s : stations) {
            int x = 700+(int)Math.round(504*s.distanceMetres()/end);
            if (Double.isNaN(s.elevationMetres())) {
                label("gap", x-20, 267);
                prevX = 0;
                continue;
            }
            int y = 476-(int)Math.round(380*(s.elevationMetres()-min)/(max-min));
            if (prevX != 0) line(color, 3, prevX, prevY, x, y);
            dot(color, x, y);
            prevX = x;
            prevY = y;
        }
    }

    private void plane(Survey.Measures m) throws IOException {
        title("Horizontal footprint · 10 × 10 m", 48);
        for (int i = 0; i <= 10; i++) {
            int p = 90+42*i;
            line(GRID, 2, 90, p, 510, p);
            line(GRID, 2, p, 90, p, 510);
            for (int j = 0; j <= 10; j++) {
                int q = 90+42*j;
                if (i<10 && j<10) {
                    line(GRID, 1, p, q, p+42, q+42);
                    line(GRID, 1, p, q+42, p+42, q);
                }
                dot(SEA, p, q);
            }
        }
        title("East–west section · height (m)", 660);
        g.setColor(new Color(0xf6c6a1));
        g.fillPolygon(new int[]{940, 1150, 1150}, new int[]{300, 90, 300}, 3);
        line(GRID, 2, 730, 90, 730, 510);
        line(GRID, 2, 730, 510, 1150, 510);
        line(CLAY, 3, 730, 300, 1150, 300);
        line(SEA, 4, 730, 510, 1150, 90);
        for (int i = 0; i <= 10; i++) dot(SEA, 730+42*i, 510-42*i);
        label("5 m plane", 748, 286);
        label("z = x", 907, 237);
        label("10", 687, 98);
        label("0", 699, 516);
        label("0", 725, 540);
        label("10 m", 1112, 540);
        label("Plan   "+m.area().validAreaM2()+" m²", 63, 584);
        label(String.format(Locale.ROOT,"Surface   %.2f m²", m.area().surfaceAreaM2()), 323, 584);
        label("Wedge above plane   "+m.volume().aboveM3()+" m³", 752, 584);
        save("plane");
    }

    private void saddle(List<Contour> contours) throws IOException {
        int left = 62;
        for (double z : new double[]{-.5, 0, .5}) {
            title("Level "+z+" m", left);
            int right = left+312;
            line(GRID, 2, left, 140, right, 452);
            line(GRID, 2, left, 452, right, 140);
            g.setColor(GRID);
            g.drawRect(left, 140, 312, 312);
            label("+1", left-12, 117);
            label("−1", right-12, 117);
            label("−1", left-12, 491);
            label("+1", right-12, 491);
            int count = 0;
            for (var c : contours) if (c.elevationMetres() == z) {
                int x = 0, y = 0;
                count++;
                for (var p : c.points()) {
                    int u = left+(int)(312*p.x()), v = 452-(int)(312*p.y());
                    if (x != 0) line(SEA, 5, x, y, u, v);
                    dot(CLAY, u, v);
                    x = u;
                    y = v;
                }
            }
            label(count+" paths", left+109, 565);
            left += 411;
        }
        save("saddle");
    }

    private void site(Survey.Site site, boolean volume) throws IOException {
        title(volume ? "Height above 446 m LN02" : "Contours · 2 m interval", 32);
        try (var dem = RasterReader.open(Path.of("examples/fixtures/solothurn.tif"))) {
            var z = dem.readBand(0, 0, 0, 290, 242);
            int[] ramp = volume ? new int[]{0xe5ecef, 0xf1ca84, 0xb74426} : new int[]{0xc9e5e6, 0xf3f3d6, 0xeca968};
            for (int i = 0; i<290*242; i++) {
                g.setColor(DocImages.color((z.value(i)-(volume ? 446 : 440))/(volume ? 8 : 14), ramp));
                g.fillRect(32+2*(i%290), 74+2*(i/290), 2, 2);
            }
        }
        for (var c : site.contours()) {
            if (volume && c.elevationMetres() != 446) continue;
            int x = 0, y = 0;
            for (var p : c.points()) {
                int u = 32+(int)Math.round(4*(p.x()-2607550)), v = 74+(int)Math.round(4*(1228850-p.y()));
                if (x != 0) line(SEA, c.elevationMetres() == 446 ? 3 : 1, x, y, u, v);
                x = u;
                y = v;
            }
        }
        if (volume) {
            title("Survey totals", 678);
            String[] names={"Horizontal area","Surface area","Volume above 446 m"};
            double[] values={site.area().validAreaM2(), site.area().surfaceAreaM2(), site.volume().aboveM3()};
            for (int i = 0; i<3; i++) {
                label(names[i], 680, 131+i*151);
                DocImages.label(g, String.format(Locale.ROOT,"%,.2f ", values[i])+(i == 2?"m³":"m²"), 680, 190+i*151, 42, true);
            }
            label("Grey ≤ 446 m     Orange ≥ 454 m", 32, 598);
        } else {
            for (var s : site.profile()) {
                int x = 32+(int)Math.round(4*(s.x()-2607550)), y = 74+(int)Math.round(4*(1228850-s.y()));
                dot(CLAY, x, y);
            }
            title("West to east · height (m LN02)", 656);
            chart(site.profile(), 440, 456, SEA);
            label("Red dots mark stations every 5 m", 32, 598);
        }
        label("swissALTI3D ©swisstopo", 942, 598);
        save(volume ? "totals" : "section");
    }
}
