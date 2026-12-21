package dev.vyn.serverfolders.ui;

import dev.vyn.serverfolders.FolderStore;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.List;

public class OptionsScreen extends Screen {
    private final Screen parent;

    public OptionsScreen(Screen parent) {
        super(Component.literal("Server Folders - Options"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        FolderStore store = FolderStore.get();
        List<FolderStore.Option> options = FolderStore.OPTIONS;
        int cx = this.width / 2;
        int bw = 180;
        int rows = (options.size() + 1) / 2;
        int startY = Math.max(40, this.height / 2 - (rows * 24 + 40) / 2);

        for (int i = 0; i < options.size(); i++) {
            FolderStore.Option option = options.get(i);
            int col = i % 2;
            int row = i / 2;
            int x = col == 0 ? cx - bw - 3 : cx + 3;
            int y = startY + row * 24;
            this.addRenderableWidget(Button.builder(label(store, option), b -> {
                store.setOn(option.key(), !store.isOn(option.key()));
                b.setMessage(label(store, option));
            }).bounds(x, y, bw, 20).build());
        }

        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
                .bounds(cx - 100, startY + rows * 24 + 12, 200, 20).build());
    }

    private static Component label(FolderStore store, FolderStore.Option option) {
        boolean on = store.isOn(option.key());
        return Component.literal(option.label() + ": ")
                .append(Component.literal(on ? "ON" : "OFF").withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 20, 0xFFFFFFFF);
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(parent);
    }
}
