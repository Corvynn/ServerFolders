package dev.vyn.serverfolders;

import net.fabricmc.api.ClientModInitializer;

public class ServerFoldersClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        FolderStore.get();
    }
}
