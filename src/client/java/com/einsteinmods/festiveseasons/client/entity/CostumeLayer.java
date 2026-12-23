package com.einsteinmods.festiveseasons.client.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.npc.VillagerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import net.minecraft.util.Unit;

/**
 * The pieces with volume of a villager's Halloween costume ({@link Costume}): hats, masks, ears and
 * horns placed like {@code CustomHeadLayer} places head items (model root, then the head's pose, so
 * they follow every nod), and capes, wings and tails in model root space. Cost: nothing unless the
 * villager wears a costume ({@link HalloweenCostumes#costumeOf}, an identity map lookup); then one
 * or two model submits per visible villager per frame (head, body), no allocation.
 */
final class CostumeLayer extends RenderLayer<VillagerRenderState, VillagerModel> {
  CostumeLayer(RenderLayerParent<VillagerRenderState, VillagerModel> renderer) {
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
    Costume costume = HalloweenCostumes.costumeOf(state);
    if (costume == null || state.isInvisible) {
      return;
    }
    VillagerModel parent = getParentModel();
    Model.Simple body = CostumeModels.body(costume);
    if (body != null) {
      poseStack.pushPose();
      parent.root().translateAndRotate(poseStack);
      draw(body, costume, poseStack, submitNodeCollector, lightCoords, state);
      poseStack.popPose();
    }
    Model.Simple head = CostumeModels.head(costume);
    if (head != null) {
      poseStack.pushPose();
      parent.root().translateAndRotate(poseStack);
      parent.translateToHead(poseStack);
      draw(head, costume, poseStack, submitNodeCollector, lightCoords, state);
      poseStack.popPose();
    }
  }

  private static void draw(
      Model.Simple model,
      Costume costume,
      PoseStack poseStack,
      SubmitNodeCollector submitNodeCollector,
      int lightCoords,
      VillagerRenderState state) {
    submitNodeCollector
        .order(ScarfLayers.ORDER)
        .submitModel(
            model,
            Unit.INSTANCE,
            poseStack,
            costume.pieces(),
            lightCoords,
            LivingEntityRenderer.getOverlayCoords(state, 0.0F),
            ScarfLayers.UNTINTED,
            null,
            state.outlineColor);
  }
}
