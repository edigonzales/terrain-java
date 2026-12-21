import ch.so.agi.raster.RasterReader;
import ch.so.agi.terrain.morphometry.Morphometry.Geomorphon;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Locale;

final class FormImages {
    private static final int[] COLORS = {0xbac2c8, 0xf4f1db, 0x92244c, 0xe35736, 0xf8b644,
            0xf58b59, 0x95b77b, 0x31a496, 0x8cdaeb, 0x237db0, 0x34367e};
    private static final Color BLUE = new Color(0x135878), ORANGE = new Color(0xc64d2d);

    static void run(Path dir) throws IOException {
        Forms.run(dir);
        patterns(read(dir, "patterns"), read(dir, "ten"));
        profile(read(dir, "valley"), read(dir, "forms5"), read(dir, "forms12"), read(dir, "valley-tpi"));
        site(read(dir, "forms-1deg"), read(dir, "forms-3deg"), read(dir, "site-tpi"));
    }

    private static double[] read(Path dir, String name) throws IOException {
        try (var reader = RasterReader.open(dir.resolve(name + ".tif"))) {
            return reader.readBands(0, 0, reader.metadata().width(), reader.metadata().height()).doubles();
        }
    }

    private static void key(Graphics2D g, int x, int y, int code) {
        String name = "NoData";
        for (var form : Geomorphon.values()) {
            if (form.code() == code) name = code + "  " + form.name().charAt(0)
                    + form.name().substring(1).toLowerCase(Locale.ROOT);
        }
        g.setColor(new Color(COLORS[code]));
        g.fillRect(x, y-19, 22, 22);
        DocImages.label(g, name, x+31, y, 22, true);
    }

    private static void patterns(double[] z, double[] forms) throws IOException {
        var image = new BufferedImage(1256, 646, BufferedImage.TYPE_INT_RGB);
        var g = DocImages.canvas(image);
        DocImages.label(g, "Eight directions", 32, 40, 28, true);
        DocImages.label(g, "−  99 m         0  100 m         +  101 m         |         West–east section below each centre", 303, 39, 21, false);
        for (int i = 0; i < 10; i++) {
            int x = 67+i%5*244, y = 113+i/5*282, centre = (5+11*(i/5))*55+5+11*(i%5);
            int code = (int) forms[centre];
            key(g, x-4, y-15, code);
            for (int row = -1; row <= 1; row++) {
                for (int col = -1; col <= 1; col++) {
                    int left = x+(col+1)*52, top = y+(row+1)*52;
                    int sign = (int) z[centre+row*55+col]-100;
                    boolean middle = row == 0 && col == 0;
                    g.setColor(middle ? new Color(0x19354b) :
                            new Color(sign < 0 ? 0xacdcec : sign > 0 ? 0xffc08a : 0xf1f0e6));
                    g.fillRect(left, top, 49, 49);
                    if (middle) {
                        g.setColor(Color.WHITE);
                        g.fillOval(left+18, top+18, 13, 13);
                    } else DocImages.label(g, new String[]{"−","0","+"}[sign+1], left+15, top+34, 26, true);
                }
            }
            g.setStroke(new BasicStroke(3));
            g.setColor(BLUE);
            for (int k = -4; k < 4; k++) {
                g.drawLine(x+76+k*20, y+192-19*((int)z[centre+k]-100),
                        x+96+k*20, y+192-19*((int)z[centre+k+1]-100));
            }
            g.setColor(ORANGE);
            g.fillOval(x+71, y+187, 10, 10);
        }
        g.dispose();
        DocImages.save("morphometry/ten", image);
    }

    private static void profile(double[] z, double[] small, double[] large, double[] tpi) throws IOException {
        var image = new BufferedImage(1256, 726, BufferedImage.TYPE_INT_RGB);
        var g = DocImages.canvas(image);
        DocImages.label(g, "Elevation (m)", 24, 40, 26, true);
        DocImages.label(g, "3 m ridge", 414, 40, 24, true);
        DocImages.label(g, "13 m valley floor", 822, 40, 24, true);
        DocImages.label(g, "TPI (m)", 24, 376, 26, true);
        for (int i : new int[]{-2, 0, 2}) {
            for (int base : new int[]{135, 495}) {
                int y = base-35*i;
                DocImages.label(g, Integer.toString(base == 135 ? 100+i : i), 84, y+7, 22, false);
                g.setColor(new Color(0xd2dae0));
                g.drawLine(152, y, 1232, y);
            }
        }
        for (int x : new int[]{35, 85}) {
            g.setColor(new Color(0xc3cbd3));
            g.drawLine(152+9*x, 50, 152+9*x, 575);
        }
        for (int b = 0; b < 2; b++) {
            int y = 232+48*b;
            String radius = b == 0 ? "5 m" : "12 m";
            DocImages.label(g, radius + " radius", 16, y+24, 20, true);
            g.setColor(b == 0 ? BLUE : ORANGE);
            g.fillRect(464+b*193, 363, 46, 5);
            DocImages.label(g, radius, 520+b*193, 373, 22, true);
            for (int x = 0; x <= 120; x++) {
                int k = 30*121+x, px = 152+x*9;
                g.setColor(new Color(COLORS[(int)(b == 0 ? small[k] : large[k])]));
                g.fillRect(px-4, y, 9, 34);
                if (x == 0) continue;
                g.setStroke(new BasicStroke(4));
                if (b == 0) {
                    g.setColor(BLUE);
                    g.drawLine(px-9, 135-35*((int)z[k-1]-100), px, 135-35*((int)z[k]-100));
                }
                if (Double.isFinite(tpi[2*k+b-2]) && Double.isFinite(tpi[2*k+b])) {
                    g.setColor(b == 0 ? BLUE : ORANGE);
                    g.drawLine(px-9, 495-(int)Math.round(35*tpi[2*k+b-2]), px, 495-(int)Math.round(35*tpi[2*k+b]));
                }
            }
        }
        DocImages.label(g, "Column", 24, 608, 22, true);
        for (int x : new int[]{0, 20, 35, 60, 85, 100, 120}) DocImages.label(g, ""+x, (x == 120 ? 1201 : 140+9*x), 608, 22, false);
        int left = 24;
        for (int code : new int[]{0, 1, 3, 4, 8, 9}) {
            key(g, left, 681, code);
            left += 204;
        }
        g.dispose();
        DocImages.save("morphometry/valley", image);
    }

    private static void site(double[] fine, double[] level, double[] tpi) throws IOException {
        var image = new BufferedImage(1836, 1254, BufferedImage.TYPE_INT_RGB);
        var g = DocImages.canvas(image);
        for (int i = 0; i < 5; i++) {
            boolean classes = i < 2;
            int left = 16+(classes ? i : i-2)*612, top = classes ? 66 : 648;
            String title = classes ? "Geomorphons  ·  5 m  /  " + (i == 0 ? 1 : 3) + "°"
                    : "TPI  ·  " + new int[]{1,5,10}[i-2] + " m radius";
            DocImages.label(g, title, left, top-20, 30, true);
            for (int k = 0; k < fine.length; k++) {
                g.setColor(classes ? new Color(COLORS[(int)(i == 0 ? fine[k] : level[k])])
                        : DocImages.color(.5+tpi[3*k+i-2]/4, DocImages.SIGNED));
                g.fillRect(left+2*(k%290), top+2*(k/290), 2, 2);
            }
            point(g, left+291, top+243, -62, "A");
            point(g, left+305, top+231, 62, "B");
        }
        for (int code = 1; code <= 10; code++) key(g, 1260+(code-1)%2*270, 106+62*((code-1)/2), code);
        key(g, 1260, 416, 0);
        DocImages.label(g, "A   (145, 121)          B   (152, 115)", 1260, 502, 28, true);
        for (int i = 0; i <= 640; i++) {
            g.setColor(DocImages.color(i/640., DocImages.SIGNED));
            g.fillRect(336+i, 1174, 1, 21);
        }
        for (int i = -2; i <= 2; i++) DocImages.label(g, i+" m", 635+160*i, 1231, 25, false);
        DocImages.label(g, "swissALTI3D  ·  Solothurn  ·  ©swisstopo 2025", 1150, 1199, 25, false);
        g.dispose();
        DocImages.save("morphometry/site", image);
    }

    private static void point(Graphics2D g, int x, int y, int offset, String name) {
        for (int width : new int[]{7, 3}) {
            g.setColor(width == 7 ? Color.WHITE : Color.BLACK);
            g.setStroke(new BasicStroke(width));
            g.drawLine(x, y, x+offset, y-offset);
            g.fillOval(x-width, y-width, 2*width, 2*width);
        }
        g.setColor(Color.WHITE);
        g.fillOval(x+offset-19, y-offset-19, 38, 38);
        DocImages.label(g, name, x+offset-9, y-offset+9, 24, true);
    }
}
