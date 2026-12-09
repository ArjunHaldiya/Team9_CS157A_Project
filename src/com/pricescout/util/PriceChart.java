package com.pricescout.util;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.pricescout.model.PricePoint;
import com.pricescout.model.StoreHistory;

/**
 * Draws the price-history chart on the product page as an inline SVG (no JavaScript, no libraries).
 * One step line per store: a price holds until the next recorded change, then steps to the new price,
 * and the current price runs on to today. Each change gets a dot with a hover tooltip.
 */
public final class PriceChart {

    private static final int W = 640, H = 260;
    private static final int PAD_L = 62, PAD_R = 18, PAD_T = 14, PAD_B = 32;
    private static final String[] FALLBACK_COLORS = {"#1f4fbf", "#c62828", "#b26a00", "#2e7d32", "#6a1b9a"};

    private PriceChart() { }

    /** Fixed color per store so the legend and lines always match. */
    public static String colorFor(String store, int index) {
        if (store != null) {
            switch (store) {
                case "Best Buy": return "#1f4fbf";
                case "Target":   return "#c62828";
                case "Walmart":  return "#b26a00";
                default: break;
            }
        }
        return FALLBACK_COLORS[Math.floorMod(index, FALLBACK_COLORS.length)];
    }

    /** True when at least one store has a recorded past price (otherwise a chart says nothing). */
    public static boolean hasHistory(List<StoreHistory> histories) {
        if (histories == null) return false;
        for (StoreHistory h : histories) if (!h.getPoints().isEmpty()) return true;
        return false;
    }

    public static String svg(List<StoreHistory> histories, long nowMillis) {
        // Build each store's series: past prices, then the current price from last_updated.
        List<List<long[]>> times = new ArrayList<>();
        List<List<BigDecimal>> prices = new ArrayList<>();
        long tMin = Long.MAX_VALUE, tMax = nowMillis;
        double pMin = Double.MAX_VALUE, pMax = -Double.MAX_VALUE;
        for (StoreHistory h : histories) {
            List<long[]> ts = new ArrayList<>();
            List<BigDecimal> ps = new ArrayList<>();
            long last = Long.MIN_VALUE;
            for (PricePoint pt : h.getPoints()) {
                long t = pt.getRecordedAt() == null ? nowMillis : pt.getRecordedAt().getTime();
                t = Math.max(t, last);
                ts.add(new long[] {t});
                ps.add(pt.getPrice());
                last = t;
            }
            long tCur = h.getLastUpdated() == null ? nowMillis : h.getLastUpdated().getTime();
            tCur = Math.max(tCur, last == Long.MIN_VALUE ? tCur : last);
            ts.add(new long[] {tCur});
            ps.add(h.getCurrentPrice());
            for (long[] t : ts) { tMin = Math.min(tMin, t[0]); tMax = Math.max(tMax, t[0]); }
            for (BigDecimal p : ps) { pMin = Math.min(pMin, p.doubleValue()); pMax = Math.max(pMax, p.doubleValue()); }
            times.add(ts);
            prices.add(ps);
        }
        if (tMin == Long.MAX_VALUE) tMin = nowMillis - 86_400_000L;
        if (tMax - tMin < 86_400_000L) tMin = tMax - 86_400_000L;
        if (pMax - pMin < 0.01) { pMin -= 1; pMax += 1; }
        double pad = (pMax - pMin) * 0.08;
        pMin = Math.max(0, pMin - pad);
        pMax = pMax + pad;

        StringBuilder sb = new StringBuilder();
        sb.append("<svg class=\"pd-chart\" viewBox=\"0 0 ").append(W).append(' ').append(H)
          .append("\" role=\"img\" aria-label=\"Price history by store, from ")
          .append(date(tMin)).append(" to today\" preserveAspectRatio=\"xMidYMid meet\">");

        // Horizontal grid lines with price labels.
        boolean cents = (pMax - pMin) < 20;
        for (int i = 0; i <= 4; i++) {
            double p = pMin + (pMax - pMin) * i / 4.0;
            double y = y(p, pMin, pMax);
            sb.append("<line class=\"pd-chart-grid\" x1=\"").append(PAD_L).append("\" x2=\"").append(W - PAD_R)
              .append("\" y1=\"").append(f(y)).append("\" y2=\"").append(f(y)).append("\"/>");
            sb.append("<text class=\"pd-chart-label\" x=\"").append(PAD_L - 8).append("\" y=\"").append(f(y + 4))
              .append("\" text-anchor=\"end\">$").append(String.format(Locale.US, cents ? "%,.2f" : "%,.0f", p)).append("</text>");
        }
        // Date labels: start, middle, today.
        double xMid = (PAD_L + W - PAD_R) / 2.0;
        sb.append("<text class=\"pd-chart-label\" x=\"").append(PAD_L).append("\" y=\"").append(H - 10).append("\" text-anchor=\"start\">").append(date(tMin)).append("</text>");
        sb.append("<text class=\"pd-chart-label\" x=\"").append(f(xMid)).append("\" y=\"").append(H - 10).append("\" text-anchor=\"middle\">").append(date((tMin + tMax) / 2)).append("</text>");
        sb.append("<text class=\"pd-chart-label\" x=\"").append(W - PAD_R).append("\" y=\"").append(H - 10).append("\" text-anchor=\"end\">Today</text>");

        // One step line per store, then dots on top.
        for (int s = 0; s < histories.size(); s++) {
            String color = colorFor(histories.get(s).getStoreName(), s);
            List<long[]> ts = times.get(s);
            List<BigDecimal> ps = prices.get(s);
            StringBuilder d = new StringBuilder();
            for (int i = 0; i < ts.size(); i++) {
                double x = x(ts.get(i)[0], tMin, tMax), y = y(ps.get(i).doubleValue(), pMin, pMax);
                if (i == 0) d.append('M').append(f(x)).append(' ').append(f(y));
                else d.append(" H").append(f(x)).append(" V").append(f(y));
            }
            d.append(" H").append(f(x(tMax, tMin, tMax)));
            sb.append("<path class=\"pd-chart-line\" d=\"").append(d).append("\" stroke=\"").append(color).append("\"/>");
        }
        for (int s = 0; s < histories.size(); s++) {
            String store = histories.get(s).getStoreName();
            String color = colorFor(store, s);
            List<long[]> ts = times.get(s);
            List<BigDecimal> ps = prices.get(s);
            for (int i = 0; i < ts.size(); i++) {
                boolean current = i == ts.size() - 1;
                double x = x(ts.get(i)[0], tMin, tMax), y = y(ps.get(i).doubleValue(), pMin, pMax);
                sb.append("<circle class=\"pd-chart-dot\" cx=\"").append(f(x)).append("\" cy=\"").append(f(y))
                  .append("\" r=\"").append(current ? "5" : "4").append("\" fill=\"").append(color).append("\"><title>")
                  .append(HtmlUtil.esc(store)).append(": $").append(ps.get(i).toPlainString())
                  .append(current ? " (current, since " : " (from ").append(date(ts.get(i)[0])).append(")</title></circle>");
            }
        }
        sb.append("</svg>");
        return sb.toString();
    }

    private static double x(long t, long tMin, long tMax) {
        return PAD_L + (double) (t - tMin) / (tMax - tMin) * (W - PAD_L - PAD_R);
    }

    private static double y(double p, double pMin, double pMax) {
        return PAD_T + (pMax - p) / (pMax - pMin) * (H - PAD_T - PAD_B);
    }

    private static String f(double v) {
        return String.format(Locale.US, "%.1f", v);
    }

    private static String date(long millis) {
        return new SimpleDateFormat("MMM d", Locale.US).format(new java.util.Date(millis));
    }
}
