package dev.vyn.serverfolders.mixin;

import dev.vyn.serverfolders.FolderStore;
import dev.vyn.serverfolders.ui.FolderServersScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
        private Screen serverfolders$useModernServerList(Screen screen) {
       if (screen != null && screen.getClass() == JoinMultiplayerScreen.class && FolderStore.get().isCustomUi()) {
          Screen parent = ((JoinMultiplayerScreenAccessor) screen).serverfolders$getLastScreen();
           return new FolderServersScreen(parent);
       }
        return screen;
    }
}
