package com.einsteinmods.festiveseasons.client.mixin;

import com.einsteinmods.festiveseasons.client.menu.ChristmasSplashes;
import net.minecraft.client.gui.components.SplashRenderer;
import net.minecraft.client.resources.SplashManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Christmas splash texts on the title screen: {@code SplashManager#getSplash} (called once each
 * time the title screen opens) returns one of {@link ChristmasSplashes} while the Christmas menu
 * shows, else vanilla's pick.
 */
@Mixin(SplashManager.class)
abstract class SplashManagerMixin {
  @Inject(method = "getSplash", at = @At("HEAD"), cancellable = true)
  private void festiveseasons$christmasSplash(CallbackInfoReturnable<SplashRenderer> cir) {
    SplashRenderer splash = ChristmasSplashes.pick();
    if (splash != null) {
      cir.setReturnValue(splash);
    }
  }
}
