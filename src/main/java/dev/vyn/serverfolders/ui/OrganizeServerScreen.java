package dev.vyn.serverfolders.ui;

import dev.vyn.serverfolders.FolderStore;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.List;

public class OrganizeServerScreen extends Screen {
    private final Screen parent;
    private final ServerData server;
    private final String key;
    private String pendingText = "";
    private Component status = CommonComponents.EMPTY;

    private Button folderButton;
    private Button pinButton;
    private EditBox newFolderBox;

    public OrganizeServerScreen(Screen parent, ServerData server) {
        super(Component.literal("Organize server"));
        this.parent = parent;
        this.server = server;
        this.key = FolderStore.key(server);
    }

    @Override
    protected void init() {
        FolderStore store = FolderStore.get();
        int cx = this.width / 2;
        int y = this.height / 2 - 50;

        this.folderButton = this.addRenderableWidget(Button.builder(folderLabel(), b -> {
            List<FolderStore.Folder> folders = store.folders();
            if (folders.isEmpty()) return;
            FolderStore.Folder current = store.folderOf(key);
            int index = current == null ? -1 : folders.indexOf(current);
            index++;
            store.moveToFolder(key, index >= folders.size() ? null : folders.get(index));
            refreshWidgets();
        }).bounds(cx - 100, y, 200, 20).build());

        this.pinButton = this.addRenderableWidget(Button.builder(pinLabel(), b -> {
            store.togglePin(key);
            refreshWidgets();
        }).bounds(cx - 100, y + 24, 200, 20).build());

        this.newFolderBox = new EditBox(this.font, cx - 100, y + 56, 200, 20, Component.literal("New folder"));
        this.newFolderBox.setMaxLength(FolderStore.MAX_NAME);
        this.newFolderBox.setHint(Component.literal("Or type a new folder name..."));
        this.newFolderBox.setValue(pendingText);
        this.addRenderableWidget(this.newFolderBox);

        this.addRenderableWidget(Button.builder(Component.literal("Create folder & move here"), b -> {
            String error = store.validateName(newFolderBox.getValue(), null);
            if (error != null) {
                status = Component.literal(error).withStyle(ChatFormatting.RED);
                return;
            }
            FolderStore.Folder created = store.createFolder(newFolderBox.getValue());
            store.moveToFolder(key, created);
            newFolderBox.setValue("");
            status = Component.literal("Moved into \"" + created.name + "\".").withStyle(ChatFormatting.GREEN);
            refreshWidgets();
        }).bounds(cx - 100, y + 80, 200, 20).build());

        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
                .bounds(cx - 100, y + 112, 200, 20).build());
    }

    private Component folderLabel() {
        FolderStore store = FolderStore.get();
        if (store.folders().isEmpty()) return Component.literal("Folder: none (create one below)");
        FolderStore.Folder f = store.folderOf(key);
        return Component.literal("Folder: " + (f == null ? "None" : f.name) + "  (click to change)");
    }

    private Component pinLabel() {
        return Component.literal("Pinned to top: " + (FolderStore.get().isPinned(key) ? "ON" : "OFF"));
    }

    private void refreshWidgets() {
        folderButton.setMessage(folderLabel());
        pinButton.setMessage(pinLabel());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, this.height / 2 - 90, 0xFFFFFFFF);
        graphics.drawCenteredString(this.font, Component.literal(server.name + "  \u2022  " + server.ip),
                this.width / 2, this.height / 2 - 74, 0xFFAAAAAA);
        graphics.drawCenteredString(this.font, status, this.width / 2, this.height / 2 + 76, 0xFFFFFFFF);
    }

    @Override
    public void resize(int width, int height) {
        this.pendingText = this.newFolderBox == null ? "" : this.newFolderBox.getValue();
        super.resize(width, height);
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(parent);
        FolderUi.refresh(parent);
    }
}
