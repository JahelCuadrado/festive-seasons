package com.einsteinmods.festiveseasons.client.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.npc.VillagerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;

/**
 * The red Christmas sweater on adult unemployed villagers: the villager model drawn again with the
 * sweater texture (jacket down to the waist and arms; everything else clear), the way vanilla's
 * {@code VillagerProfessionLayer} draws biome and profession clothes, in the profession clothes'
 * submit order ({@link ChristmasSweaters#VILLAGER_ORDER}), which an unemployed villager leaves
 * free. Villagers with a profession (nitwits too) wear theirs in place of the profession clothes
 * instead ({@code VillagerProfessionLayerMixin}). One model submit per adult unemployed villager
 * per frame while the look is on.
 */
final class VillagerSweaterLayer extends RenderLayer<VillagerRenderState, VillagerModel> {
  VillagerSweaterLayer(RenderLayerParent<VillagerRenderState, VillagerModel> renderer) {
    super(renderer);
  }

  @Override
  public void submit(
      PoseStack poseStack,
      SubmitNodeCollector submitNodeCollector,
      int lightCoords,
      VillagerRenderState state,
      float yRot,
      float xRot) {
    if (!ChristmasSweaters.dressesVillager(state) || !ChristmasSweaters.isUnemployed(state)) {
      return;
    }
    coloredCutoutModelCopyLayerRender(
        getParentModel(),
        ChristmasSweaters.VILLAGER,
        poseStack,
        submitNodeCollector,
        lightCoords,
        state,
        ScarfLayers.UNTINTED,
        ChristmasSweaters.VILLAGER_ORDER);
  }
}
