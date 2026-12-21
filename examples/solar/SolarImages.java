import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Locale;

class SolarImages {
    private static final int[] SCALE = {0x152d4b, 0x18657d, 0x44a997, 0xf5d672, 0xff943c};
    private static final int[] MASK = {0xffda77, 0x152d4b};
    private static final Color JUNE = new Color(0xc55317), WINTER = new Color(0x166e92);
    private static final String[] PARTS = {"Direct", "Diffuse", "Total"};

    static void run(Path dir) throws IOException {
        var r = Sunlight.run(dir);
        profile(r.ridge());
        maps("masks", new String[]{"DTM", "DSM"}, 1, "", r.dtm().shadow(), r.dsm().shadow());
        paths(r, false);
        maps("hours", new String[]{"DTM", "DSM"}, 16, "h", r.dtm().hours(), r.dsm().hours());
        paths(r, true);
        plane(r.flat());
        maps("power", PARTS, 900, "W/m²", r.low(), r.high());
        maps("energy", PARTS, 12000, "Wh/m²", r.energy());
    }

    private static void maps(String name, String[] labels, int max, String unit, double[]... data) throws IOException {
        boolean mask = max == 1;
        int cols = labels.length, rows = cols == 3 ? data.length : 1;
        int scale = mask ? 2 : cols == 3 ? 6 : 9;
        int w = mask ? 580 : 65*scale, h = mask ? 484 : w;
        int width = (w+24)*cols+24, bottom = (h+94)*rows;
        var image = new BufferedImage(width, bottom+80, BufferedImage.TYPE_INT_RGB);
        var g = DocImages.canvas(image);
        for (int j=0;j<rows;j++) for (int i=0;i<cols;i++) {
            int left = 24+i*(w+24), top = 56+j*(h+94);
            int bands = cols == 3 ? 3 : 1;
            var values = data[cols == 3 ? j : i];
            int band = bands == 1 ? 0 : i;
            String prefix = rows == 1 ? "" : j == 0 ? "30°   " : "60°   ";
            DocImages.label(g,prefix+labels[i],left,top-16,28,true);
            for (int y=0;y<h/scale;y++) for (int x=0;x<w/scale;x++) {
                double v = values[bands*(y*(w/scale)+x)+band];
                g.setColor(DocImages.color(v/max,mask ? MASK : SCALE));
                g.fillRect(left+x*scale,top+y*scale,scale,scale);
            }
            int x = left+(mask ? 291 : w/2), y = top+(mask ? 243 : h/2);
            for (int k=0;k<2;k++) {
                g.setStroke(new BasicStroke(k == 0 ? 5 : 2));
                g.setColor(k == 0 ? Color.WHITE : Color.BLACK);
                g.drawOval(x-10,y-10,20,20);
            }
            double v = values[(mask ? 121*290+145 : Sunlight.CENTRE)*bands+band];
            String text = mask ? (v == 1 ? "Shadow" : "Sun") : String.format(Locale.ROOT,"%.2f %s",v,unit);
            DocImages.label(g,"○   "+text,left,top+h+29,23,false);
        }
        if (mask) {
            String[] names = {"Sun   0", "Shadow   1", "NoData"};
            for (int i=0;i<3;i++) {
                g.setColor(DocImages.color(i == 2 ? Double.NaN : i,MASK));
                g.fillRect(24+220*i,bottom+24,36,26);
                DocImages.label(g,names[i],76+220*i,bottom+46,22,false);
            }
        } else {
            for (int x=0;x<660;x++) {
                g.setColor(DocImages.color(x/659.,SCALE));
                g.fillRect(24+x,bottom+16,1,18);
            }
            for (int i=0;i<=4;i++) DocImages.label(g,""+max*i/4,24+165*i,bottom+61,20,false);
            DocImages.label(g,unit,760,bottom+60,22,true);
        }
        DocImages.label(g,"©swisstopo",width-145,bottom+60,18,false);
        g.dispose();
        DocImages.save("solar/"+name,image);
    }

    private static void paths(Sunlight.Results r, boolean steps) throws IOException {
        var image = new BufferedImage(1256,550,BufferedImage.TYPE_INT_RGB);
        var g = DocImages.canvas(image);
        DocImages.label(g,steps ? "21 June   ·   DSM horizon at (145, 121)" : "Solothurn   ·   Solar elevation (°)",36,42,30,true);
        for (int a=0;a<=360;a+=60) {
            int x=80+3*a;
            g.setColor(new Color(0xe2e7ee));
            g.drawLine(x,70,x,430);
            DocImages.label(g,a+"°",x-13,457,18,false);
        }
        for (int h=0;h<=90;h+=15) {
            int y=430-4*h;
            g.setColor(new Color(0xd2dbe4));
            g.drawLine(80,y,1160,y);
            DocImages.label(g,h+"°",30,y+6,18,false);
        }
        if (steps) {
            g.setColor(new Color(0x38677a));
            for (int i=0;i<360;i++) {
                int height=(int)Math.max(0,Math.round(4*r.horizon()[i]));
                g.fillRect(80+3*i,430-height,3,height);
            }
            DocImages.label(g,String.format(Locale.ROOT,"600 s → %.0f min      300 s → %.0f min      150 s → %.0f min",
                    r.steps()[0],r.steps()[1],r.steps()[2]),80,498,24,true);
            DocImages.label(g,"Grid azimuth (°)   ·   Elevation (°)   ·   ©swisstopo",80,532,20,false);
        } else DocImages.label(g,"Azimuth clockwise from true north (°)    ·    Dots mark 12:00 UTC",80,517,24,false);
        var paths = Sunlight.paths();
        for (int j=0;j<(steps ? 1 : 2);j++) {
            g.setStroke(new BasicStroke(5));
            int prevX=0, prevY=0;
            for (int i=0;i<paths[j].length;i++) {
                var p=paths[j][i];
                if (p.elevationDegrees() < 0) continue;
                int x=80+(int)Math.round(3*(steps ? p.gridAzimuthDegrees() : p.trueAzimuthDegrees()));
                int y=430-(int)Math.round(4*p.elevationDegrees());
                g.setColor(j==0 ? JUNE : WINTER);
                if (prevX!=0) g.drawLine(prevX,prevY,x,y);
                if (i==144) {
                    g.fillOval(x-9,y-9,18,18);
                    String label=j==0 ? "21 June" : "21 December";
                    DocImages.label(g,label+"   "+String.format(Locale.ROOT,"%.2f°",p.elevationDegrees()),x+12,y-13,22,true);
                }
                prevX=x;
                prevY=y;
            }
        }
        g.dispose();
        DocImages.save(steps ? "solar/steps" : "solar/paths",image);
    }

    private static void profile(double[] shadow) throws IOException {
        var image = new BufferedImage(1256,454,BufferedImage.TYPE_INT_RGB);
        var g = DocImages.canvas(image);
        DocImages.label(g,"Sun from the east   ·   Height above the observer (m)",36,45,29,true);
        for (int i=0;i<3;i++) {
            int x=40+406*i, y=360;
            g.setColor(new Color(0x38677a));
            g.fillPolygon(new int[]{x,x+162,x+180,x+198,x+360,x+360,x},
                    new int[]{y,y,y-180,y,y,y+6,y+6},7);
            int h=44+i;
            g.setStroke(new BasicStroke(3));
            g.setColor(shadow[i]==1 ? WINTER : JUNE);
            g.drawLine(x,y,x+240,y-(int)Math.round(240*Math.tan(Math.toRadians(h))));
            g.fillOval(x-5,y-5,10,10);
            DocImages.label(g,h+"°   "+(shadow[i]==1 ? "Shadow" : "Sun"),x,100,25,true);
            DocImages.label(g,"10 m",x+94,188,21,false);
            for (int k=0;k<3;k++) DocImages.label(g,10*k+" m",x+160*k,404,20,false);
        }
        g.dispose();
        DocImages.save("solar/ridge",image);
    }

    private static void plane(double[] power) throws IOException {
        var image = new BufferedImage(1256,375,BufferedImage.TYPE_INT_RGB);
        var g = DocImages.canvas(image);
        DocImages.label(g,"Horizontal surface   ·   Sun at 30°   ·   W/m²",40,56,30,true);
        for (int i=0;i<3;i++) {
            int y=100+90*i;
            DocImages.label(g,PARTS[i],40,y+32,25,true);
            g.setColor(new Color(SCALE[i==0 ? 4 : i==1 ? 2 : 0]));
            int w=(int)Math.round(power[i]*1.8);
            g.fillRect(180,y,w,44);
            DocImages.label(g,Math.round(power[i])+" W/m²",196+w,y+32,24,true);
        }
        g.dispose();
        DocImages.save("solar/plane",image);
    }
}
