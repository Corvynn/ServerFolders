package dev.vyn.serverfolders.ui;

import dev.vyn.serverfolders.FolderStore;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.List;

public class ManageFoldersScreen extends Screen {
    private final Screen parent;
    private int selected = 0;
    private String pendingText = "";
    private Component status = CommonComponents.EMPTY;

    private Button folderButton;
    private Button renameButton;
    private Button deleteButton;
    private Button upButton;
    private Button downButton;
    private EditBox nameBox;

    public ManageFoldersScreen(Screen parent) {
        super(Component.literal("Server Folders"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        FolderStore store = FolderStore.get();
        clampSelection();

        int cx = this.width / 2;
        int y = this.height / 2 - 62;

        this.folderButton = this.addRenderableWidget(Button.builder(folderLabel(), b -> {
            List<FolderStore.Folder> folders = store.folders();
            if (!folders.isEmpty()) selected = (selected + 1) % folders.size();
            refreshWidgets();
        }).bounds(cx - 100, y, 200, 20).build());

        this.nameBox = new EditBox(this.font, cx - 100, y + 28, 200, 20, Component.literal("Folder name"));
        this.nameBox.setMaxLength(FolderStore.MAX_NAME);
        this.nameBox.setHint(Component.literal("Folder name (e.g. SMPs)"));
        this.nameBox.setValue(pendingText);
        this.addRenderableWidget(this.nameBox);

        this.addRenderableWidget(Button.builder(Component.literal("Create new"), b -> {
            String error = store.validateName(nameBox.getValue(), null);
            if (error != null) {
                setError(error);
                return;
            }
            FolderStore.Folder created = store.createFolder(nameBox.getValue());
            selected = store.folders().indexOf(created);
            nameBox.setValue("");
            status = Component.literal("Created \"" + created.name + "\".").withStyle(ChatFormatting.GREEN);
            refreshWidgets();
        }).bounds(cx - 100, y + 54, 98, 20).build());

        this.renameButton = this.addRenderableWidget(Button.builder(Component.literal("Rename selected"), b -> {
            FolderStore.Folder f = selectedFolder();
            if (f == null) return;
            String error = store.validateName(nameBox.getValue(), f);
            if (error != null) {
                setError(error);
                return;
            }
            store.renameFolder(f, nameBox.getValue());
            nameBox.setValue("");
            status = Component.literal("Renamed.").withStyle(ChatFormatting.GREEN);
            refreshWidgets();
        }).bounds(cx + 2, y + 54, 98, 20).build());

        this.deleteButton = this.addRenderableWidget(Button.builder(Component.literal("Delete"), b -> {
            FolderStore.Folder f = selectedFolder();
            if (f == null) return;
            store.deleteFolder(f);
            status = Component.literal("Deleted \"" + f.name + "\". Its servers are back under Other.")
                    .withStyle(ChatFormatting.YELLOW);
            clampSelection();
            refreshWidgets();
        }).bounds(cx - 100, y + 80, 64, 20).build());

        this.upButton = this.addRenderableWidget(Button.builder(Component.literal("Move \u2191"), b -> {
            FolderStore.Folder f = selectedFolder();
            if (f == null) return;
            store.moveFolder(f, -1);
            selected = store.folders().indexOf(f);
            refreshWidgets();
        }).bounds(cx - 32, y + 80, 64, 20).build());

        this.downButton = this.addRenderableWidget(Button.builder(Component.literal("Move \u2193"), b -> {
            FolderStore.Folder f = selectedFolder();
            if (f == null) return;
            store.moveFolder(f, 1);
            selected = store.folders().indexOf(f);
            refreshWidgets();
        }).bounds(cx + 36, y + 80, 64, 20).build());

        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
                .bounds(cx - 100, y + 112, 200, 20).build());

        refreshWidgets();
    }

    private void clampSelection() {
        int size = FolderStore.get().folders().size();
        selected = size == 0 ? -1 : Math.max(0, Math.min(selected, size - 1));
    }

    private FolderStore.Folder selectedFolder() {
        List<FolderStore.Folder> folders = FolderStore.get().folders();
        return selected >= 0 && selected < folders.size() ? folders.get(selected) : null;
    }

    private Component folderLabel() {
        FolderStore.Folder f = selectedFolder();
        if (f == null) return Component.literal("No folders yet - create one below");
        return Component.literal("Folder: " + f.name + " (" + f.servers.size() + ")");
    }

    private void refreshWidgets() {
        boolean has = selectedFolder() != null;
        folderButton.setMessage(folderLabel());
        folderButton.active = has;
        renameButton.active = has;
        deleteButton.active = has;
        upButton.active = has;
        downButton.active = has;
    }

    private void setError(String message) {
        status = Component.literal(message).withStyle(ChatFormatting.RED);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, this.height / 2 - 90, 0xFFFFFFFF);
        graphics.drawCenteredString(this.font, status, this.width / 2, this.height / 2 + 76, 0xFFFFFFFF);
    }

    @Override
    public void resize(int width, int height) {
        this.pendingText = this.nameBox == null ? "" : this.nameBox.getValue();
        super.resize(width, height);
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(parent);
        FolderUi.refresh(parent);
    }
}
