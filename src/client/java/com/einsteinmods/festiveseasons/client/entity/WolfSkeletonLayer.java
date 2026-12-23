package com.einsteinmods.festiveseasons.client.entity;

import com.einsteinmods.festiveseasons.FestiveSeasons;
import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.animal.wolf.WolfModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.WolfRenderState;
import net.minecraft.resources.Identifier;

/**
 * Halloween's skeleton suit on tamed adult wolves: bones over black fur on the wolf's own boxes,
 * the head bare (texture {@code wolf_skeleton()} in {@code tools/make_textures.py}). One model
 * submit per dressed wolf per frame.
 */
final class WolfSkeletonLayer extends RenderLayer<WolfRenderState, WolfModel> {
  private static final Identifier TEXTURE =
      FestiveSeasons.id("textures/entity/mob_costume/wolf_skeleton.png");

  WolfSkeletonLayer(RenderLayerParent<WolfRenderState, WolfModel> renderer) {
    super(renderer);
  }

  @Override
  public void submit(
      PoseStack poseStack,
      SubmitNodeCollector submitNodeCollector,
      int lightCoords,
      WolfRenderState state,
      float yRot,
      float xRot) {
    if (state.collarColor == null
        || state.isBaby
        || !FestiveSeasonsState.look().halloween().petCostumes()) {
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
