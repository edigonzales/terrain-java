import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Locale;

final class DrainageImages {
    private static final int[] FLOW = {0xf4f4e8, 0x83cabc, 0x207c8e, 0x133557};
    private static final int[] RISE = {0xfff7dc, 0xf3a653, 0x892d40};
    private static final int[] LOW = {0x066486, 0xfff7dc};
    private static final Color END = new Color(0xc33452);

    static void run(Path dir) throws IOException {
        pathway(DrainageExamples.pathway(dir));
        split(DrainageExamples.split(dir));
        var site = DrainageExamples.site();
        maps(site, true);
        maps(site, false);
    }

    private static void pathway(DrainageExamples.Pathway path) throws IOException {
        var image = new BufferedImage(1100, 285, BufferedImage.TYPE_INT_RGB);
        var g = DocImages.canvas(image);
        String[] titles = {"Elevation (m)", "D8 direction", "Stream mask", "HAND (m)"};
        for (int k = 0; k < 4; k++) {
            int left = 18 + k*270;
            DocImages.label(g, titles[k], left, 35, 22, true);
            for (int i = 0; i < 15; i++) {
                int x = left + i%5*50, y = 54 + i/5*52;
                boolean stream = path.streams()[i] == 1;
                double h = path.hand()[i];
                g.setColor(switch (k) {
                    case 0 -> DocImages.color((path.heights()[i]-6)/14, RISE);
                    case 3 -> DocImages.color(h/14, RISE);
                    default -> new Color(stream ? 0x8cd4d9 : 0xe6eff2);
                });
                g.fillRect(x,y,48,50);
                String text = switch (k) {
                    case 0 -> Integer.toString((int) path.heights()[i]);
                    case 1 -> switch ((int) path.arrows()[i]) {
                        case 0 -> "·";
                        case 1 -> "↗";
                        case 2 -> "→";
                        case 128 -> "↑";
                        default -> throw new IllegalStateException();
                    };
                    case 2 -> stream ? "1" : "0";
                    default -> Double.isNaN(h) ? "–" : Integer.toString((int) h);
                };
                centre(g, text, x+24,y+33,k == 1 ? 28 : 21);
            }
        }
        DocImages.label(g, "From (0, 0) follow the top row to (3, 0).     10 − 7 = 3 m", 18,252,20,true);
        DocImages.label(g, "·  End       –  No stream reached", 750,252,19,false);
        g.dispose();
        DocImages.save("hydrology/connected", image);
    }

    private static void centre(Graphics2D g, String text, int x, int y, int size) {
        g.setFont(new Font("SansSerif", Font.BOLD, size));
        DocImages.label(g, text, x-g.getFontMetrics().stringWidth(text)/2,y,size,true);
    }

    private static void split(DrainageExamples.Split[] splits) throws IOException {
        var image = new BufferedImage(1060, 413, BufferedImage.TYPE_INT_RGB);
        var g = DocImages.canvas(image);
        DocImages.label(g, "Equivalent cells   ·   each cell adds 1", 25,33,23,true);
        for (int k = 0; k < 2; k++) {
            int x = 25+515*k;
            var row = splits[k].row();
            var diamond = splits[k].diamond();
            DocImages.label(g, "p = "+(k+1), x,76,22,true);
            centre(g, "9 m     ←     10 m     →     8 m", x+237,79,19);
            for (int i=0; i<3; i++) {
                g.setColor(DocImages.color((row[i]-1)/2, FLOW));
                g.fillRoundRect(x+78+i*108,92,104,46,9,9);
                centre(g, fmt(row[i]),x+130+i*108,123,21);
            }
            centre(g, "Ends   "+fmt(row[0])+" + "+fmt(row[2])+" = "+fmt(row[0]+row[2]),x+237,170,19);
            g.setColor(new Color(0x207c8e));
            g.setStroke(new BasicStroke(3));
            g.drawPolygon(new int[]{x+237,x+120,x+237,x+354},new int[]{217,275,333,275},4);
            for (int i : new int[]{1,3,5,7}) {
                int cx = x+120+i%3*117, cy=217+i/3*58;
                g.setColor(DocImages.color(diamond[i]/8,FLOW));
                g.fillRoundRect(cx-46,cy-21,92,42,9,9);
                centre(g,fmt(diamond[i]),cx,cy+7,20);
            }
            centre(g,"South end   "+fmt(diamond[7]),x+237,389,19);
        }
        g.dispose();
        DocImages.save("hydrology/split",image);
    }

    private static String fmt(double v) {
        return String.format(Locale.ROOT,"%.3f",v);
    }

    private static Color scale(boolean hand, double value) {
        if (hand) return value < 0 ? DocImages.color(value+1,LOW) : DocImages.color(value/14,RISE);
        return DocImages.color(Math.log(value)/Math.log(35000), FLOW);
    }

    private static void maps(DrainageExamples.Site site, boolean hand) throws IOException {
        var image = new BufferedImage(1220, 663, BufferedImage.TYPE_INT_RGB);
        var g = DocImages.canvas(image);
        for (int k=0; k<2; k++) {
            int left = 20+600*k;
            double[] values = hand ? (k == 0 ? site.filled() : site.original()) : (k == 0 ? site.stopped() : site.routed());
            var codes = k == 0 ? site.stoppedD8() : site.routedD8();
            int ends = 0;
            for (int i=0; i<values.length; i++) {
                boolean end = !hand && codes[i] == 0;
                if (end) ends++;
                g.setColor(end ? END : scale(hand,values[i]));
                g.fillRect(left+i%290*2,56+i/290*2,2,2);
            }
            String title = hand ? (k == 0 ? "Filled" : "Original") + "   ·   HAND (m)"
                    : (k == 0 ? "Stop" : "Route") + "   ·   "+ends+" ends";
            DocImages.label(g,title,left,36,24,true);
            int start = hand ? 135*290+77 : 241*290+210;
            int end = start;
            if (hand) {
                g.setStroke(new BasicStroke(3));
                int[] offsets = {-289,1,291,290,289,-1,-291,-290};
                while (site.streams()[end] == 0) {
                    int next = end+offsets[Integer.numberOfTrailingZeros((int)site.routedD8()[end])];
                    g.setColor(Color.BLACK);
                    g.drawLine(left+end%290*2+1,57+end/290*2,left+next%290*2+1,57+next/290*2);
                    end = next;
                }
            }
            int radius = hand ? 4 : 7;
            for (int i : hand ? new int[]{start,end} : new int[]{start}) {
                int x = left+i%290*2+1-radius, y = 57+i/290*2-radius;
                g.setStroke(new BasicStroke(4));
                g.setColor(Color.WHITE);
                g.drawOval(x,y,2*radius,2*radius);
                g.setStroke(new BasicStroke(2));
                g.setColor(Color.BLACK);
                g.drawOval(x,y,2*radius,2*radius);
            }
            String value = hand ? "(77, 135) → ("+end%290+", "+end/290+")     "+fmt(values[start])+" m"
                    : "(210, 241)     "+fmt(values[start])+" equivalent cells";
            DocImages.label(g,value,left,578,21,true);
        }
        for (int x=0; x<580; x++) {
            double t=x/579.;
            g.setColor(scale(hand,hand ? t*15-1 : Math.pow(35000,t)));
            g.fillRect(20+x,601,1,17);
        }
        for (int v : hand ? new int[]{-1,0,4,9,14} : new int[]{1,10,100,1000,35000}) {
            double t=hand ? (v+1)/15. : Math.log(v)/Math.log(35000);
            centre(g,""+v,20+(int)(579*t),644,16);
        }
        DocImages.label(g,hand ? "Metres   ·   grey marks paths without a stream"
                : "Equivalent cells (log scale)   ·   red marks ends",620,623,20,false);
        g.dispose();
        DocImages.save(hand ? "hydrology/hand-site" : "hydrology/mfd-site",image);
    }
}
