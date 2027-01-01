package dev.vyn.serverfolders.ui;

import dev.vyn.serverfolders.FolderStore;
import dev.vyn.serverfolders.mixin.JoinMultiplayerScreenAccessor;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class FolderServersScreen extends JoinMultiplayerScreen {
    private static final int TOP = 58;
    private static final int FOOT = 66;
    private static final int DEFAULT_W = 200;
    private static final int MIN_W = 140;
    private static final int MAX_W = 420;
    private static final int MIN_BODY = 40;
    private static final int HH = 20;
    private static final int EMPTY_H = 22;
    private static final int GAP = 12;
    private static final int MARGIN = 14;
    private static final int RIGHT_PAD = 10;
    private static final int GRIP = 12;
    private static final int PINNED_COLOR = 0xFFFFD166;
    private static final int OTHER_COLOR = 0xFF8FA0C8;

    private static final class Panel {
        String id;
        String title;
        int accent;
        FolderStore.Folder folder;
        boolean pinned;
        boolean other;
        boolean collapsed;
        String emptyText;
        final List<ServerData> members = new ArrayList<>();
        int x;
        int y;
        int w;
        int customBody;
        int contentH;
        int bodyH;
        int maxScroll;
        double scroll;

        int height() {
            return HH + bodyH;
        }
    }

    private record Drop(boolean valid, Panel panel, String beforeKey, int lineY) {
        static final Drop NONE = new Drop(false, null, null, -1);
    }

    private enum Press { NONE, PANEL, BUTTON, DOT, ROW, SCROLLBAR, RESIZE }

    private final Screen parentScreen;
    private final List<Panel> panels = new ArrayList<>();
    private final Map<String, Panel> byId = new HashMap<>();
    private final List<String> zOrder = new ArrayList<>();
    private final Map<String, Double> scrolls = new HashMap<>();
    private final Map<ServerData, ServerSelectionList.OnlineServerEntry> entries = new IdentityHashMap<>();

    private EditBox searchBox;
    private int rowH = 26;

    private Press press = Press.NONE;
    private String pressPanelId;
    private String pressKey;
    private ServerData pressServer;
    private double pressX;
    private double pressY;
    private boolean dragging;
    private double grabOffX;
    private double grabOffY;
    private int startW;
    private int startBody;
    private String liveId;
    private int liveX;
    private int liveY;
    private String liveSizeId;
    private int liveW;
    private int liveBody;

    public FolderServersScreen(Screen parent) {
        super(parent);
        this.parentScreen = parent;
    }

    //setup or sum shi

    @Override
    protected void init() {
        super.init();
        ServerSelectionList l = list();
        if (l != null) l.visible = false;

        this.searchBox = new EditBox(this.font, 6, 30, Math.max(100, this.width - 12), 20,
                Component.literal("Search servers"));
        this.searchBox.setMaxLength(128);
        this.searchBox.setHint(Component.literal("Search by server name or address"));
        this.searchBox.setValue(ServerSearch.query());
        this.searchBox.setResponder(ServerSearch::setQuery);
        this.addRenderableWidget(this.searchBox);

        this.addRenderableWidget(Button.builder(Component.literal("+ Folder"),
                b -> this.minecraft.setScreen(new ManageFoldersScreen(this))).bounds(6, 6, 58, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Options"),
                b -> this.minecraft.setScreen(new OptionsScreen(this))).bounds(68, 6, 54, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Reset"), b -> {
            FolderStore.get().resetLayout();
            scrolls.clear();
        }).bounds(126, 6, 44, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Classic"), b -> {
            FolderStore.get().setCustomUi(false);
            this.minecraft.setScreen(new JoinMultiplayerScreen(this.parentScreen));
        }).bounds(174, 6, 52, 20).build());
    }

    private ServerSelectionList list() {
        return ((JoinMultiplayerScreenAccessor) (Object) this).serverfolders$getList();
    }

    private static boolean on(String key) {
        return FolderStore.get().isOn(key);
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static int snap(int v) {
        return on(FolderStore.OPT_SNAP) ? Math.round(v / 8.0F) * 8 : v;
    }

    private int computeRowH() {
        if (on(FolderStore.OPT_COMPACT)) return 18;
        return on(FolderStore.OPT_MOTD) ? 46 : 26;
    }

    //layout
    private void makePanel(String id, String title, int accent, FolderStore.Folder folder,
                           boolean pinned, boolean other, List<ServerData> members, String emptyText) {
        Panel p = new Panel();
        p.id = id;
        p.title = title;
        p.accent = accent;
        p.folder = folder;
        p.pinned = pinned;
        p.other = other;
        p.collapsed = FolderStore.get().isCollapsed(id);
        p.emptyText = emptyText;
        p.members.addAll(members);
        p.contentH = (members.isEmpty() ? EMPTY_H : members.size() * rowH) + 4;
        panels.add(p);
        byId.put(id, p);
    }

    private void buildPanels() {
        FolderStore store = FolderStore.get();
        rowH = computeRowH();
        ServerList serverList = getServers();
        List<ServerData> all = new ArrayList<>(serverList.size());
        for (int i = 0; i < serverList.size(); i++) all.add(serverList.get(i));
        store.reconcile(all);

        List<ServerData> pinned = new ArrayList<>();
        List<ServerData> unpinned = new ArrayList<>();
        for (ServerData d : all) {
            if (!ServerSearch.matches(d)) continue;
            (store.isPinned(FolderStore.key(d)) ? pinned : unpinned).add(d);
        }

        panels.clear();
        byId.clear();
        String dropHere = "Drop servers here";

        if (!pinned.isEmpty()) {
            makePanel(FolderStore.PINNED_ID, "\u2605 Pinned", PINNED_COLOR, null, true, false, pinned, dropHere);
        }

        Set<ServerData> placed = Collections.newSetFromMap(new IdentityHashMap<>());
        for (FolderStore.Folder f : store.folders()) {
            List<ServerData> members = new ArrayList<>();
            for (String k : f.servers) {
                for (ServerData d : unpinned) {
                    if (!placed.contains(d) && FolderStore.key(d).equals(k)) {
                        members.add(d);
                        placed.add(d);
                    }
                }
            }
            if (!members.isEmpty() || ServerSearch.query().isEmpty()) {
                makePanel(FolderStore.folderId(f), f.name, store.colorOf(f), f, false, false, members, dropHere);
            }
        }

        List<ServerData> other = new ArrayList<>();
        for (ServerData d : unpinned) {
            if (!placed.contains(d)) other.add(d);
        }
        boolean plain = store.folders().isEmpty() && pinned.isEmpty();
        if (!other.isEmpty() || ServerSearch.query().isEmpty()) {
            makePanel(FolderStore.OTHER_ID, plain ? "Servers" : "Other servers", OTHER_COLOR, null, false, true,
                    other, plain ? "No servers yet - press Add Server" : dropHere);
        } else if (panels.isEmpty()) {
            makePanel(FolderStore.OTHER_ID, "Search results", OTHER_COLOR, null, false, true, other,
                    "No matching servers");
        }

        zOrder.removeIf(id -> !byId.containsKey(id));
        for (Panel p : panels) {
            if (!zOrder.contains(p.id)) zOrder.add(p.id);
        }

        // sizes
        for (Panel p : panels) {
            int[] sz = store.panelSize(p.id);
            p.w = sz != null && sz[0] > 0 ? clamp(sz[0], MIN_W, MAX_W) : DEFAULT_W;
            p.customBody = sz != null ? Math.max(0, sz[1]) : 0;
            if (p.id.equals(liveSizeId)) {
                p.w = liveW;
                p.customBody = liveBody;
            }
        }

        // pos
        int cap = Math.max(60, this.height - TOP - FOOT - 8);
        int cols = Math.max(1, (this.width - 2 * MARGIN + GAP) / (DEFAULT_W + GAP));
        int gridW = cols * (DEFAULT_W + GAP) - GAP;
        int startX = Math.max(0, (this.width - gridW) / 2);
        int[] colY = new int[cols];
        Arrays.fill(colY, TOP + 6);

        for (Panel p : panels) {
            int[] stored = store.panelPos(p.id);
            if (p.id.equals(liveId)) {
                p.x = liveX;
                p.y = liveY;
            } else if (stored != null) {
                p.x = stored[0];
                p.y = stored[1];
            } else {
                int c = 0;
                for (int i = 1; i < cols; i++) {
                    if (colY[i] < colY[c]) c = i;
                }
                p.x = startX + c * (DEFAULT_W + GAP);
                p.y = colY[c];
                colY[c] += Math.min(HH + (p.collapsed ? 0 : p.contentH), cap) + GAP;
            }
            p.x = clamp(p.x, 0, Math.max(0, this.width - p.w));
            p.y = clamp(p.y, 26, Math.max(26, this.height - HH - 6));
        }

        for (Panel p : panels) {
            int maxAuto = Math.max(30, this.height - FOOT - (p.y + HH) - 6);
            int maxCustom = Math.max(MIN_BODY, this.height - 6 - (p.y + HH));
            if (p.collapsed) p.bodyH = 0;
            else if (p.customBody > 0) p.bodyH = clamp(p.customBody, MIN_BODY, maxCustom);
            else p.bodyH = Math.min(p.contentH, maxAuto);
            p.maxScroll = Math.max(0, p.contentH - p.bodyH);
            p.scroll = clamp(scrolls.getOrDefault(p.id, 0.0), 0.0, p.maxScroll);
            scrolls.put(p.id, p.scroll);
        }
    }

    private Panel panelAt(double mx, double my) {
        for (int i = zOrder.size() - 1; i >= 0; i--) {
            Panel p = byId.get(zOrder.get(i));
            if (p == null) continue;
            if (mx >= p.x && mx < p.x + p.w && my >= p.y && my < p.y + p.height()) return p;
        }
        return null;
    }

    private int rowIndexAt(Panel p, double my) {
        if (p.collapsed || p.members.isEmpty()) return -1;
        int bodyTop = p.y + HH;
        if (my < bodyTop + 2 || my >= bodyTop + p.bodyH) return -1;
        int idx = (int) Math.floor((my - (bodyTop + 2) + p.scroll) / rowH);
        return idx >= 0 && idx < p.members.size() ? idx : -1;
    }

    private void bringToFront(String id) {
        zOrder.remove(id);
        zOrder.add(id);
    }

    private boolean onGrip(Panel p, double mx, double my) {
        return !p.collapsed && mx >= p.x + p.w - GRIP && mx < p.x + p.w
                && my >= p.y + p.height() - GRIP && my < p.y + p.height();
    }

    //scrollbar

    private boolean onScrollbar(Panel p, double mx, double my) {
        return p.maxScroll > 0 && !p.collapsed && mx >= p.x + p.w - RIGHT_PAD
                && my >= p.y + HH && my < p.y + HH + p.bodyH;
    }

    private int trackH(Panel p) {
        return Math.max(10, p.bodyH - 16);
    }

    private int thumbH(Panel p) {
        return Math.min(trackH(p), Math.max(14, (int) (trackH(p) * (double) p.bodyH / p.contentH)));
    }

    private double thumbY(Panel p) {
        int trackTop = p.y + HH + 2;
        return trackTop + (trackH(p) - thumbH(p)) * (p.scroll / Math.max(1, p.maxScroll));
    }

    private void scrollTo(Panel p, double my) {
        int trackTop = p.y + HH + 2;
        double ratio = (my - grabOffY - trackTop) / Math.max(1.0, trackH(p) - thumbH(p));
        double value = clamp(ratio, 0.0, 1.0) * p.maxScroll;
        scrolls.put(p.id, value);
        p.scroll = value;
    }

    //renderererer
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        g.fill(0, 0, this.width, this.height, 0x58000000);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        pingAll(g);
        buildPanels();

        boolean serverDrag = dragging && press == Press.ROW;
        if (serverDrag) {
            Panel under = panelAt(mouseX, mouseY);
            if (under != null && under.maxScroll > 0 && !under.collapsed) {
                int top = under.y + HH;
                double s = under.scroll;
                if (mouseY < top + 12) s -= 4;
                else if (mouseY > top + under.bodyH - 12) s += 4;
                s = clamp(s, 0.0, under.maxScroll);
                scrolls.put(under.id, s);
                under.scroll = s;
            }
        }

        Panel hoverPanel = panelAt(mouseX, mouseY);
        ServerData selected = selectedData();
        Drop drop = serverDrag ? computeDrop(mouseX, mouseY) : Drop.NONE;

        for (String id : new ArrayList<>(zOrder)) {
            Panel p = byId.get(id);
            if (p != null) drawPanel(g, p, mouseX, mouseY, p == hoverPanel && !dragging, selected, drop);
        }

        if (serverDrag && pressServer != null) drawGhost(g, mouseX, mouseY);
    }

    private void pingAll(GuiGraphics g) {
        ServerSelectionList l = list();
        if (l == null) return;
        entries.clear();
        g.enableScissor(0, 0, 0, 0);
        try {
            for (ServerSelectionList.Entry e : l.children()) {
                if (e instanceof ServerSelectionList.OnlineServerEntry online) {
                    entries.put(online.getServerData(), online);
                    try {
                        online.renderContent(g, -1000, -1000, false, 0.0F);
                    } catch (RuntimeException ignored) {
                    }
                }
            }
        } finally {
            g.disableScissor();
        }
    }

    private ServerData selectedData() {
        ServerSelectionList l = list();
        if (l == null) return null;
        ServerSelectionList.Entry e = l.getSelected();
        return e instanceof ServerSelectionList.OnlineServerEntry o ? o.getServerData() : null;
    }

    private void drawPanel(GuiGraphics g, Panel p, int mx, int my, boolean hovered, ServerData selected, Drop drop) {
        int x = p.x;
        int y = p.y;
        int w = p.w;
        int h = p.height();
        boolean dropHere = drop.valid() && drop.panel() == p;

        TestUi.roundedFill(g, x - 1, y - 1, x + w + 1, y + h + 1, 4, TestUi.a(p.accent, dropHere ? 0xA0 : 0x26));
        TestUi.roundedFill(g, x, y, x + w, y + h, 3, 0xD0101016);
        TestUi.roundedFill(g, x, y, x + w, y + HH, 3, 0xF0070709);
        g.fill(x, y + HH / 2, x + w, y + HH, 0xF0070709);
        g.fill(x, y + HH - 1, x + w, y + HH, p.accent);

        int ty = y + (HH - 8) / 2 - 1;
        TestUi.roundedFill(g, x + 6, y + HH / 2 - 4, x + 12, y + HH / 2 + 2, 3, p.accent);
        String title = this.font.plainSubstrByWidth(p.title, w - 70);
        g.drawString(this.font, title, x + 17, ty, 0xFFFFFFFF);
        if (on(FolderStore.OPT_COUNTS)) {
            g.drawString(this.font, "(" + p.members.size() + ")", x + 17 + this.font.width(title) + 5, ty, 0xFF8E97B2);
        }
        boolean overBtn = hovered && my >= y && my < y + HH && mx >= x + w - 20;
        g.drawString(this.font, p.collapsed ? "+" : "-", x + w - 13, ty, overBtn ? 0xFFFFFFFF : 0xFFB4BCD4);

        if (p.collapsed || p.bodyH <= 0) return;

        int bodyTop = y + HH;
        g.enableScissor(x, bodyTop, x + w, bodyTop + p.bodyH);
        int by = bodyTop + 2 - (int) Math.round(p.scroll);
        if (p.members.isEmpty()) {
            g.drawString(this.font, this.font.plainSubstrByWidth(p.emptyText, w - 20), x + 10, by + (EMPTY_H - 8) / 2, 0xFF7F89A6);
        }
        int hoverRow = hovered ? rowIndexAt(p, my) : -1;
        for (int i = 0; i < p.members.size(); i++) {
            int ry = by + i * rowH;
            if (ry + rowH < bodyTop || ry > bodyTop + p.bodyH) continue;
            ServerData d = p.members.get(i);
            boolean source = dragging && press == Press.ROW && d == pressServer;
            drawRow(g, p, d, ry, i == hoverRow, d == selected, source);
        }
        if (dropHere && drop.lineY() >= 0) {
            TestUi.roundedFill(g, x + 4, drop.lineY(), x + w - 4, drop.lineY() + 2, 1, 0xFFFFFFFF);
        }
        g.disableScissor();

        if (p.maxScroll > 0) {
            int trackTop = bodyTop + 2;
            int sx = x + w - 7;
            TestUi.roundedFill(g, sx, trackTop, sx + 4, trackTop + trackH(p), 2, TestUi.a(0xFFFFFF, 0x1C));
            boolean active = (press == Press.SCROLLBAR && p.id.equals(pressPanelId))
                    || (hovered && onScrollbar(p, mx, my));
            int thumbTop = (int) Math.round(thumbY(p));
            TestUi.roundedFill(g, sx, thumbTop, sx + 4, thumbTop + thumbH(p), 2, TestUi.a(0xFFFFFF, active ? 0xD0 : 0x70));
        }

        if (!on(FolderStore.OPT_LOCK)) {
            boolean activeGrip = (press == Press.RESIZE && p.id.equals(pressPanelId)) || (hovered && onGrip(p, mx, my));
            int gc = TestUi.a(0xFFFFFF, activeGrip ? 0xE0 : 0x55);
            int cx = x + w - 4;
            int cy = y + h - 4;
            g.fill(cx - 1, cy - 1, cx + 1, cy + 1, gc);
            g.fill(cx - 5, cy - 1, cx - 3, cy + 1, gc);
            g.fill(cx - 1, cy - 5, cx + 1, cy - 3, gc);
            if (activeGrip) {
                g.fill(cx - 9, cy - 1, cx - 7, cy + 1, gc);
                g.fill(cx - 5, cy - 5, cx - 3, cy - 3, gc);
                g.fill(cx - 1, cy - 9, cx + 1, cy - 7, gc);
            }
        }
    }

    private void drawRow(GuiGraphics g, Panel p, ServerData d, int y, boolean hover, boolean selected, boolean source) {
        boolean compact = on(FolderStore.OPT_COMPACT);
        int x0 = p.x + 2;
        int x1 = p.x + p.w - 2;
        int acc = p.accent;
        if (source) {
            TestUi.roundedBorder(g, x0 + 1, y + 1, x1 - 1, y + rowH - 1, 3, TestUi.a(acc, 0x70));
            return;
        }
        if (selected) {
            g.fill(x0, y, x1, y + rowH, TestUi.a(acc, 0x34));
            g.fill(x0, y, x0 + 2, y + rowH, acc);
        } else if (hover) {
            g.fill(x0, y, x1, y + rowH, 0x1CFFFFFF);
        }

        String name = (d.name == null || d.name.isBlank()) ? d.ip : d.name;
        if (name == null) name = "?";

        int textX = p.x + 8;
        if (on(FolderStore.OPT_ICONS)) {
            int size = compact ? 14 : 20;
            int ix = p.x + 6;
            int iy = y + (compact ? 2 : 3);
            if (!ServerIcons.draw(g, entries.get(d), ix, iy, size)) {
                TestUi.roundedFill(g, ix, iy, ix + size, iy + size, 4, TestUi.a(acc, 0xD0));
                String letter = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.ROOT);
                g.drawString(this.font, letter, ix + size / 2 - this.font.width(letter) / 2, iy + (size - 8) / 2 + 1, 0xFFFFFFFF);
            }
            textX = p.x + 6 + size + 5;
        }

        int rightEdge = p.x + p.w - RIGHT_PAD;
        boolean pinned = FolderStore.get().isPinned(FolderStore.key(d));
        int starY = y + (compact ? 5 : rowH <= 26 ? 9 : 9);
        g.drawString(this.font, pinned ? "\u2605" : "\u2606", rightEdge - 9, starY, pinned ? 0xFFFFD166 : 0xFF6F7894);

        boolean showPing = on(FolderStore.OPT_PING);
        int cursor = rightEdge - 14;
        if (showPing) {
            drawBars(g, d, cursor - 16, compact ? y + 13 : y + 17);
            cursor -= 20;
        }

        if (compact) {
            ServerData.State st = d.state();
            if (on(FolderStore.OPT_PLAYERS) && st == ServerData.State.SUCCESSFUL && d.status != null) {
                String players = d.status.getString();
                if (!players.isEmpty()) {
                    int pw = this.font.width(players);
                    g.drawString(this.font, players, cursor - pw, y + 5, 0xFF98A2BE);
                    cursor -= pw + 6;
                }
            }
            g.drawString(this.font, this.font.plainSubstrByWidth(name, Math.max(10, cursor - textX)), textX, y + 5, 0xFFFFFFFF);
            return;
        }

        int maxText = Math.max(20, cursor - textX);
        g.drawString(this.font, this.font.plainSubstrByWidth(name, maxText), textX, y + 4, 0xFFFFFFFF);
        g.drawString(this.font, this.font.plainSubstrByWidth(statusLine(d), maxText), textX, y + 14, 0xFF98A2BE);

        if (on(FolderStore.OPT_MOTD) && d.motd != null) {
            int wrap = Math.max(20, p.w - (textX - p.x) - RIGHT_PAD - 2);
            List<FormattedCharSequence> lines = this.font.split(d.motd, wrap);
            for (int i = 0; i < Math.min(2, lines.size()); i++) {
                g.drawString(this.font, lines.get(i), textX, y + 26 + i * 9, 0xFFB4BCD4);
            }
        }
    }

    private String statusLine(ServerData d) {
        List<String> parts = new ArrayList<>();
        if (on(FolderStore.OPT_ADDRESS) && d.ip != null) parts.add(d.ip);
        ServerData.State st = d.state();
        if (st == ServerData.State.SUCCESSFUL) {
            if (on(FolderStore.OPT_PLAYERS) && d.status != null) {
                String players = d.status.getString();
                if (!players.isEmpty()) parts.add(players);
            }
            if (on(FolderStore.OPT_PING) && d.ping >= 0) parts.add(d.ping + "ms");
        } else if (st == ServerData.State.UNREACHABLE) {
            parts.add("Can't connect");
        } else if (st == ServerData.State.INCOMPATIBLE) {
            parts.add("Incompatible version");
        } else {
            parts.add("Pinging...");
        }
        return String.join("  \u00B7  ", parts);
    }

    private void drawBars(GuiGraphics g, ServerData d, int bx, int bottom) {
        ServerData.State st = d.state();
        int bars;
        int color;
        if (st == ServerData.State.UNREACHABLE || st == ServerData.State.INCOMPATIBLE) {
            bars = 0;
            color = 0xFFF87171;
        } else if (st == ServerData.State.SUCCESSFUL) {
            long p = d.ping;
            bars = p < 0 ? 0 : p < 150 ? 4 : p < 300 ? 3 : p < 600 ? 2 : 1;
            color = bars >= 3 ? 0xFF4ADE80 : bars == 2 ? 0xFFFACC15 : 0xFFF87171;
        } else {
            bars = (int) ((System.currentTimeMillis() / 250) % 5);
            color = 0xFF8A94A8;
        }
        for (int i = 0; i < 4; i++) {
            int bh = 3 + i * 2;
            int x = bx + i * 4;
            g.fill(x, bottom - bh, x + 3, bottom, i < bars ? color : 0x33FFFFFF);
        }
    }

    private void drawGhost(GuiGraphics g, int mouseX, int mouseY) {
        ServerData d = pressServer;
        Panel from = byId.get(pressPanelId);
        int acc = from != null ? from.accent : OTHER_COLOR;
        FolderStore.Folder f = FolderStore.get().folderOf(pressKey);
        if (f != null) acc = FolderStore.get().colorOf(f);
        int w = 170;
        int h = 24;
        int x = mouseX - 20;
        int y = mouseY - h / 2;
        TestUi.glass(g, x, y, x + w, y + h, 5, acc, 0x40, 0xFF, true);
        String name = (d.name == null || d.name.isBlank()) ? d.ip : d.name;
        TestUi.roundedFill(g, x + 7, y + h / 2 - 4, x + 15, y + h / 2 + 4, 4, acc);
        g.drawString(this.font, this.font.plainSubstrByWidth(name == null ? "?" : name, w - 32), x + 21, y + h / 2 - 4, 0xFFFFFFFF);
    }

    private Drop computeDrop(double mx, double my) {
        Panel p = panelAt(mx, my);
        if (p == null) return Drop.NONE;
        int idx = rowIndexAt(p, my);
        String before = null;
        int line = -1;
        if (idx >= 0) {
            ServerData hit = p.members.get(idx);
            if (FolderStore.key(hit).equals(pressKey)) return Drop.NONE;
            if (p.folder != null) {
                int rowTop = p.y + HH + 2 + idx * rowH - (int) Math.round(p.scroll);
                boolean after = my > rowTop + rowH / 2.0;
                int ti = after ? idx + 1 : idx;
                before = ti < p.members.size() ? FolderStore.key(p.members.get(ti)) : null;
                if (before != null && before.equals(pressKey)) return Drop.NONE;
                line = rowTop + (after ? rowH : 0) - 1;
            }
        }
        return new Drop(true, p, before, line);
    }

    private void applyDrop(Drop drop) {
        if (!drop.valid() || pressKey == null) return;
        FolderStore store = FolderStore.get();
        Panel target = drop.panel();
        if (target.pinned) {
            if (!store.isPinned(pressKey)) store.setPinned(pressKey, true);
            return;
        }
        if (store.isPinned(pressKey)) store.setPinned(pressKey, false);
        store.placeServerBefore(pressKey, target.folder, drop.beforeKey());
    }

//impt
    private void select(ServerData d) {
        ServerSelectionList l = list();
        if (l == null) return;
        for (ServerSelectionList.Entry e : l.children()) {
            if (e instanceof ServerSelectionList.OnlineServerEntry o && o.getServerData() == d) {
                l.setSelected(e);
                return;
            }
        }
    }

    private void joinServer(ServerData d) {
        ServerSelectionList l = list();
        if (l == null) return;
        for (ServerSelectionList.Entry e : l.children()) {
            if (e instanceof ServerSelectionList.OnlineServerEntry o && o.getServerData() == d) {
                l.setSelected(e);
                o.join();
                return;
            }
        }
    }

    private boolean onStar(Panel p, double mx) {
        return mx >= p.x + p.w - RIGHT_PAD - 14 && mx < p.x + p.w - RIGHT_PAD + 2;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 0) return super.mouseClicked(event, doubleClick);
        double mx = event.x();
        double my = event.y();
        Panel p = panelAt(mx, my);
        if (p == null) return super.mouseClicked(event, doubleClick);

        bringToFront(p.id);
        pressPanelId = p.id;
        pressX = mx;
        pressY = my;
        dragging = false;
        pressServer = null;
        pressKey = null;

        if (my < p.y + HH) {
            if (mx >= p.x + p.w - 20) {
                press = Press.BUTTON;
            } else if (p.folder != null && mx >= p.x + 3 && mx <= p.x + 16) {
                press = Press.DOT;
            } else {
                press = Press.PANEL;
                grabOffX = mx - p.x;
                grabOffY = my - p.y;
            }
            return true;
        }

        if (!on(FolderStore.OPT_LOCK) && onGrip(p, mx, my)) {
            if (doubleClick) {
                FolderStore.get().clearPanelSize(p.id);
                press = Press.NONE;
                return true;
            }
            press = Press.RESIZE;
            startW = p.w;
            startBody = p.bodyH;
            return true;
        }

        if (onScrollbar(p, mx, my)) {
            press = Press.SCROLLBAR;
            double ty = thumbY(p);
            if (my >= ty && my <= ty + thumbH(p)) {
                grabOffY = my - ty;
            } else {
                grabOffY = thumbH(p) / 2.0;
                scrollTo(p, my);
            }
            return true;
        }

        int idx = rowIndexAt(p, my);
        if (idx >= 0) {
            ServerData d = p.members.get(idx);
            select(d);
            if (doubleClick && !onStar(p, mx)) {
                press = Press.NONE;
                joinServer(d);
                return true;
            }
            press = Press.ROW;
            pressServer = d;
            pressKey = FolderStore.key(d);
            return true;
        }

        press = Press.NONE;
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (press == Press.NONE) return super.mouseDragged(event, dragX, dragY);
        double mx = event.x();
        double my = event.y();
        double dist = Math.hypot(mx - pressX, my - pressY);
        Panel p = byId.get(pressPanelId);
        switch (press) {
            case SCROLLBAR -> {
                if (p != null) scrollTo(p, my);
            }
            case PANEL -> {
                if (!dragging && dist > 3) dragging = true;
                if (dragging && p != null && !on(FolderStore.OPT_LOCK)) {
                    liveId = pressPanelId;
                    liveX = clamp(snap((int) (mx - grabOffX)), 0, Math.max(0, this.width - p.w));
                    liveY = clamp(snap((int) (my - grabOffY)), 26, Math.max(26, this.height - HH - 6));
                }
            }
            case RESIZE -> {
                if (p != null) {
                    dragging = true;
                    liveSizeId = pressPanelId;
                    int nw = snap((int) (startW + (mx - pressX)));
                    int nb = snap((int) (startBody + (my - pressY)));
                    liveW = clamp(nw, MIN_W, Math.max(MIN_W, Math.min(MAX_W, this.width - p.x)));
                    liveBody = clamp(nb, MIN_BODY, Math.max(MIN_BODY, this.height - 6 - (p.y + HH)));
                }
            }
            case ROW -> {
                if (!dragging && dist > 5) dragging = true;
            }
            default -> {
            }
        }
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (press == Press.NONE || event.button() != 0) return super.mouseReleased(event);

        FolderStore store = FolderStore.get();
        Press kind = press;
        boolean wasDrag = dragging;
        Panel p = byId.get(pressPanelId);
        press = Press.NONE;
        dragging = false;

        switch (kind) {
            case PANEL -> {
                if (wasDrag) {
                    if (liveId != null) store.setPanelPos(liveId, liveX, liveY);
                } else if (p != null) {
                    store.toggleCollapsed(p.id);
                }
            }
            case BUTTON -> {
                if (p != null) store.toggleCollapsed(p.id);
            }
            case DOT -> {
                if (p != null && p.folder != null) this.minecraft.setScreen(new ColorPickerScreen(this, p.folder));
            }
            case RESIZE -> {
                if (liveSizeId != null) {
                    store.setPanelSize(liveSizeId, liveW, liveBody);
                    if (p != null && store.panelPos(p.id) == null) store.setPanelPos(p.id, p.x, p.y);
                }
            }
            case ROW -> {
                if (wasDrag) applyDrop(computeDrop(event.x(), event.y()));
                else if (p != null && pressKey != null && onStar(p, event.x())) store.togglePin(pressKey);
            }
            default -> {
            }
        }
        liveId = null;
        liveSizeId = null;
        pressServer = null;
        pressKey = null;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        Panel p = panelAt(mouseX, mouseY);
        if (p != null) {
            if (p.maxScroll > 0 && !p.collapsed) {
                scrolls.put(p.id, clamp(p.scroll - scrollY * rowH, 0.0, p.maxScroll));
            }
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }
}