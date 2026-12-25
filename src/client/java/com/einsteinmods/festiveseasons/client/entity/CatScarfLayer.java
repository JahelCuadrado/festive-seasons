package com.einsteinmods.festiveseasons.client.entity;

import com.einsteinmods.festiveseasons.FestiveSeasons;
import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.animal.feline.AbstractFelineModel;
import net.minecraft.client.model.animal.feline.AdultCatModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.CatRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.CommonColors;
import net.minecraft.world.item.DyeColor;

/**
 * A scarf in the collar's colour on tamed adult cats, on vanilla's slightly inflated collar model
 * ({@code ModelLayers.CAT_COLLAR}, as {@code CatCollarLayer} uses), one order after the collar.
 */
final class CatScarfLayer extends RenderLayer<CatRenderState, AbstractFelineModel<CatRenderState>> {
  private static final Identifier TEXTURE = FestiveSeasons.id("textures/entity/scarf/cat.png");

  private final AdultCatModel collarModel;

  CatScarfLayer(
      RenderLayerParent<CatRenderState, AbstractFelineModel<CatRenderState>> renderer,
      EntityModelSet modelSet) {
    super(renderer);
    this.collarModel = new AdultCatModel(modelSet.bakeLayer(ModelLayers.CAT_COLLAR));
  }

  @Override
  public void submit(
      PoseStack poseStack,
      SubmitNodeCollector submitNodeCollector,
      int lightCoords,
      CatRenderState state,
      float yRot,
      float xRot) {
    DyeColor collar = state.collarColor;
    if (collar == null || state.isBaby || !FestiveSeasonsState.look().scarves()) {
      return;
    }
    coloredCutoutModelCopyLayerRender(
        collarModel,
        TEXTURE,
        poseStack,
        submitNodeCollector,
        lightCoords,
        state,
        CommonColors.TEXTURE_TINT_COLORS.pick(collar),
        ScarfLayers.ORDER);
  }
}
