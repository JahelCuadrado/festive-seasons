package com.einsteinmods.festiveseasons.client.mixin;

import com.einsteinmods.festiveseasons.client.sky.BloodMoon;
import com.einsteinmods.festiveseasons.client.sky.NorthernLights;
import com.einsteinmods.festiveseasons.client.sky.SantaSleigh;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.world.level.MoonPhase;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Northern lights and Santa's sleigh in the Overworld sky: drawn in vanilla's sky render pass right
 * after {@code SkyRenderer#renderSunMoonAndStars} (only called for the Overworld-style sky, the
 * only one with a moon), so they sit behind clouds, terrain and weather like the stars, and the
 * sleigh in front of the moon. The handler never reads {@code ci} (no allocation).
 */
@Mixin(SkyRenderer.class)
abstract class SkyRendererMixin {
  @Inject(method = "renderSunMoonAndStars", at = @At("TAIL"))
  private void festiveseasons$skyExtras(
      RenderPass renderPass,
      PoseStack poseStack,
      float sunAngle,
      float moonAngle,
      float starAngle,
      MoonPhase moonPhase,
      float rainBrightness,
      float starBrightness,
      CallbackInfo ci) {
    NorthernLights.render(renderPass, rainBrightness, starBrightness);
    SantaSleigh.render(renderPass, moonAngle, rainBrightness);
  }

  /** Halloween's blood moon: the colour multiplier of {@code SkyRenderer#renderMoon}. */
  @ModifyArg(
      method = "renderMoon",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/client/renderer/DynamicGpuData;writeTransform(Lorg/joml/Matrix4f;Lorg/joml/Vector4f;)Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;"),
      index = 1)
  private Vector4f festiveseasons$bloodMoon(Vector4f colour) {
    return BloodMoon.tint(colour);
  }
}
