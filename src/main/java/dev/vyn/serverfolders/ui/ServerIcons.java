package dev.vyn.serverfolders.ui;

import dev.vyn.serverfolders.mixin.OnlineServerEntryAccessor;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.FaviconTexture;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import net.minecraft.client.renderer.RenderPipelines;

final class ServerIcons {
    private ServerIcons() {}

    static boolean draw(GuiGraphics g, ServerSelectionList.OnlineServerEntry entry, int x, int y, int size) {
        if (entry == null) return false;
        try {
            FaviconTexture icon = ((OnlineServerEntryAccessor) (Object) entry).serverfolders$getIcon();
            if (icon == null) return false;
            var texture = icon.textureLocation();
            g.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0.0F, 0.0F, size, size, size, size);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }
}
