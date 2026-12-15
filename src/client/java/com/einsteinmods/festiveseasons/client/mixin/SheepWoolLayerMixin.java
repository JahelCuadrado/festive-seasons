package com.einsteinmods.festiveseasons.client.mixin;

import com.einsteinmods.festiveseasons.client.entity.ChristmasSweaters;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.SheepWoolLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.SheepRenderState;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * White sheep in Christmas sweaters: {@code SheepWoolLayer#submit} draws the unsheared wool with
 * {@code coloredCutoutModelCopyLayerRender(model, sheep_wool.png, ..., state.getWoolColor(), ...)};
 * for adult sheep with undyed wool that call gets the sweater texture and no tint. Dyed, rainbow,
 * baby, sheared and invisible sheep are untouched. Only the picture changes: the wool colour,
 * shearing and drops stay vanilla. Allocation-free ({@code @ModifyArg} with the call's arguments).
 */
@Mixin(SheepWoolLayer.class)
abstract class SheepWoolLayerMixin {
  @Unique private static final int UNTINTED = -1;

  @ModifyArg(
      method =
          "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/SheepRenderState;FF)V",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/client/renderer/entity/layers/SheepWoolLayer;coloredCutoutModelCopyLayerRender(Lnet/minecraft/client/model/Model;Lnet/minecraft/resources/Identifier;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;II)V"),
      index = 1)
  private Identifier festiveseasons$sweaterTexture(
      Model<?> model,
      Identifier texture,
      PoseStack poseStack,
      SubmitNodeCollector submitNodeCollector,
      int lightCoords,
      LivingEntityRenderState state,
      int color,
      int order) {
    return state instanceof SheepRenderState sheep && ChristmasSweaters.dressesSheep(sheep)
        ? ChristmasSweaters.SHEEP
        : texture;
  }

  @ModifyArg(
      method =
          "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/SheepRenderState;FF)V",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/client/renderer/entity/layers/SheepWoolLayer;coloredCutoutModelCopyLayerRender(Lnet/minecraft/client/model/Model;Lnet/minecraft/resources/Identifier;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;II)V"),
      index = 6)
  private int festiveseasons$sweaterColour(
      Model<?> model,
      Identifier texture,
      PoseStack poseStack,
      SubmitNodeCollector submitNodeCollector,
      int lightCoords,
      LivingEntityRenderState state,
      int color,
      int order) {
    return state instanceof SheepRenderState sheep && ChristmasSweaters.dressesSheep(sheep)
        ? UNTINTED
        : color;
  }
}
