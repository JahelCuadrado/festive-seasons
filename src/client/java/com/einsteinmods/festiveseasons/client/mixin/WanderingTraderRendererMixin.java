package com.einsteinmods.festiveseasons.client.mixin;

import com.einsteinmods.festiveseasons.client.entity.ReaperTrader;
import com.einsteinmods.festiveseasons.client.entity.SantaTrader;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.renderer.entity.WanderingTraderRenderer;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The wandering trader dressed as Santa Claus, or as the Grim Reaper at Halloween: {@code
 * WanderingTraderRenderer#getTextureLocation} returns that skin instead of vanilla's. Same model
 * and UVs; nothing about the trader changes but the picture.
 */
@Mixin(WanderingTraderRenderer.class)
abstract class WanderingTraderRendererMixin {
  @ModifyReturnValue(
      method =
          "getTextureLocation(Lnet/minecraft/client/renderer/entity/state/VillagerRenderState;)Lnet/minecraft/resources/Identifier;",
      at = @At("RETURN"))
  private Identifier festiveseasons$santaSkin(Identifier original) {
    return SantaTrader.dressesTrader()
        ? SantaTrader.SKIN
        : ReaperTrader.dressesTrader() ? ReaperTrader.SKIN : original;
  }
}
