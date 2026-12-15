package com.einsteinmods.festiveseasons.client.mixin;

import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.entity.SnowGolemRenderer;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Christmas snow golems are drawn without their pumpkin: {@code
 * SnowGolemRenderer#extractRenderState} fills the head block only when {@code
 * SnowGolem#hasPumpkin}, so the renderer is told there is none and {@code SnowGolemHeadLayer} draws
 * nothing. Only the render state changes; the golem keeps its pumpkin (shearing, drops and
 * everything else stay vanilla).
 */
@Mixin(SnowGolemRenderer.class)
abstract class SnowGolemRendererMixin {
  @WrapOperation(
      method =
          "extractRenderState(Lnet/minecraft/world/entity/animal/golem/SnowGolem;Lnet/minecraft/client/renderer/entity/state/SnowGolemRenderState;F)V",
      at =
          @At(
              value = "INVOKE",
              target = "Lnet/minecraft/world/entity/animal/golem/SnowGolem;hasPumpkin()Z"))
  private boolean festiveseasons$hidePumpkin(SnowGolem golem, Operation<Boolean> original) {
    return !FestiveSeasonsState.look().snowGolems() && original.call(golem);
  }
}
