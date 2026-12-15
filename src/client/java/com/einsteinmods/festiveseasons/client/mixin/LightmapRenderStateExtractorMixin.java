package com.einsteinmods.festiveseasons.client.mixin;

import com.einsteinmods.festiveseasons.client.light.WarmLight;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.joml.Vector3fc;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Warm light: the block-light tint vanilla reads from the environment ({@code
 * LightmapRenderStateExtractor#extract} → {@code EnvironmentAttributes.BLOCK_LIGHT_TINT}) is warmed
 * before it reaches the lightmap uniform. Light levels are never touched.
 */
@Mixin(LightmapRenderStateExtractor.class)
abstract class LightmapRenderStateExtractorMixin {
  @WrapOperation(
      method = "extract",
      at =
          @At(
              value = "FIELD",
              target =
                  "Lnet/minecraft/client/renderer/state/LightmapRenderState;blockLightTint:Lorg/joml/Vector3fc;",
              opcode = Opcodes.PUTFIELD))
  private void festiveseasons$warmLight(
      LightmapRenderState state, Vector3fc tint, Operation<Void> original) {
    original.call(state, WarmLight.tint(tint));
  }
}
