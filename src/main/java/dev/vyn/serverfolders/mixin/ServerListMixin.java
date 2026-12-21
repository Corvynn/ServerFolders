package dev.vyn.serverfolders.mixin;

import dev.vyn.serverfolders.FolderStore;
import net.minecraft.client.multiplayer.ServerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerList.class)
public abstract class ServerListMixin {
    @Inject(method = "swap", at = @At("HEAD"), cancellable = true)
    private void serverfolders$blockManualReorder(int first, int second, CallbackInfo ci) {
        if (FolderStore.get().isActive()) ci.cancel();
    }
}
