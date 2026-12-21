import ch.so.agi.raster.RasterSamples;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

final class VisibilityImages {
    private static final Color SEA = new Color(0x087879), CLAY = new Color(0xb74426), INK = new Color(0x142d43);
    private static final Color GRID = new Color(0xc0d0d5), OUT = new Color(0xe6edf0), GAP = new Color(0xe19c27);
    private final BufferedImage image = new BufferedImage(1256, 620, BufferedImage.TYPE_INT_RGB);
    private final Graphics2D g = image.createGraphics();

    static void run(Path dir) throws IOException {
        new VisibilityImages().ridge(Lookout.ridge(dir));
        new VisibilityImages().site(Lookout.site(Path.of("examples/fixtures/solothurn.tif")),
                Lookout.site(Path.of("examples/fixtures/solothurn-dsm.tif")));
        new VisibilityImages().pair(Lookout.pair(dir));
        new VisibilityImages().reach(Lookout.reach(dir));
    }

    private VisibilityImages() {
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, image.getWidth(), image.getHeight());
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    }

    private void save(String name) throws IOException {
        g.dispose();
        DocImages.save("visibility/" + name, image);
    }

    private void title(String text, int x) {
        DocImages.label(g, text, x, 46, 30, true);
    }

    private void label(String text, int x, int y) {
        DocImages.label(g, text, x, y, 21, false);
    }

    private void line(Color c, int weight, int x, int y, int xx, int yy) {
        g.setColor(c);
        g.setStroke(new BasicStroke(weight));
        g.drawLine(x, y, xx, yy);
    }

    private void key(Color c, String text, int x, int y) {
        g.setColor(c);
        g.fillRect(x, y-18, 28, 20);
        label(text, x+40, y);
    }

    private void ridge(Lookout.Ridge ridge) throws IOException {
        title("Line of sight across a ridge", 40);
        label("Elevation (m)", 40, 91);
        for (int i = 0; i <= 20; i += 5) {
            int y = 530-20*i;
            line(GRID, 1, 100, y, 900, y);
            label(String.valueOf(i+100), 45, y+7);
            label(i+" m", 85+40*i, 572);
        }
        var z = ridge.profile();
        for (int i = 1; i < z.length; i++) {
            line(INK, 5, 60+40*i, 530-(int)(z[i-1]-100)*20, 100+40*i, 530-(int)(z[i]-100)*20);
        }
        for (int i = 0; i < 3; i++) {
            var sight = ridge.targets().get(i);
            var c = i == 0 ? CLAY : i == 1 ? SEA : new Color(0x688bbc);
            line(c, 3, 100, 530, 100+(int)sight.distanceMetres()*40, 150-i*20);
            key(c, (19+i)+" m    "+sight.state().name().toLowerCase(Locale.ROOT), 960, 185-i*48);
        }
        label("Eye at ground level", 107, 410);
        label("%.0f° at %.0f m".formatted(ridge.peak().elevationDegrees(), ridge.peak().distanceMetres()), 342, 294);
        label("Target height", 960, 53);
        key(INK, "Terrain", 960, 530);
        save("ridge");
    }

    private void map(RasterSamples samples, int left, int top, int scale, int... observers) {
        for (int i = 0; i < samples.size(); i++) {
            double value = samples.value(i);
            g.setColor(Double.isNaN(value) ? GAP : value < 0 ? OUT : value == 0 ? CLAY : value == 1 ? SEA : INK);
            g.fillRect(left+scale*(i%81), top+scale*(i/81), scale, scale);
        }
        for (int col : observers) {
            int x = left+scale*col+scale/2, y = top+scale*40+scale/2;
            g.setColor(Color.WHITE);
            g.fillOval(x-14, y-14, 28, 28);
            DocImages.label(g, col == 20 ? "A" : "B", x-8, y+7, 21, true);
        }
    }

    private void site(Lookout.Site terrain, Lookout.Site surface) throws IOException {
        title("Horizon from A", 40);
        title("Visibility within 20 m", 690);
        for (int i = -20; i <= 80; i += 20) {
            int y = 402-4*i;
            line(GRID, i == 0 ? 2 : 1, 90, y, 630, y);
            label(i+"°", 30, y+7);
        }
        for (int i = 0; i <= 360; i += 90) label(i+"°", 73+i*3/2, 520);
        for (var site : List.of(terrain, surface)) {
            for (int i = 0; i < 360; i++) {
                int y = (int)Math.round(402-4*site.sky().get(i).elevationDegrees());
                int yy = (int)Math.round(402-4*site.sky().get((i+1)%360).elevationDegrees());
                line(site == terrain ? SEA : CLAY, 3, 90+i*3/2, y, 90+(i+1)*3/2, yy);
            }
        }
        label("Azimuth clockwise from grid north", 160, 565);
        key(SEA, "Terrain 2025", 693, 101);
        key(CLAY, "Surface 2023", 976, 101);
        map(terrain.visible(), 693, 126, 3, 20);
        map(surface.visible(), 976, 126, 3, 20);
        key(SEA, "Visible", 693, 428);
        key(CLAY, "Blocked", 835, 428);
        key(OUT, "Out of range", 995, 428);
        label("swissALTI3D and swissSURFACE3D Raster", 693, 525);
        label("Solothurn   ·   0.5 m cells   ·   ©swisstopo", 693, 565);
        save("solothurn");
    }

    private void pair(Lookout.Maps maps) throws IOException {
        title("Observer A", 46);
        title("Observer B", 466);
        title("Visible observers", 886);
        map(maps.first(), 46, 86, 4, 20);
        map(maps.second(), 466, 86, 4, 60);
        map(maps.count(), 886, 86, 4, 20, 60);
        key(CLAY, "0 visible", 46, 482);
        key(SEA, "1 visible", 266, 482);
        key(INK, "2 visible", 486, 482);
        key(OUT, "Out of range", 706, 482);
        key(GAP, "Unknown", 986, 482);
        label("1 m cells    ·    North up    ·    35 m radius    ·    1.7 m eye height    ·    Targets on the surface", 46, 565);
        save("pair");
    }

    private void reach(List<Lookout.Reach> tests) throws IOException {
        title("Terrain above the sight line (m)", 40);
        title("Visible observers", 742);
        for (int i = -4; i <= 1; i++) {
            int y = 190-80*i;
            line(GRID, i == 0 ? 3 : 1, 120, y, 680, y);
            label(String.format(Locale.ROOT, "%.2f", i*.25), 40, y+7);
        }
        var names = List.of("Flat", "Curved   k = 0", "Curved   k = 0.25");
        var colors = List.of(INK, CLAY, SEA);
        for (int i = 0; i < 3; i++) {
            var run = tests.get(i);
            int y = 115+160*i;
            key(colors.get(i), names.get(i), 742, y);
            label(run.sight().state().name().toLowerCase(Locale.ROOT)+" at 8 km", 1050, y);
            var curve = new java.awt.geom.Path2D.Double();
            curve.moveTo(120, 510);
            for (int j = 1; j <= 560; j++) {
                double s = j*run.sight().distanceMetres()/560;
                curve.lineTo(120+j, 510-320*run.q()*s*(8000-s));
            }
            g.setColor(colors.get(i));
            g.setStroke(new BasicStroke(3));
            g.draw(curve);
            for (int j = 0; j <= 8; j++) {
                g.setColor(run.count().value(j) == 2 ? new Color(0xb3dfdb) : new Color(0xf3cdba));
                g.fillRect(742+j*53, y+22, 50, 50);
                label(String.valueOf((int)run.count().value(j)), 760+j*53, y+55);
                if (i == 2) label(String.valueOf(j), 760+j*53, 554);
            }
        }
        for (int i = 0; i <= 8; i += 2) label(i+" km", 102+70*i, 554);
        label("Distance from west end (km)", 812, 596);
        save("reach");
    }
}
