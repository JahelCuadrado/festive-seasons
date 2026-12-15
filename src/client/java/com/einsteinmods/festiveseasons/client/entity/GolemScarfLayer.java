package com.einsteinmods.festiveseasons.client.entity;

import com.einsteinmods.festiveseasons.FestiveSeasons;
import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.animal.golem.IronGolemModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.IronGolemRenderState;
import net.minecraft.resources.Identifier;

/**
 * A knitted scarf on every iron golem: the golem's own model drawn again with a scarf-only texture,
 * as vanilla does for its cracks ({@code IronGolemCrackinessLayer}). One model submit per visible
 * golem per frame while scarves are on.
 */
final class GolemScarfLayer extends RenderLayer<IronGolemRenderState, IronGolemModel> {
  private static final Identifier TEXTURE =
      FestiveSeasons.id("textures/entity/scarf/iron_golem.png");

  GolemScarfLayer(RenderLayerParent<IronGolemRenderState, IronGolemModel> renderer) {
    super(renderer);
  }

  @Override
  public void submit(
      PoseStack poseStack,
      SubmitNodeCollector submitNodeCollector,
      int lightCoords,
      IronGolemRenderState state,
      float yRot,
      float xRot) {
    if (!FestiveSeasonsState.look().scarves()) {
      return;
    }
    coloredCutoutModelCopyLayerRender(
        getParentModel(),
        TEXTURE,
        poseStack,
        submitNodeCollector,
        lightCoords,
        state,
        ScarfLayers.UNTINTED,
        ScarfLayers.ORDER);
  }
}
