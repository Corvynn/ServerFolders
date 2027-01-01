package dev.vyn.serverfolders.ui;

import dev.vyn.serverfolders.FolderStore;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/**
 * Colour picker for a folder: hue/saturation wheel, brightness slider, hex box, quick palette swatches.
 * Changes are only saved when Done is pressed.
 */
public class ColorPickerScreen extends Screen {
    private static final int BOX_W = 240;
    private static final int BOX_H = 206;
    private static final int R = 52;          // wheel radius in pixels
    private static final int CELL = 2;        // wheel is drawn as CELL x CELL blocks
    private static final int SLIDER_W = 14;
    private static final int SWATCH_W = 20;
    private static final int SWATCH_H = 16;
    private static final int SWATCH_STEP = 24;

    // Precomputed wheel cells (offset from centre, hue in degrees, saturation 0..1)
    private static final int[] CELL_X;
    private static final int[] CELL_Y;
    private static final float[] CELL_HUE;
    private static final float[] CELL_SAT;

    static {
        int n = 0;
        int[] xs = new int[(2 * R / CELL + 1) * (2 * R / CELL + 1)];
        int[] ys = new int[xs.length];
        float[] hs = new float[xs.length];
        float[] ss = new float[xs.length];
        for (int oy = -R; oy < R; oy += CELL) {
            for (int ox = -R; ox < R; ox += CELL) {
                double dx = ox + CELL / 2.0;
                double dy = oy + CELL / 2.0;
                double dist = Math.sqrt(dx * dx + dy * dy);
                if (dist > R) continue;
                float h = (float) Math.toDegrees(Math.atan2(dy, dx));
                if (h < 0) h += 360f;
                xs[n] = ox;
                ys[n] = oy;
                hs[n] = h;
                ss[n] = (float) (dist / R);
                n++;
            }
        }
        CELL_X = java.util.Arrays.copyOf(xs, n);
        CELL_Y = java.util.Arrays.copyOf(ys, n);
        CELL_HUE = java.util.Arrays.copyOf(hs, n);
        CELL_SAT = java.util.Arrays.copyOf(ss, n);
    }

    private enum Drag { NONE, WHEEL, SLIDER }

    private final Screen parent;
    private final FolderStore.Folder folder;
    private final int oldColor;

    private float hue;
    private float sat;
    private float val;
    private Drag drag = Drag.NONE;
    private boolean syncing;
    private EditBox hexBox;

    private int bx;
    private int by;
    private int wcx;
    private int wcy;
    private int sx;
    private int sy;
    private int previewX;

    public ColorPickerScreen(Screen parent, FolderStore.Folder folder) {
        super(Component.literal("Folder colour"));
        this.parent = parent;
        this.folder = folder;
        this.oldColor = FolderStore.get().colorOf(folder);
        setFromRgb(oldColor);
    }

    // ------------------------------------------------------------ colour maths

    private static int hsvToRgb(float h, float s, float v) {
        h = ((h % 360f) + 360f) % 360f;
        float c = v * s;
        float hp = h / 60f;
        float x = c * (1f - Math.abs(hp % 2f - 1f));
        float r = 0, g = 0, b = 0;
        switch ((int) hp) {
            case 0 -> { r = c; g = x; }
            case 1 -> { r = x; g = c; }
            case 2 -> { g = c; b = x; }
            case 3 -> { g = x; b = c; }
            case 4 -> { r = x; b = c; }
            default -> { r = c; b = x; }
        }
        float m = v - c;
        return (Math.round((r + m) * 255f) << 16) | (Math.round((g + m) * 255f) << 8) | Math.round((b + m) * 255f);
    }

    private void setFromRgb(int argb) {
        float r = ((argb >> 16) & 0xFF) / 255f;
        float g = ((argb >> 8) & 0xFF) / 255f;
        float b = (argb & 0xFF) / 255f;
        float max = Math.max(r, Math.max(g, b));
        float min = Math.min(r, Math.min(g, b));
        float d = max - min;
        val = max;
        sat = max == 0f ? 0f : d / max;
        if (d > 0f) {
            float h;
            if (max == r) h = ((g - b) / d) % 6f;
            else if (max == g) h = (b - r) / d + 2f;
            else h = (r - g) / d + 4f;
            h *= 60f;
            if (h < 0f) h += 360f;
            hue = h;
        }
        // greys keep the previous hue so the wheel doesn't jump
    }

    private int rgb() {
        return hsvToRgb(hue, sat, val);
    }

    private static Integer parseHex(String text) {
        String t = text.trim();
        if (t.startsWith("#")) t = t.substring(1);
        if (t.length() != 6) return null;
        try {
            return Integer.parseInt(t, 16);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void syncHex() {
        if (hexBox == null) return;
        syncing = true;
        hexBox.setValue(String.format(Locale.ROOT, "#%06X", rgb()));
        syncing = false;
    }

    // -------------------------------------------------------------------- setup

    @Override
    protected void init() {
        bx = (this.width - BOX_W) / 2;
        by = Math.max(4, (this.height - BOX_H) / 2);
        wcx = bx + 16 + R;
        wcy = by + 32 + R;
        sx = bx + 16 + 2 * R + 12;
        sy = wcy - R;
        previewX = bx + 160;

        int rowY = by + BOX_H - 32;

        this.hexBox = new EditBox(this.font, bx + 16, rowY, 72, 20, Component.literal("Hex colour"));
        this.hexBox.setMaxLength(7);
        this.hexBox.setFilter(s -> s.matches("#?[0-9a-fA-F]{0,6}"));
        this.hexBox.setHint(Component.literal("#RRGGBB"));
        syncHex();
        this.hexBox.setResponder(text -> {
            if (syncing) return;
            Integer parsed = parseHex(text);
            if (parsed != null) setFromRgb(parsed);
        });
        this.addRenderableWidget(this.hexBox);

        this.addRenderableWidget(Button.builder(Component.literal("Auto"), b -> {
            FolderStore.get().resetColor(folder);
            this.minecraft.setScreen(parent);
        }).bounds(bx + 92, rowY, 38, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Cancel"), b -> onClose())
                .bounds(bx + 134, rowY, 44, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Done"), b -> {
            FolderStore.get().setColor(folder, rgb());
            this.minecraft.setScreen(parent);
        }).bounds(bx + 182, rowY, 42, 20).build());
    }

    // ---------------------------------------------------------------- rendering

    private int swatchY() {
        return by + 146;
    }

    private int swatchX(int i) {
        return bx + 26 + i * SWATCH_STEP;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        int current = 0xFF000000 | rgb();

        TestUi.roundedFill(g, bx - 1, by - 1, bx + BOX_W + 1, by + BOX_H + 1, 6, TestUi.a(current, 0x60));
        TestUi.roundedFill(g, bx, by, bx + BOX_W, by + BOX_H, 5, 0xF0101016);

        g.drawCenteredString(this.font, this.title, this.width / 2, by + 6, 0xFFFFFFFF);
        g.drawCenteredString(this.font,
                Component.literal(this.font.plainSubstrByWidth(folder.name, BOX_W - 40)),
                this.width / 2, by + 17, 0xFF8E97B2);

        drawWheel(g);
        drawSlider(g);
        drawPreview(g, current);
        drawSwatches(g);
    }

    private void drawWheel(GuiGraphics g) {
        for (int i = 0; i < CELL_X.length; i++) {
            int color = 0xFF000000 | hsvToRgb(CELL_HUE[i], CELL_SAT[i], val);
            int x = wcx + CELL_X[i];
            int y = wcy + CELL_Y[i];
            g.fill(x, y, x + CELL, y + CELL, color);
        }

        double rad = Math.toRadians(hue);
        int mx = wcx + (int) Math.round(Math.cos(rad) * sat * R);
        int my = wcy + (int) Math.round(Math.sin(rad) * sat * R);
        TestUi.roundedBorder(g, mx - 5, my - 5, mx + 5, my + 5, 5, 0xFF000000);
        TestUi.roundedBorder(g, mx - 4, my - 4, mx + 4, my + 4, 4, 0xFFFFFFFF);
    }

    private void drawSlider(GuiGraphics g) {
        int top = 0xFF000000 | hsvToRgb(hue, sat, 1f);
        g.fillGradient(sx, sy, sx + SLIDER_W, sy + 2 * R, top, 0xFF000000);
        TestUi.roundedBorder(g, sx - 1, sy - 1, sx + SLIDER_W + 1, sy + 2 * R + 1, 2, 0x66FFFFFF);
        int my = sy + Math.round((1f - val) * 2 * R);
        g.fill(sx - 3, my - 2, sx + SLIDER_W + 3, my + 2, 0xFF000000);
        g.fill(sx - 2, my - 1, sx + SLIDER_W + 2, my + 1, 0xFFFFFFFF);
    }

    private void drawPreview(GuiGraphics g, int current) {
        g.drawString(this.font, "New", previewX, by + 30, 0xFF98A2BE);
        TestUi.roundedFill(g, previewX, by + 41, previewX + 64, by + 65, 4, current);
        g.drawString(this.font, "Old", previewX, by + 70, 0xFF98A2BE);
        TestUi.roundedFill(g, previewX, by + 81, previewX + 64, by + 105, 4, oldColor);
    }

    private void drawSwatches(GuiGraphics g) {
        int y = swatchY();
        int selected = rgb();
        for (int i = 0; i < FolderStore.PALETTE.length; i++) {
            int x = swatchX(i);
            int c = FolderStore.PALETTE[i];
            if ((c & 0xFFFFFF) == selected) {
                TestUi.roundedFill(g, x - 2, y - 2, x + SWATCH_W + 2, y + SWATCH_H + 2, 4, 0xFFFFFFFF);
            }
            TestUi.roundedFill(g, x, y, x + SWATCH_W, y + SWATCH_H, 3, c);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
    }

    // -------------------------------------------------------------------- input

    private void pickWheel(double mx, double my) {
        double dx = mx - wcx;
        double dy = my - wcy;
        double dist = Math.min(Math.hypot(dx, dy), R);
        float h = (float) Math.toDegrees(Math.atan2(dy, dx));
        hue = h < 0f ? h + 360f : h;
        sat = (float) (dist / R);
        syncHex();
    }

    private void pickSlider(double my) {
        val = (float) Math.max(0.0, Math.min(1.0, 1.0 - (my - sy) / (2.0 * R)));
        syncHex();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            double mx = event.x();
            double my = event.y();

            double dx = mx - wcx;
            double dy = my - wcy;
            if (dx * dx + dy * dy <= (double) (R + 1) * (R + 1)) {
                drag = Drag.WHEEL;
                this.setFocused(null);
                pickWheel(mx, my);
                return true;
            }

            if (mx >= sx - 2 && mx < sx + SLIDER_W + 2 && my >= sy - 3 && my <= sy + 2 * R + 3) {
                drag = Drag.SLIDER;
                this.setFocused(null);
                pickSlider(my);
                return true;
            }

            int y = swatchY();
            for (int i = 0; i < FolderStore.PALETTE.length; i++) {
                int x = swatchX(i);
                if (mx >= x && mx < x + SWATCH_W && my >= y && my < y + SWATCH_H) {
                    this.setFocused(null);
                    setFromRgb(FolderStore.PALETTE[i]);
                    syncHex();
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (drag == Drag.WHEEL) {
            pickWheel(event.x(), event.y());
            return true;
        }
        if (drag == Drag.SLIDER) {
            pickSlider(event.y());
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (drag != Drag.NONE && event.button() == 0) {
            drag = Drag.NONE;
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(parent);
    }
}