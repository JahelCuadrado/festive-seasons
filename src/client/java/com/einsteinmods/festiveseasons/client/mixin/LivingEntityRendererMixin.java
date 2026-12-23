package com.einsteinmods.festiveseasons.client.mixin;

import com.einsteinmods.festiveseasons.client.entity.MobCostumeLayer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Picks each mob's Halloween costume at the end of {@code LivingEntityRenderer#extractRenderState},
 * the last place that knows the entity. Cost per visible living entity per frame: one look read and
 * one field write (plus a hash of its id at Halloween); never reads {@code ci} (no allocation).
 */
@Mixin(LivingEntityRenderer.class)
abstract class LivingEntityRendererMixin {
  @Inject(
      method =
          "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
      at = @At("TAIL"))
  private void festiveseasons$pickCostume(
      LivingEntity entity, LivingEntityRenderState state, float partialTicks, CallbackInfo ci) {
    MobCostumeLayer.pick(entity, state);
  }
}
