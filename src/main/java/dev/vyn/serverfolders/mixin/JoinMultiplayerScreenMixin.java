package dev.vyn.serverfolders.mixin;

import dev.vyn.serverfolders.FolderStore;
import dev.vyn.serverfolders.ui.FolderServersScreen;
import dev.vyn.serverfolders.ui.FolderUi;
import dev.vyn.serverfolders.ui.ManageFoldersScreen;
import dev.vyn.serverfolders.ui.OrganizeServerScreen;
import dev.vyn.serverfolders.ui.ServerSearch;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(JoinMultiplayerScreen.class)
public abstract class JoinMultiplayerScreenMixin extends Screen {
    @Shadow
    protected ServerSelectionList serverSelectionList;

    @Shadow
    public abstract ServerList getServers();

    @Unique
    private Button serverfolders$organizeButton;
    @Unique
    private Button serverfolders$pinButton;
    @Unique
    private EditBox serverfolders$searchBox;

    protected JoinMultiplayerScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void serverfolders$addButtons(CallbackInfo ci) {
        if (((Object) this).getClass() != JoinMultiplayerScreen.class) return;
        Screen self = this;

        this.serverfolders$searchBox = new EditBox(this.font, 6, 30, Math.max(100, this.width - 12), 20,
                Component.literal("Search servers"));
        this.serverfolders$searchBox.setMaxLength(128);
        this.serverfolders$searchBox.setHint(Component.literal("Search by server name or address"));
        this.serverfolders$searchBox.setValue(ServerSearch.query());
        this.serverfolders$searchBox.setResponder(value -> {
            ServerSearch.setQuery(value);
            if (this.serverSelectionList != null) {
                this.serverSelectionList.updateOnlineServers(this.getServers());
            }
        });
        this.addRenderableWidget(this.serverfolders$searchBox);

        this.addRenderableWidget(Button.builder(Component.literal("Folders"),
                        b -> this.minecraft.setScreen(new ManageFoldersScreen(self)))
                .bounds(6, 6, 56, 20).build());

        this.serverfolders$organizeButton = this.addRenderableWidget(Button.builder(Component.literal("Organize"), b -> {
            ServerData data = serverfolders$selected();
            if (data != null) this.minecraft.setScreen(new OrganizeServerScreen(self, data));
        }).bounds(66, 6, 62, 20).build());

        this.serverfolders$pinButton = this.addRenderableWidget(Button.builder(Component.literal("Pin"), b -> {
            ServerData data = serverfolders$selected();
            if (data == null) return;
            FolderStore.get().togglePin(FolderStore.key(data));
            FolderUi.refresh(self);
        }).bounds(132, 6, 52, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Modern UI"), b -> {
            FolderStore.get().setCustomUi(true);
            this.minecraft.setScreen(new FolderServersScreen(new TitleScreen()));
        }).bounds(188, 6, 70, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (this.serverfolders$organizeButton != null && this.serverfolders$pinButton != null) {
            ServerData data = serverfolders$selected();
            this.serverfolders$organizeButton.active = data != null;
            this.serverfolders$pinButton.active = data != null;
            boolean pinned = data != null && FolderStore.get().isPinned(FolderStore.key(data));
            this.serverfolders$pinButton.setMessage(Component.literal(pinned ? "Unpin" : "Pin"));
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Unique
    private ServerData serverfolders$selected() {
        if (this.serverSelectionList == null) return null;
        ServerSelectionList.Entry entry = this.serverSelectionList.getSelected();
        return entry instanceof ServerSelectionList.OnlineServerEntry online ? online.getServerData() : null;
    }
}
