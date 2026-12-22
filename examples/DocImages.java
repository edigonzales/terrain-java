import ch.so.agi.raster.RasterReader;
import ch.so.agi.raster.RasterSamples;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;

/** Handbook figures only. Run with ./gradlew docImages. */
public final class DocImages {
    private static final Path IMAGES = Path.of("docs/images");
    private static final Color INK = new Color(0x142d43);
    private static final Color NODATA = new Color(0xbac2c8);
    private static final int[] COLORS = {0x133557, 0x135878, 0x158385, 0x59ac89, 0xb7d68b, 0xffe792};
    private static final int WIDTH = 580, HEIGHT = 484, TOP = 70;
    private static final Set<String> generated = new HashSet<>();

    private static final int[] GREY = {0x000000, 0xffffff};
    static final int[] SIGNED = {0x135878, 0x54a7bc, 0xf5f3e9, 0xe49253, 0x892d40};
    private static final int[] COMPASS = {0x433880, 0x008b9f, 0xe9cb58, 0xcd524d, 0x433880};

    public static void main(String[] args) throws IOException {
        Path dir = Files.createTempDirectory(Path.of("build"), "doc-images-");
        try {
            Slope.run(dir);
            figure(dir, "morphometry/slope", 4, new Panel("hill", "Elevation (m)", 500, 580),
                    new Panel("slope", "Slope (°)", 0, 60));
            LocalTerrain.run(dir);
            figure(dir, "morphometry/gradients", 2, new Panel("central", "Central differences (°)", 0, 80),
                    new Panel("horn", "Horn (°)", 0, 80));
            figure(dir, "morphometry/edges", 20, new Panel("central", "Strict (°)", 0, 20),
                    new Panel("edges", "Extrapolated (°)", 0, 20));
            figure(dir, "morphometry/direction", 2, new Panel("aspect", "Downhill azimuth (°)", 0, 360, 0, COMPASS),
                    new Panel("normals", "Upward component", 0, 1, 2, COLORS));
            figure(dir, "morphometry/curvature", 2, new Panel("profile", "Profile (1/m)", -1, 1),
                    new Panel("plan", "Plan (1/m)", -1, 1));
            figure(dir, "morphometry/texture", 2, new Panel("wilson", "TRI · Wilson (m)", 0, 1),
                    new Panel("roughness", "Roughness (m)", 0, 1));
            figure(dir, "morphometry/position", 2, new Panel("near", "TPI · 1 m radius (m)", -0.5, 0.5),
                    new Panel("far", "TPI · 5 m radius (m)", -0.5, 0.5));

            FormImages.run(dir);
            ReliefExamples.run(dir, dir.resolve("hill.tif"));
            figure(dir, "relief/hillshade", 4, new Panel("northwest", "Northwest · 315°", 0, 1),
                    new Panel("southeast", "Southeast · 135°", 0, 1));
            figure(dir, "relief/stack", 2, new Panel("four", "East · band 1", 0, 1, 1, COLORS),
                    new Panel("four", "West · band 3", 0, 1, 3, COLORS));
            figure(dir, "relief/mean", 2, new Panel("equal", "Four equal weights", 0, 1),
                    new Panel("weighted", "East 25% · West 75%", 0, 1));
            figure(dir, "relief/slrm", 2, new Panel("local5", "SLRM · 5 m radius (m)", -2, 2),
                    new Panel("local10", "SLRM · 10 m radius (m)", -2, 2));

            Archaeology.run(dir);
            figure(dir, "relief/sky", 2, new Panel("sky5", "SVF · 5 m", 0, 1),
                    new Panel("sky10", "SVF · 10 m", 0, 1));
            figure(dir, "relief/asvf", 4, new Panel("east", "ASVF · east", 0, 1),
                    new Panel("west", "ASVF · west", 0, 1));
            figure(dir, "relief/openness", 4, new Panel("positive", "Positive openness (°)", 50, 130, 0, SIGNED),
                    new Panel("negative", "Negative openness (°)", 50, 130, 0, SIGNED));
            figure(dir, "relief/vat", 2, new Panel("combined", "Combined", 0, 1, 0, GREY),
                    new Panel("general", "General", 0, 1, 0, GREY), new Panel("flat", "Flat", 0, 1, 0, GREY));
            figure(dir, "relief/components", 2, new Panel("light", "Hillshade", 0, 1, 0, GREY),
                    new Panel("inclination", "Slope (°)", 0, 50), new Panel("open5", "Positive openness (°)", 68, 93),
                    new Panel("sky5", "SVF", 0.7, 1));
            figure(dir, "relief/red", 2, new Panel("red20", "Simple Red Relief · 20 m", 0, 1),
                    new Panel("red12", "Simple Red Relief · 12 m", 0, 1));

            Scales.run(dir);
            figure(dir, "relief/cloud", 2, new Panel("surface", "Surface elevation (m)", 440, 484),
                    new Panel("cloud", "Overcast sky · 10 m", 0, 1, 0, GREY));
            figure(dir, "relief/shadow", 4, new Panel("uniform", "Uniform sky", 0, 1, 0, GREY),
                    new Panel("sun", "50% sky + 50% sun from east", 0, 1, 0, GREY));
            figure(dir, "relief/dominance", 2, new Panel("terrain", "Ground elevation (m)", 440, 470),
                    new Panel("dominance", "Local dominance · neutral at 1", 0, 2, 0, SIGNED));
            figure(dir, "relief/height", 4, new Panel("observer", "Observer at 1.7 m", 0, 6),
                    new Panel("raised", "Observer at 5 m", 0, 6));
            figure(dir, "relief/msrm", 2, new Panel("terrain", "Ground elevation (m)", 440, 470),
                    new Panel("msrm", "Multi-scale relief (m)", -0.4, 0.4));
            figure(dir, "relief/width", 4, new Panel("fine-msrm", "0.5 m grid · relief (m)", -0.3, 0.3),
                    new Panel("coarse-msrm", "2 m grid · relief (m)", -0.3, 0.3));
            figure(dir, "relief/mstp", 4, new Panel("position", "Local · 2–6 m", -2, 2, 0, SIGNED),
                    new Panel("position", "Meso · 8–16 m", -2, 2, 1, SIGNED),
                    new Panel("position", "Broad · 20–40 m", -2, 2, 2, SIGNED),
                    new Panel("position-color", "MSTP colour", 0, 1));
            figure(dir, "relief/sign", 4, new Panel("banks", "Signed local deviation", -2, 2, 0, SIGNED),
                    new Panel("banks-color", "MSTP colour", 0, 1));

            AdvancedRelief.run(dir);
            figure(dir, "relief/e4mstp", 4, new Panel("plain-mstp", "MSTP", 0, 1),
                    new Panel("e4", "Enhanced MSTP", 0, 1));
            figure(dir, "relief/pca", 2, new Panel("scores", "PC1 · score", -1, 1, 0, SIGNED),
                    new Panel("scores", "PC2 · score", -1, 1, 1, SIGNED),
                    new Panel("scores", "PC3 · score", -1, 1, 2, SIGNED),
                    new Panel("components", "Principal components", 0, 1));
            figure(dir, "relief/prism", 2, new Panel("lights", "RGB hillshade", 0, 1),
                    new Panel("prism", "Enhanced prismatic openness", 0, 1));

            Occlusion.run(dir);
            var direct = new Panel("direct", "Raytracing · 128 rays", 0, 1, 0, GREY);
            figure(dir, "relief/ambient", 2, new Panel("surface", "Surface elevation (m)", 440, 484), direct);
            figure(dir, "relief/cog", 2, new Panel("light-cog", "Original · 0.5 m", 0, 1, 0, GREY),
                    new Panel("overview", "First overview · 1 m", 0, 1, 0, GREY));
            figure(dir, "relief/horizon", 2, direct, new Panel("horizon", "Horizon · 32 directions", 0, 1, 0, GREY),
                    new Panel("difference", "Horizon minus raytracing", -0.06, 0.06));
            figure(dir, "relief/reflection", 4, new Panel("street-direct", "Direct light", 0, 1, 0, GREY),
                    new Panel("street-bounce", "One reflection · 60% retained", 0, 1, 0, GREY));

            change(dir, "delta", Earthworks.fourCells(dir));
            change(dir, "earthworks", Earthworks.solothurn(dir));
            SurveyImages.run(dir);
            VisibilityImages.run(dir);
            RunoffImages.run(dir);
            CatchmentImages.run(dir);
            DrainageImages.run(dir);
            SolarImages.run(dir);
        } finally {
            try (var files = Files.list(dir)) {
                for (Path file : files.toList()) Files.delete(file);
            }
            Files.delete(dir);
        }
        var expected = new HashSet<String>();
        var image = Pattern.compile("image::?([^\\[]+)\\[");
        try (var files = Files.walk(Path.of("docs"))) {
            for (Path file : files.filter(p -> p.toString().endsWith(".adoc")).toList()) {
                var match = image.matcher(Files.readString(file));
                while (match.find()) expected.add(match.group(1));
            }
        }
        if (!generated.equals(expected)) {
            throw new IOException("Handbook references " + expected + " but generated " + generated);
        }
    }

    private record Panel(String file, String title, double min, double max, int band, int[] palette) {
        Panel(String file, String title, double min, double max) {
            this(file, title, min, max, 0, min < 0 ? SIGNED : COLORS);
        }
    }

    private static void figure(Path dir, String name, int scale, Panel... panels) throws IOException {
        boolean markHill = name.equals("morphometry/slope");
        int columns = panels.length == 3 ? 3 : 2;
        var image = new BufferedImage(32 + 612 * columns, panels.length == 4 ? 1344 : 684, BufferedImage.TYPE_INT_RGB);
        var g = image.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, image.getWidth(), image.getHeight());
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            for (int i = 0; i < panels.length; i++) {
                int row = i / columns;
                g.translate(0, row * 660);
                panel(dir, scale, g, 32 + i % columns * 612, panels[i], name);
                g.translate(0, -row * 660);
            }
            boolean synthetic = markHill || name.equals("relief/hillshade") || name.equals("relief/asvf")
                    || name.equals("relief/openness") || name.equals("relief/reflection")
                    || name.equals("relief/shadow") || name.equals("relief/height")
                    || name.equals("relief/width") || name.equals("relief/sign");
            if (!synthetic) label(g, "©swisstopo", image.getWidth() - 136, image.getHeight() - 11, 18, false);
        } finally {
            g.dispose();
        }
        save(name, image);
    }

    private static void change(Path dir, String name, Earthworks.Comparison comparison) throws IOException {
        boolean simulation = name.equals("earthworks");
        var image = new BufferedImage(1256, 684, BufferedImage.TYPE_INT_RGB);
        var g = image.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, image.getWidth(), image.getHeight());
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            if (simulation) {
                panel(dir, 2, g, 32, new Panel(name, "Simulated change (m)", -2, 2), name);
                label(g, "Original DEM ©swisstopo", 994, 670, 18, false);
            } else {
                label(g, "Height change (m)", 32, 45, 32, true);
                try (var reader = RasterReader.open(dir.resolve(name + ".tif"))) {
                    var values = reader.readBand(0, 0, 0, 2, 2);
                    for (int i = 0; i < 4; i++) {
                        int x = 78 + i % 2 * 246, y = TOP + i / 2 * 246;
                        double v = values.value(i);
                        g.setColor(color((v + 2) / 4, SIGNED));
                        g.fillRect(x, y, 240, 240);
                        String text = Double.isNaN(v) ? "NoData" : String.format(Locale.ROOT, "%+.2f", v);
                        g.setFont(new Font("SansSerif", Font.BOLD, 40));
                        g.setColor(Math.abs(v) > 1 ? Color.WHITE : INK);
                        g.drawString(text, x + 120 - g.getFontMetrics().stringWidth(text) / 2, y + 134);
                    }
                }
                label(g, "Each cell covers 4 m². Zero means no change.", 32, 616, 24, false);
            }
            label(g, "Cut and fill (m³)", 670, 45, 32, true);
            var all = comparison.all();
            double max = Math.max(all.cutM3(), all.fillM3());
            int y = 110;
            for (var b : java.util.List.of(all, comparison.filtered())) {
                label(g, "Threshold " + b.thresholdMetres() + " m", 670, y, 26, true);
                bar(g, y + 25, "Cut", b.cutM3(), max, SIGNED[0]);
                bar(g, y + 82, "Fill", b.fillM3(), max, SIGNED[4]);
                label(g, String.format(Locale.ROOT, "Net change   %+.0f m³", b.netM3()), 670, y + 170, 25, true);
                y += 250;
            }
            label(g, String.format(Locale.ROOT, "Valid area  %.0f m²      Missing  %.0f m²",
                    all.validAreaM2(), all.missingAreaM2()), 670, 616, 24, false);
        } finally {
            g.dispose();
        }
        save("change/" + name, image);
    }

    private static void bar(Graphics2D g, int y, String name, double volume, double max, int rgb) {
        label(g, name, 670, y + 27, 24, false);
        g.setColor(new Color(rgb));
        g.fillRect(740, y, (int) Math.round(365 * volume / max), 35);
        label(g, String.format(Locale.ROOT, "%.0f", volume), 1130, y + 27, 24, true);
    }

    static Graphics2D canvas(BufferedImage image) {
        var g = image.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, image.getWidth(), image.getHeight());
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        return g;
    }

    static void save(String name, BufferedImage image) throws IOException {
        String relative = name + ".png";
        Path file = IMAGES.resolve(relative);
        Files.createDirectories(file.getParent());
        if (!generated.add(relative) || !ImageIO.write(image, "png", file.toFile())) {
            throw new IOException("Could not generate " + file);
        }
        System.out.println(file);
    }

    private static void panel(Path dir, int scale, Graphics2D g, int left, Panel panel, String figure) throws IOException {
        boolean overview = panel.file.equals("overview");
        if (overview) scale *= 2;
        int columns = WIDTH / scale;
        boolean crop = figure.equals("relief/mstp") || figure.equals("relief/e4mstp");
        int x0 = crop ? 72 : 0;
        int y0 = crop ? 60 : 0;
        RasterSamples values;
        Path input = switch (panel.file) {
            case "surface" -> Occlusion.DSM;
            case "terrain" -> Scales.DEM;
            case "overview" -> dir.resolve("light-cog.tif");
            case "difference" -> dir.resolve("horizon.tif");
            default -> dir.resolve(panel.file + ".tif");
        };
        try (var reader = RasterReader.open(input)) {
            if (reader.metadata().photometricInterpretation() == 2) {
                int w = Math.min(columns, reader.metadata().width());
                int h = Math.min(HEIGHT / scale, reader.metadata().height());
                var data = reader.readBands(x0, y0, w, h);
                label(g, panel.title, left, 45, 32, true);
                var rgb = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
                for (int i = 0; i < w * h; i++) {
                    int j = 4 * i;
                    int pixel = data.value(j + 3) == 0 ? NODATA.getRGB()
                            : (int) data.value(j) << 16 | (int) data.value(j + 1) << 8 | (int) data.value(j + 2);
                    rgb.setRGB(i % w, i / w, pixel);
                }
                g.drawImage(rgb, left, TOP, WIDTH, h * WIDTH / w, null);
                if (figure.equals("relief/prism")) {
                    label(g, "RGB lights at 315°, 22.5° and 90°", left, 576, 24, true);
                    label(g, panel.file.equals("lights") ? "No openness overlay." : "Two overlays at 50% each · 5 m radius.",
                            left, 616, 24, false);
                } else if (panel.file.equals("components")) {
                    label(g, "Red, green, blue show PC1, PC2, PC3.", left, 576, 24, true);
                    label(g, "Each spans ±2 standard deviations.", left, 616, 24, false);
                } else if (panel.file.equals("e4")) {
                    label(g, "MSTP overlay at 90%", left, 576, 24, true);
                    label(g, "Slope, dominance and horizon below.", left, 616, 24, false);
                } else if (panel.file.endsWith("-color") || panel.file.equals("plain-mstp")) {
                    label(g, "Red: broad   Green: meso   Blue: local", left, 576, 24, true);
                    label(g, "Brightness shows magnitude only.", left, 616, 24, false);
                } else {
                    label(g, "Red indicates steep slopes.", left, 576, 24, true);
                    label(g, "Cyan lows and pale highs show local relief.", left, 616, 24, false);
                }
                return;
            }
            values = overview ? reader.readOverviewBand(0, panel.band, x0, y0, columns, HEIGHT / scale)
                    : reader.readBand(panel.band, x0, y0, columns, HEIGHT / scale);
        }
        if (panel.file.equals("difference")) {
            try (var reader = RasterReader.open(dir.resolve("direct.tif"))) {
                var direct = reader.readBand(0, 0, 0, columns, HEIGHT / scale);
                for (int i = 0; i < values.size(); i++) values.doubles()[i] -= direct.value(i);
            }
        }
        label(g, panel.title, left, 45, 32, true);
        double range = panel.max - panel.min;
        for (int i = 0; i < values.size(); i++) {
            g.setColor(color((values.value(i) - panel.min) / range, panel.palette));
            g.fillRect(left + scale * (i % columns), TOP + scale * (i / columns), scale, scale);
        }
        if (figure.equals("relief/ambient") || figure.equals("relief/cloud")) {
            String format = panel.file.equals("surface") ? "%.1f m" : "%.4f";
            mark(g, left + 145 * scale + 1, TOP + 121 * scale + 1, false,
                    String.format(Locale.ROOT, format, values.value(121 * columns + 145)));
        }
        if (figure.equals("morphometry/slope")) {
            for (int col : new int[]{72, 92}) {
                double value = values.value(60 * columns + col);
                String text = String.format(Locale.ROOT, panel.min == 500 ? "%.1f m" : "%.2f°", value);
                mark(g, left + col * scale + 2, TOP + 60 * scale + 2, col == 72, text);
            }
        }
        for (int i = 0; i < WIDTH; i++) {
            g.setColor(color((double) i / (WIDTH - 1), panel.palette));
            g.fillRect(left + i, 580, 1, 24);
        }
        for (int i = 0; i <= 4; i++) {
            double value = panel.min + i * range / 4;
            String tick = java.math.BigDecimal.valueOf(value).setScale(3, java.math.RoundingMode.HALF_UP)
                    .stripTrailingZeros().toPlainString();
            g.setFont(new Font("SansSerif", Font.PLAIN, 24));
            int width = g.getFontMetrics().stringWidth(tick);
            int x = Math.clamp(i * WIDTH / 4 - width / 2, 0, WIDTH - width);
            label(g, tick, left + x, 639, 24, false);
        }
    }

    static Color color(double t, int[] palette) {
        if (Double.isNaN(t)) return NODATA;
        double h = Math.clamp(t, 0, 1) * (palette.length - 1);
        int i = Math.min(palette.length - 2, (int) h);
        var a = new Color(palette[i]);
        var b = new Color(palette[i + 1]);
        return new Color((int) (a.getRed() * (1 - h + i) + b.getRed() * (h - i)),
                (int) (a.getGreen() * (1 - h + i) + b.getGreen() * (h - i)),
                (int) (a.getBlue() * (1 - h + i) + b.getBlue() * (h - i)));
    }

    private static void mark(Graphics2D g, int x, int y, boolean summit, String text) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int tx = summit ? x - 89 : x + 45;
        int ty = summit ? y - 74 : y + 77;
        int start = summit ? tx - 96 : tx - 7;
        g.setColor(Color.WHITE);
        g.fillOval(x - 9, y - 9, 18, 18);
        g.setStroke(new BasicStroke(4));
        g.drawLine(x, y, tx, ty);
        g.setColor(INK);
        g.fillOval(x - 6, y - 6, 12, 12);
        g.setStroke(new BasicStroke(2));
        g.drawLine(x, y, tx, ty);
        g.setColor(Color.WHITE);
        g.fillRoundRect(start, ty - 22, 113, 43, 9, 9);
        label(g, text, start + 10, ty + 8, 23, true);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
    }

    static void label(Graphics2D g, String text, int x, int y, int size, boolean bold) {
        g.setFont(new Font("SansSerif", bold ? Font.BOLD : Font.PLAIN, size));
        g.setColor(INK);
        g.drawString(text, x, y);
    }
}
