import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;

final class RunoffImages {
    private static final int[] WATER = {0xf3f5f1, 0xb0e2da, 0x42acb0, 0x146494, 0x112849};
    private static final Color ORANGE = new Color(0xcc5026);

    static void run(Path dir) throws IOException {
        var bowls = new BufferedImage(1256, 574, BufferedImage.TYPE_INT_RGB);
        var g = canvas(bowls);
        bowl(g, 44, "Closed", Runoff.basin(dir, false));
        bowl(g, 670, "Open", Runoff.basin(dir, true));
        g.dispose();
        DocImages.save("hydrology/basins", bowls);

        var profiles = new BufferedImage(1256, 520, BufferedImage.TYPE_INT_RGB);
        g = canvas(profiles);
        var dam = Runoff.dam(dir);
        profile(g, 64, "Fill", dam.original(), dam.filled());
        profile(g, 680, "Breach", dam.limited(), dam.cut());
        g.dispose();
        DocImages.save("hydrology/dam", profiles);

        var diagram = new BufferedImage(1256, 612, BufferedImage.TYPE_INT_RGB);
        g = canvas(diagram);
        var network = Runoff.branches(dir);
        for (int i = 0; i < 3; i++) branches(g, 62 + i*400, i, network);
        g.dispose();
        DocImages.save("hydrology/branches", diagram);

        var maps = new BufferedImage(1256, 1260, BufferedImage.TYPE_INT_RGB);
        g = canvas(maps);
        var site = Runoff.solothurn();
        map(g, 32, 68, "Depression depth", site.depths(), false);
        map(g, 644, 68, "Cut depth", site.cuts(), false);
        legend(g, 586, "0 m", "0.05", "0.2", "0.45", "0.8 m");
        map(g, 32, 698, "Contributing cells · original", site.before(), true);
        map(g, 644, 698, "Contributing cells · breached", site.after(), true);
        legend(g, 1214, "1 cell", "10", "100", "1000", "10 000", "100 000");
        g.dispose();
        DocImages.save("hydrology/solothurn", maps);
    }

    private static Graphics2D canvas(BufferedImage image) {
        var g = image.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, image.getWidth(), image.getHeight());
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        return g;
    }

    private static void bowl(Graphics2D g, int x, String name, Runoff.Basin basin) {
        DocImages.label(g, name + " · " + (int)basin.volume() + " m³ to fill", x, 43, 28, true);
        for (int i = 0; i < 36; i++) {
            int left = x+i%6*89, y = 68+i/6*72;
            g.setColor(basin.filled()[i] == 10 ? new Color(0xffe6b6) : DocImages.color(basin.depth()[i]*.42, WATER));
            g.fillRect(left, y, 86, 69);
            DocImages.label(g, (int)basin.original()[i]+" → "+(int)basin.filled()[i], left+9, y+27, 17, true);
            DocImages.label(g, "+"+(int)basin.depth()[i]+" m", left+17, y+53, 19, false);
        }
        DocImages.label(g, "Elevation (m) → filled elevation (m)   /   rise (m)", x, 543, 21, false);
    }

    private static void profile(Graphics2D g, int x, String title, double[] original, double[] changed) {
        DocImages.label(g, title + " · elevation (m)", x, 40, 26, true);
        g.setStroke(new BasicStroke(1));
        for (int j = 0; j < 6; j++) {
            int y = 360-55*j;
            g.setColor(new Color(0xdbe3e6));
            g.drawLine(x, y, x+480, y);
            DocImages.label(g, ""+(9+j), x-36, y+7, 20, false);
        }
        for (int i = 0; i < 5; i++) DocImages.label(g, ""+i, x+120*i-6, 400, 20, false);
        DocImages.label(g, "Distance south from outlet (m)", x+84, 440, 22, false);
        for (int k = 0; k < 2; k++) {
            double[] z = k == 0 ? original : changed;
            g.setColor(k == 0 ? new Color(WATER[4]) : ORANGE);
            g.setStroke(new BasicStroke(k == 0 ? 9 : 4, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (int i = 1; i < 5; i++) {
                g.drawLine(x+120*(i-1), 360-55*((int)z[i-1]-9), x+120*i, 360-55*((int)z[i]-9));
            }
            g.drawLine(x+260*k, 481, x+260*k+40, 481);
            DocImages.label(g, k == 1 ? title : title.equals("Fill") ? "Original" : "Original / 1.9 m limit",
                    x+260*k+52, 488, 19, false);
        }
    }

    private static void branches(Graphics2D g, int x, int panel, Runoff.Branches b) {
        DocImages.label(g, switch (panel) {
            case 0 -> "Elevation (m)";
            case 1 -> "D8 direction";
            default -> "Contributing cells";
        }, x, 47, 26, true);
        for (int i = 0; i < 9; i++) {
            int left = x+100*(i%3), top = 75+150*(i/3);
            if (Double.isNaN(b.codes()[i])) continue;
            int code = (int)b.codes()[i];
            double value = panel == 0 ? b.heights()[i] : panel == 1 ? code : b.counts()[i];
            g.setColor(DocImages.color(panel == 1 ? .17 : value*.085, WATER));
            g.fillRect(left, top, 98, 148);
            DocImages.label(g, ""+(int)value, left-(value >= 10 ? 19 : 9)+49, top+(panel == 1 ? 43 : 84), 30, true);
            if (panel == 1 && code != 0) {
                var arrow = (Graphics2D)g.create();
                arrow.translate(left+49, top+93);
                arrow.rotate((Integer.numberOfTrailingZeros(code)-1)*Math.PI/4);
                arrow.setStroke(new BasicStroke(5));
                arrow.drawLine(-30, 0, 30, 0);
                arrow.drawLine(12, -15, 30, 0);
                arrow.drawLine(12, 15, 30, 0);
                arrow.dispose();
            }
        }
        DocImages.label(g, switch (panel) {
            case 0 -> "Cells measure 2 × 3 m";
            case 1 -> "0 ends the path";
            default -> "Outlet · " + (int)b.area() + " m²";
        }, x, 573, 22, false);
    }

    private static void map(Graphics2D g, int x, int y, String title, double[] values, boolean counts) {
        int peak = 0;
        for (int i = 0; i < values.length; i++) {
            if (values[i] > values[peak]) peak = i;
            g.setColor(DocImages.color(counts ? Math.log10(values[i])/5 : Math.sqrt(values[i]/.8), WATER));
            g.fillRect(x+2*(i%290), y+2*(i/290), 2, 2);
        }
        g.setStroke(new BasicStroke(2));
        g.setColor(new Color(WATER[4]));
        g.drawRect(x, y, 580, 484);
        if (counts) {
            title += " · " + (int)values[peak];
            g.setStroke(new BasicStroke(5));
            g.setColor(ORANGE);
            g.drawOval(x+2*(peak%290)-10, y+2*(peak/290)-10, 22, 22);
        }
        DocImages.label(g, title, x, y-21, 26, true);
    }

    private static void legend(Graphics2D g, int y, String... labels) {
        for (int i = 0; i < 1000; i++) {
            g.setColor(DocImages.color(i/999., WATER));
            g.fillRect(128+i, y-10, 1, 18);
        }
        for (int i = 0; i < labels.length; i++) {
            DocImages.label(g, labels[i], 117+1000*i/(labels.length-1), y+36, 21, false);
        }
    }
}
