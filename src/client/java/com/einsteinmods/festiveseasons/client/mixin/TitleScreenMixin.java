package com.einsteinmods.festiveseasons.client.mixin;

import com.einsteinmods.festiveseasons.client.menu.TitleSnow;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Falling snow over the title screen panorama: drawn right after {@code
 * TitleScreen#extractRenderState} extracts the panorama ({@code Screen#extractPanorama}), so the
 * logo, splash and buttons stay on top. Title screen only; never in game.
 */
@Mixin(TitleScreen.class)
abstract class TitleScreenMixin {
  @Inject(
      method = "extractRenderState",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/client/gui/screens/TitleScreen;extractPanorama(Lnet/minecraft/client/gui/GuiGraphicsExtractor;F)V",
              shift = At.Shift.AFTER))
  private void festiveseasons$fallingSnow(
      GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
    TitleSnow.extract(graphics);
  }
}
