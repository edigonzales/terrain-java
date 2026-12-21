import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Locale;

final class CatchmentImages {
    private static final Color LAND = new Color(0xeff1ec), STREAM = new Color(0x106180);
    private static final Color BASIN = new Color(0x87d8cd), POINT = new Color(0xd44819);
    private static final int[] SCALE = {0xffedc3, 0xf7b267, 0x51bbb9, 0x146494, 0x112849};

    static void run(Path dir) throws IOException {
        var rows = Catchments.chains(dir);
        var chains = new BufferedImage(1256, 336, BufferedImage.TYPE_INT_RGB);
        var g = RunoffImages.canvas(chains);
        chain(g, 32, "Separate outlets", rows.separate(), 4, 9);
        chain(g, 644, "Nested outlets", rows.nested(), 2, 4);
        DocImages.label(g, "Arrows show D8 flow. Rings mark outlets. ID −1 drains to neither outlet.", 32, 314, 22, false);
        g.dispose();
        DocImages.save("hydrology/catchments", chains);

        var site = Catchments.site(dir);
        var streams = new BufferedImage(1256, 615, BufferedImage.TYPE_INT_RGB);
        g = RunoffImages.canvas(streams);
        network(g, 32, site.small(), 100);
        network(g, 644, site.large(), 500);
        DocImages.label(g, "At column 202, row 93 the contributing area is exactly 100 m².", 32, 586, 22, false);
        g.dispose();
        DocImages.save("hydrology/streams", streams);

        var outlet = new BufferedImage(1256, 615, BufferedImage.TYPE_INT_RGB);
        g = RunoffImages.canvas(outlet);
        basin(g, 32, site.small(), site.before(), 145, 121, "Original");
        basin(g, 644, site.small(), site.after(), site.outlet().column(), site.outlet().row(), "Snapped");
        DocImages.label(g, "Orange dot = outlet    /    Circle = 5 m search    /    Teal = catchment    /    Blue = streams ≥ 100 m²",
                32, 586, 22, false);
        g.dispose();
        DocImages.save("hydrology/outlet", outlet);

        var wet = new BufferedImage(1256, 616, BufferedImage.TYPE_INT_RGB);
        g = RunoffImages.canvas(wet);
        layer(g, 32, "Specific area (m)", site.specific(), 0.5, 20000, true);
        layer(g, 444, "Slope (°)", site.slope(), 0, 90, false);
        layer(g, 856, "Wetness index", site.wetness(), -3, 16, false);
        DocImages.label(g, String.format(Locale.ROOT,
                "Five cells at 45°   /   Width 2.5 m → TWI %.3f    ·    Width 5 m → TWI %.3f    ·    At 0° → %s",
                rows.standard()[4], rows.wider()[4], Double.isNaN(rows.standard()[9]) ? "NoData" : rows.standard()[9]),
                32, 585, 23, true);
        g.dispose();
        DocImages.save("hydrology/wetness", wet);
    }

    private static void chain(Graphics2D g, int x, String title, double[] ids, int first, int second) {
        DocImages.label(g, title, x, 40, 27, true);
        for (int i = 0; i < ids.length; i++) {
            int left = x + i%5*116, top = 64 + i/5*82;
            g.setColor(ids[i] == 0 ? BASIN : ids[i] == 1 ? new Color(0xffda99) : LAND);
            g.fillRect(left, top, 112, 78);
            DocImages.label(g, Integer.toString((int) ids[i]), left+30, top+48, 26, true);
            DocImages.label(g, i%5 == 4 ? "•" : "→", left+72, top+49, 31, true);
            if (i == first || i == second) {
                g.setColor(POINT);
                g.setStroke(new BasicStroke(4));
                g.drawOval(left+12, top+12, 52, 52);
            }
        }
        DocImages.label(g, "ID 0   " + Catchments.count(ids, 0)*6 + " m²      /      ID 1   " +
                Catchments.count(ids, 1)*6 + " m²", x, 266, 23, true);
    }

    private static void map(Graphics2D g, int x, double[] streams, double[] basin) {
        for (int i = 0; i < streams.length; i++) {
            g.setColor(streams[i] == 1 ? STREAM : basin != null && basin[i] == 0 ? BASIN : LAND);
            g.fillRect(x+2*(i%290), 61+2*(i/290), 2, 2);
        }
        g.setColor(POINT);
        g.setStroke(new BasicStroke(3));
    }

    private static void network(Graphics2D g, int x, double[] streams, int minimum) {
        DocImages.label(g, "≥ " + minimum + " m²  ·  " + Catchments.count(streams, 1) + " cells", x, 40, 27, true);
        map(g, x, streams, null);
        g.drawOval(x+405-13, 62+186-13, 26, 26);
    }

    private static void basin(Graphics2D g, int x, double[] streams, double[] ids, int col, int row, String title) {
        DocImages.label(g, title + " (" + col + ", " + row + ")  ·  " + Catchments.count(ids, 0)*0.25 + " m²",
                x, 40, 27, true);
        map(g, x, streams, ids);
        g.drawOval(x+291-20, 62+242-20, 40, 40);
        g.fillOval(x+1+col*2-6, 62+row*2-6, 12, 12);
    }

    private static void layer(Graphics2D g, int x, String title, double[] v, double min, double max, boolean log) {
        DocImages.label(g, title, x, 40, 26, true);
        var data = new BufferedImage(290, 242, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < v.length; i++) {
            double t = log ? Math.log(v[i]/min)/Math.log(max/min) : (v[i]-min)/(max-min);
            data.setRGB(i%290, i/290, DocImages.color(t, SCALE).getRGB());
        }
        g.drawImage(data, x, 60, 368, 307, null);
        for (int i = 0; i < 368; i++) {
            g.setColor(DocImages.color(i/367.0, SCALE));
            g.fillRect(x+i, 386, 1, 17);
        }
        DocImages.label(g, log ? "0.5              log scale" : ""+(int)min, x, 430, 20, false);
        DocImages.label(g, ""+(int)max, x+(log ? 300 : 340), 430, 20, false);
        for (int i = 0; i < 2; i++) {
            int col = i == 0 ? 145 : 152, row = i == 0 ? 121 : 115;
            int px = x+(int)((col+.5)*368/290), py = 60+(int)((row+.5)*307/242);
            int dx = i == 0 ? -30 : 30, dy = -dx;
            g.setStroke(new BasicStroke(3));
            g.setColor(Color.WHITE);
            g.drawLine(px, py, px+dx, py+dy);
            g.fillOval(px+dx-15, py+dy-15, 30, 30);
            g.setColor(POINT);
            g.fillOval(px-4, py-4, 8, 8);
            String key = i == 0 ? "A" : "B";
            DocImages.label(g, key, px+dx-7, py+dy+7, 20, true);
            DocImages.label(g, String.format(Locale.ROOT, "%s   (%d, %d)     %.3f", key, col, row, v[row*290+col]),
                    x, 472+i*36, 22, false);
        }
    }
}
