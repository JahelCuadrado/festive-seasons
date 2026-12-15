package com.einsteinmods.festiveseasons.client.mixin;

import com.einsteinmods.festiveseasons.client.colour.ColdColours;
import net.minecraft.client.resources.GrassColorReloadListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Keeps the vanilla grass colormap and installs its wintry copy when cold colours are on. Vanilla
 * hands the loaded pixels straight to {@code GrassColor#init} in {@code
 * GrassColorReloadListener#apply}.
 */
@Mixin(GrassColorReloadListener.class)
abstract class GrassColorReloadListenerMixin {
  @Redirect(
      method =
          "apply([ILnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/GrassColor;init([I)V"))
  private void festiveseasons$keepAndFrost(int[] pixels) {
    ColdColours.loadGrass(pixels);
  }
}
