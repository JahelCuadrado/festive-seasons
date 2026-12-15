package com.einsteinmods.festiveseasons.client.entity;

import com.einsteinmods.festiveseasons.FestiveSeasons;
import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.animal.golem.SnowGolemModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;

/**
 * Dresses every snow golem as a snowman: coal face, carrot nose, woolly hat and scarf ({@link
 * SnowGolemDressModel}). The pumpkin is hidden by {@code SnowGolemRendererMixin}. One model submit
 * per visible snow golem per frame while the look is on; nothing when it is off.
 *
 * <p>Typed on {@link LivingEntityRenderState}, the state {@link SnowGolemModel} animates: Fabric's
 * layer registration wants the layer's state to match the model's exactly.
 */
final class SnowGolemDressLayer extends RenderLayer<LivingEntityRenderState, SnowGolemModel> {
  private static final Identifier TEXTURE =
      FestiveSeasons.id("textures/entity/snow_golem/christmas.png");

  private final SnowGolemDressModel dress = new SnowGolemDressModel();

  SnowGolemDressLayer(RenderLayerParent<LivingEntityRenderState, SnowGolemModel> renderer) {
    super(renderer);
  }

  @Override
  public void submit(
      PoseStack poseStack,
      SubmitNodeCollector submitNodeCollector,
      int lightCoords,
      LivingEntityRenderState state,
      float yRot,
      float xRot) {
    if (!FestiveSeasonsState.look().snowGolems()) {
      return;
    }
    coloredCutoutModelCopyLayerRender(
        dress,
        TEXTURE,
        poseStack,
        submitNodeCollector,
        lightCoords,
        state,
        ScarfLayers.UNTINTED,
        ScarfLayers.ORDER);
  }
}
