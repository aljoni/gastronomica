package org.gastronomica.research;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;

/** Cell means from the 320-column wave. The chart has no role in the solver. */
final class TraceProfile {
    private final StringBuilder svg = new StringBuilder();

    private void add(String pattern, Object... v) {
        svg.append(String.format(Locale.ROOT,pattern,v)).append('\n');
    }

    private void curve(double[][] rows, int k, int minus, int base, double scale, String colour, boolean dash) {
        StringBuilder d = new StringBuilder();
        for (int i = 0; i < rows.length; i++) {
            double v = rows[i][k] - (minus < 0 ? 0 : rows[i][minus]);
            d.append(i == 0 ? "M90 " : "V").append(Math.round(100*(base - scale*v))*.01)
                    .append("H").append(90+12*(i+1));
        }
        add("<path fill=\"none\" stroke=\"%s\" stroke-width=\"3\" %s d=\"%s\"/>",
                colour,dash ? "stroke-dasharray=\"6 4\"" : "",d);
    }

    private void legend(int x, int y, String name, String colour, boolean dash) {
        add("<path d=\"M%d %dh32\" stroke-width=\"3\" stroke=\"%s\" %s/>",x,y,colour,
            dash ? "stroke-dasharray=\"6 4\"" : "");
        add("<text x=\"%d\" y=\"%d\">%s</text>",x+40,y+5,name);
    }

    private void chart(double[][] rows) {
        String ink = "#203442", teal = "#008779", red = "#b84a17", blue = "#2956aa", purple = "#812ba4";
        add("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"1000\" height=\"562\" viewBox=\"0 0 1000 562\">");
        add("<title>Travelling wave after 3 mm, 320 columns</title>");
        add("<desc>The depth agrees closely except around the front. The donor method spreads the label "
                + "behind its exact boundary at 21 mm. The two-state method reduces that error.</desc>");
        add("<rect width=\"1000\" height=\"562\" fill=\"#fbfcfa\"/>");
        add("<g font-family=\"Arial, sans-serif\" font-size=\"16\" fill=\"%s\">",ink);
        add("<text x=\"90\" y=\"35\" font-size=\"21\" font-weight=\"bold\">Layer depth (µm)</text>");
        legend(572,29,"Calculated",teal,false);
        legend(748,29,"Exact cell mean",ink,true);
        add("<text x=\"90\" y=\"288\" font-size=\"21\" font-weight=\"bold\">Tip label error (µm equivalent depth)</text>");
        legend(500,282,"Donor",red,false);
        legend(632,282,"Linear",blue,false);
        legend(766,282,"Two-state",purple,false);
        for (int y : new int[]{58,314})
            add("<rect x=\"666\" y=\"%d\" width=\"192\" height=\"170\" fill=\"#e4eee9\"/>",y);
        for (int i = 0; i <= 9; i++) {
            int x = 90 + 96*i;
            add("<path d=\"M%d 58v170M%d 314v170\" stroke=\"#dce2e4\"/>",x,x);
            add("<text x=\"%d\" y=\"510\" text-anchor=\"middle\">%d</text>",x,15+i);
        }
        for (int j = 0; j <= 4; j++) {
            for (int p = 0; p < 2; p++) {
                double y = 228 + p*256 - j*42.5;
                add("<path d=\"M90 %.1fh864\" stroke=\"%s\"/>",y,p==1 && j==2 ? "#82989e" : "#dce2e4");
                add("<text x=\"72\" y=\"%.1f\" text-anchor=\"end\">%d</text>",y+5,j*25-50*p);
            }
        }
        add("<text x=\"762\" y=\"213\" text-anchor=\"middle\">Exact tip region</text>");
        add("<text x=\"522\" y=\"545\" text-anchor=\"middle\">Distance from the upstream wall (mm)</text>");
        curve(rows,1,-1,228,1.7,teal,false);
        curve(rows,0,-1,228,1.7,ink,true);
        curve(rows,3,2,399,1.7,red,false);
        curve(rows,4,2,399,1.7,blue,false);
        curve(rows,5,2,399,1.7,purple,false);
        add("</g></svg>");
    }

    static void write(Path out, double[] a, double[] b, double[] kg, double line,
                      TraceSweep[] tests, TraceSweep order) throws IOException {
        double[][] rows = new double[72][7];
        StringBuilder csv = new StringBuilder("left_mm,right_mm,exactDepth_um,carrierDepth_um,"
                + "tipExact_um,tipDonor_um,tipLinear_um,tipTwoState_um,tipOrdered_um\n");
        for (int j = 0; j < rows.length; j++) {
            int i = 120+j;
            double[] r = {a[i]+b[i],kg[i],a[i],tests[0].a[i],tests[1].a[i],tests[2].a[i],order.a[i]};
            csv.append(i*.125).append(',').append((i+1)*.125);
            for (int k = 0; k < r.length; k++) {
                rows[j][k] = r[k]/line * 1e6;
                csv.append(String.format(Locale.ROOT,",%.10g",rows[j][k]));
            }
            csv.append('\n');
        }
        var plot = new TraceProfile();
        plot.chart(rows);
        Files.writeString(out.resolve("Profile.csv"),csv,StandardOpenOption.CREATE_NEW);
        Files.writeString(out.resolve("Profile.svg"),plot.svg,StandardOpenOption.CREATE_NEW);
    }
}
