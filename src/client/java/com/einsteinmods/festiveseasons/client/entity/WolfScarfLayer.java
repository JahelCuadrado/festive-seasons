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
import net.minecraft.util.CommonColors;
import net.minecraft.world.item.DyeColor;

/**
 * A scarf in the collar's colour on tamed adult wolves, drawn over the collar the way vanilla's
 * {@code WolfCollarLayer} draws it (same model, own texture, one order later so it covers it).
 */
final class WolfScarfLayer extends RenderLayer<WolfRenderState, WolfModel> {
  private static final Identifier TEXTURE = FestiveSeasons.id("textures/entity/scarf/wolf.png");

  WolfScarfLayer(RenderLayerParent<WolfRenderState, WolfModel> renderer) {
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
    DyeColor collar = state.collarColor;
    if (collar == null || state.isBaby || !FestiveSeasonsState.look().scarves()) {
      return;
    }
    coloredCutoutModelCopyLayerRender(
        getParentModel(),
        TEXTURE,
        poseStack,
        submitNodeCollector,
        lightCoords,
        state,
        CommonColors.TEXTURE_TINT_COLORS.pick(collar),
        ScarfLayers.ORDER);
  }
}
