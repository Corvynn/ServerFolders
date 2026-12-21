package dev.vyn.serverfolders.ui;

import dev.vyn.serverfolders.mixin.JoinMultiplayerScreenAccessor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;

public final class FolderUi {
    private FolderUi() {}

    public static void refresh(Screen screen) {
        if (screen instanceof JoinMultiplayerScreen join) {
            ServerSelectionList list = ((JoinMultiplayerScreenAccessor) join).serverfolders$getList();
            if (list != null) list.updateOnlineServers(join.getServers());
        }
    }
}
