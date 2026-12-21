package dev.vyn.serverfolders.ui;

import net.minecraft.client.gui.screens.multiplayer.FolderHeaderEntry;
import dev.vyn.serverfolders.FolderStore;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

public final class ServerListLayout {
    private ServerListLayout() {}

    public static List<ServerSelectionList.Entry> build(ServerSelectionList list,
                                                        List<ServerSelectionList.OnlineServerEntry> online) {
        FolderStore store = FolderStore.get();
        List<ServerSelectionList.Entry> out = new ArrayList<>();

        List<ServerSelectionList.OnlineServerEntry> pinned = new ArrayList<>();
        List<ServerSelectionList.OnlineServerEntry> unpinned = new ArrayList<>();
        for (ServerSelectionList.OnlineServerEntry entry : online) {
            String key = FolderStore.key(entry.getServerData());
            (store.isPinned(key) ? pinned : unpinned).add(entry);
        }

        if (!pinned.isEmpty()) {
            addSection(out, list, FolderStore.PINNED_ID, Component.literal("\u2605 Pinned"), pinned);
        }

        List<ServerSelectionList.OnlineServerEntry> remaining = new ArrayList<>(unpinned);
        for (FolderStore.Folder folder : store.folders()) {
            List<ServerSelectionList.OnlineServerEntry> members = new ArrayList<>();
            for (ServerSelectionList.OnlineServerEntry entry : unpinned) {
                if (folder.servers.contains(FolderStore.key(entry.getServerData()))) members.add(entry);
            }
            remaining.removeAll(members);
            if (!members.isEmpty() || ServerSearch.query().isEmpty()) {
                addSection(out, list, FolderStore.folderId(folder), Component.literal("\u25A0 " + folder.name), members);
            }
        }

        if (!remaining.isEmpty()) {
            addSection(out, list, FolderStore.OTHER_ID, Component.literal("Other servers"), remaining);
        }
        return out;
    }

    private static void addSection(List<ServerSelectionList.Entry> out, ServerSelectionList list, String id,
                                   Component label, List<ServerSelectionList.OnlineServerEntry> members) {
        boolean collapsed = FolderStore.get().isCollapsed(id);
        out.add(new FolderHeaderEntry(list, id, label, members.size(), collapsed));
        if (!collapsed) out.addAll(members);
    }
}
