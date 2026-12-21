package dev.vyn.serverfolders.mixin;

import dev.vyn.serverfolders.FolderStore;
import net.minecraft.client.gui.screens.multiplayer.FolderHeaderEntry;
import dev.vyn.serverfolders.ui.ServerListLayout;
import dev.vyn.serverfolders.ui.ServerSearch;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import net.minecraft.client.multiplayer.ServerData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

@Mixin(ServerSelectionList.class)
public abstract class ServerSelectionListMixin extends ObjectSelectionList<ServerSelectionList.Entry> {
    protected ServerSelectionListMixin(Minecraft minecraft, int width, int height, int y, int itemHeight) {
        super(minecraft, width, height, y, itemHeight);
    }

    @Inject(method = {"updateOnlineServers", "updateNetworkServers"}, at = @At("TAIL"))
    private void serverfolders$organize(CallbackInfo ci) {
        if (FolderStore.get().isCustomUi()) return;

        ServerSelectionList self = (ServerSelectionList) (Object) this;
        List<ServerSelectionList.OnlineServerEntry> online = new ArrayList<>();
        List<ServerSelectionList.Entry> rest = new ArrayList<>();
        for (ServerSelectionList.Entry entry : this.children()) {
            if (entry instanceof ServerSelectionList.OnlineServerEntry server) online.add(server);
            else if (!(entry instanceof FolderHeaderEntry)) rest.add(entry);
        }

        List<ServerData> datas = new ArrayList<>();
        for (ServerSelectionList.OnlineServerEntry server : online) datas.add(server.getServerData());
        FolderStore.get().reconcile(datas);

        String query = ServerSearch.query();
        if (!FolderStore.get().isActive() && query.isEmpty()) return;

        online.removeIf(server -> !ServerSearch.matches(server.getServerData()));

        List<ServerSelectionList.Entry> built = ServerListLayout.build(self, online);
        built.addAll(rest);

        double scroll = this.scrollAmount();
        ServerSelectionList.Entry selected = this.getSelected();

        this.clearEntries();
        for (ServerSelectionList.Entry entry : built) this.addEntry(entry);

        if (selected != null && built.contains(selected)) this.setSelected(selected);
        this.setScrollAmount(scroll);
    }
}
