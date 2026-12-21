package net.minecraft.client.gui.screens.multiplayer;

import dev.vyn.serverfolders.FolderStore;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

public final class FolderHeaderEntry extends ServerSelectionList.Entry {
    private final ServerSelectionList list;
    private final String id;
    private final Component label;
    private final int count;
    private final boolean collapsed;

    public FolderHeaderEntry(ServerSelectionList list, String id, Component label, int count, boolean collapsed) {
        this.list = list;
        this.id = id;
        this.label = label;
        this.count = count;
        this.collapsed = collapsed;
    }

    @Override
    public void renderContent(GuiGraphics graphics, int mouseX, int mouseY, boolean hovered, float partialTick) {
        Font font = Minecraft.getInstance().font;
        int x = this.getContentX();
        int w = this.getContentWidth();
        int mid = this.getContentY() + this.getContentHeight() / 2;
        int top = mid - 11;
        int bottom = mid + 11;

        graphics.fill(x, top, x + w, bottom, hovered ? 0x80404040 : 0x66000000);
        graphics.fill(x, top, x + 2, bottom, 0xFF55AAFF);

        Component text = Component.literal(this.collapsed ? "\u25B6 " : "\u25BC ")
                .append(this.label)
                .append(Component.literal("  (" + this.count + ")").withStyle(ChatFormatting.GRAY));
        graphics.drawString(font, text, x + 8, mid - 4, 0xFFFFFFFF);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 0) return false;
        FolderStore.get().toggleCollapsed(this.id);
        Minecraft mc = Minecraft.getInstance();
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        if (mc.screen instanceof JoinMultiplayerScreen screen) {
            this.list.updateOnlineServers(screen.getServers());
        }
        return true;
    }

    @Override
    public void join() {
    }

    @Override
    boolean matches(ServerSelectionList.Entry other) {
        return other instanceof FolderHeaderEntry header && header.id.equals(this.id);
    }

    @Override
    public Component getNarration() {
        return Component.literal(this.label.getString() + ", " + this.count + " servers, "
                + (this.collapsed ? "collapsed" : "expanded"));
    }
}