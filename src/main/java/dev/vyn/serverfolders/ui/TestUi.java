package dev.vyn.serverfolders.ui;

import net.minecraft.client.gui.GuiGraphics;

public final class TestUi {
    private TestUi() {}

    public static int a(int rgb, int alpha) {
        return ((alpha & 0xFF) << 24) | (rgb & 0xFFFFFF);
    }

    private static int inset(int r, int i) {
        double dy = r - i - 0.5;
        return (int) Math.round(r - Math.sqrt(Math.max(0, (double) r * r - dy * dy)));
    }

    public static void roundedFill(GuiGraphics g, int x0, int y0, int x1, int y1, int r, int color) {
        int w = x1 - x0;
        int h = y1 - y0;
        if (w <= 0 || h <= 0) return;
        r = Math.min(r, Math.min(w, h) / 2);
        if (r <= 0) {
            g.fill(x0, y0, x1, y1, color);
            return;
        }
        g.fill(x0, y0 + r, x1, y1 - r, color);
        for (int i = 0; i < r; i++) {
            int in = inset(r, i);
            g.fill(x0 + in, y0 + i, x1 - in, y0 + i + 1, color);
            g.fill(x0 + in, y1 - 1 - i, x1 - in, y1 - i, color);
        }
    }

    public static void roundedBorder(GuiGraphics g, int x0, int y0, int x1, int y1, int r, int color) {
        int w = x1 - x0;
        int h = y1 - y0;
        if (w <= 2 || h <= 2) return;
        r = Math.min(r, Math.min(w, h) / 2);
        if (r <= 0) {
            g.fill(x0, y0, x1, y0 + 1, color);
            g.fill(x0, y1 - 1, x1, y1, color);
            g.fill(x0, y0 + 1, x0 + 1, y1 - 1, color);
            g.fill(x1 - 1, y0 + 1, x1, y1 - 1, color);
            return;
        }
        g.fill(x0 + r, y0, x1 - r, y0 + 1, color);
        g.fill(x0 + r, y1 - 1, x1 - r, y1, color);
        g.fill(x0, y0 + r, x0 + 1, y1 - r, color);
        g.fill(x1 - 1, y0 + r, x1, y1 - r, color);
        int prev = r;
        for (int i = 0; i < r; i++) {
            int in = inset(r, i);
            int end = Math.max(in + 1, prev);
            g.fill(x0 + in, y0 + i, x0 + end, y0 + i + 1, color);
            g.fill(x1 - end, y0 + i, x1 - in, y0 + i + 1, color);
            g.fill(x0 + in, y1 - 1 - i, x0 + end, y1 - i, color);
            g.fill(x1 - end, y1 - 1 - i, x1 - in, y1 - i, color);
            prev = in;
        }
    }

    public static void glass(GuiGraphics g, int x0, int y0, int x1, int y1, int r, int tint,
                             int fillAlpha, int borderAlpha, boolean glow) {
        if (glow) roundedFill(g, x0 - 2, y0 - 2, x1 + 2, y1 + 2, r + 2, a(tint, 0x26));
        roundedFill(g, x0, y0, x1, y1, r, a(0xFFFFFF, fillAlpha));
        roundedFill(g, x0, y0, x1, y1, r, a(tint, 0x16));
        roundedFill(g, x0 + 1, y0 + 1, x1 - 1, y0 + 1 + (y1 - y0) * 2 / 5, Math.max(1, r - 1), a(0xFFFFFF, 0x14));
        roundedBorder(g, x0, y0, x1, y1, r, a(tint, borderAlpha));
        g.fill(x0 + r, y0 + 1, x1 - r, y0 + 2, a(0xFFFFFF, 0x3A));
    }

    private static void blob(GuiGraphics g, int cx, int cy, int radius, int rgb) {
        int color = a(rgb, 8);
        for (int k = 0; k < 6; k++) {
            int rr = radius * (6 - k) / 6;
            for (int dy = -rr; dy < rr; dy += 4) {
                int hw = (int) Math.sqrt((double) rr * rr - (double) dy * dy);
                g.fill(cx - hw, cy + dy, cx + hw, cy + dy + 4, color);
            }
        }
    }

    public static void backdrop(GuiGraphics g, int w, int h) {
        g.fillGradient(0, 0, w, h, 0xFF0A0F24, 0xFF1A0F33);
        double t = (System.currentTimeMillis() % 60000L) / 60000.0 * Math.PI * 2;
        int rad = (int) (Math.min(w, h) * 0.55);
        blob(g, (int) (w * 0.20 + Math.cos(t) * w * 0.06), (int) (h * 0.25 + Math.sin(t) * h * 0.08), rad, 0x5B8CFF);
        blob(g, (int) (w * 0.80 + Math.cos(t * 2 + 2) * w * 0.05), (int) (h * 0.35 + Math.sin(t) * h * 0.08), (int) (rad * 0.9), 0xB57BFF);
        blob(g, (int) (w * 0.55 + Math.cos(t + 4) * w * 0.08), (int) (h * 0.88 + Math.sin(t * 2 + 1) * h * 0.04), (int) (rad * 0.8), 0xFF6B9D);
    }
}
