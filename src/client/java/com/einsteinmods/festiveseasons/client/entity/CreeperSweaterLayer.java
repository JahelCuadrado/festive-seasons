package com.einsteinmods.festiveseasons.client.entity;

import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.monster.creeper.CreeperModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.CreeperRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;

/**
 * A green and red knitted sweater on creepers: the creeper model drawn again with a texture that
 * covers only the body (the head and its face stay vanilla), like vanilla's model copy layers. It
 * flashes white with the body before exploding (same overlay as {@code
 * CreeperRenderer#getWhiteOverlayProgress}); the charged glow ({@code CreeperPowerLayer}) is a
 * separate, larger model and still shows. One model submit per creeper per frame while the look is
 * on.
 */
final class CreeperSweaterLayer extends RenderLayer<CreeperRenderState, CreeperModel> {
  /** After the base model (order 0), like vanilla's copy layers. */
  private static final int ORDER = 1;

  private static final float FLASH_STEPS = 10.0F;
  private static final float FLASH_MIN = 0.5F;
  private static final float FLASH_MAX = 1.0F;

  private final RenderType renderType = RenderTypes.entityCutout(ChristmasSweaters.CREEPER);

  CreeperSweaterLayer(RenderLayerParent<CreeperRenderState, CreeperModel> renderer) {
    super(renderer);
  }

  @Override
  public void submit(
      PoseStack poseStack,
      SubmitNodeCollector submitNodeCollector,
      int lightCoords,
      CreeperRenderState state,
      float yRot,
      float xRot) {
    if (state.isInvisible || !FestiveSeasonsState.look().christmasSweaters()) {
      return;
    }
    submitNodeCollector
        .order(ORDER)
        .submitModel(
            getParentModel(),
            state,
            poseStack,
            renderType,
            lightCoords,
            LivingEntityRenderer.getOverlayCoords(state, whiteFlash(state.swelling)),
            ScarfLayers.UNTINTED,
            null,
            state.outlineColor);
  }

  /** Copy of {@code CreeperRenderer#getWhiteOverlayProgress} (protected there). */
  private static float whiteFlash(float swelling) {
    return (int) (swelling * FLASH_STEPS) % 2 == 0
        ? 0.0F
        : Mth.clamp(swelling, FLASH_MIN, FLASH_MAX);
  }
}
