package com.einsteinmods.festiveseasons.client.entity;

import com.einsteinmods.festiveseasons.FestiveSeasons;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.animal.llama.LlamaModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LlamaRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Unit;

/**
 * Antlers and a gold bell on the wandering trader's llamas while they are reindeer, plus a glowing
 * red nose on one of them. Placed in the llama head's pose ({@code LlamaModel} head: snout x -2..2,
 * y -14..-10, z -10..-1; neck x -4..4, y -16..2, z -6..0; ears y -19..-16, z -4..-2), so they
 * follow every nod.
 *
 * <p>No face lies in a vanilla plane or in another box's plane: the antlers rise behind the ears (z
 * -1.2..-0.2) from inside the neck top, and the beam, the side tines and their tips are 1, 0.8 and
 * 0.6 thick, so where they overlap no two faces coincide. The bell hangs 0.1 in front of the decor
 * shell (neck front at z -6.5); the nose pokes 1 out of the snout's front. One model submit per
 * adult trader llama per frame, plus one for the nose of one llama, only while the look is on.
 */
final class ReindeerLayer extends RenderLayer<LlamaRenderState, LlamaModel> {
  private static final Identifier TEXTURE =
      FestiveSeasons.id("textures/entity/santa/reindeer_antlers.png");
  private static final int TEXTURE_SIZE = 32;
  private static final String HEAD = "head";

  /** Beam, side tines and their tips: different thicknesses so overlaps never share a plane. */
  private static final float BEAM = 1.0F;

  private static final float TINE = 0.8F;
  private static final float TIP = 0.6F;

  /** Centre of every antler box along z, behind the ears. */
  private static final float ANTLER_Z = -0.7F;

  private static final Model.Simple ANTLERS =
      new Model.Simple(createAntlers().bakeRoot(), RenderTypes::entityCutout);
  private static final Model.Simple NOSE =
      new Model.Simple(createNose().bakeRoot(), RenderTypes::entityCutout);

  private final RenderType renderType = RenderTypes.entityCutout(TEXTURE);

  ReindeerLayer(RenderLayerParent<LlamaRenderState, LlamaModel> renderer) {
    super(renderer);
  }

  private static LayerDefinition createAntlers() {
    MeshDefinition mesh = new MeshDefinition();
    PartDefinition root = mesh.getRoot();
    CubeListBuilder antlers = CubeListBuilder.create().texOffs(0, 0);
    for (float side : new float[] {-1.0F, 1.0F}) {
      addAntler(antlers, side, 0.0F, 0.0F, 0.0F, ANTLER_Z);
    }
    root.addOrReplaceChild("antlers", antlers, PartPose.ZERO);
    // Gold bell on the collar, 0.1 in front of the decor shell's neck front (z -6.5).
    root.addOrReplaceChild(
        "bell",
        CubeListBuilder.create().texOffs(0, 16).addBox(-1.0F, -4.0F, -8.6F, 2.0F, 2.0F, 2.0F),
        PartPose.ZERO);
    return LayerDefinition.create(mesh, TEXTURE_SIZE, TEXTURE_SIZE);
  }

  /**
   * One antler on the given side (-1 right, +1 left), drawn for the llama head: the beam rises from
   * y -15.5 (inside the neck top) to -24 at 2.2..3.2 from the middle, with two tines and a bent
   * top. Other heads reuse the same shape: {@code middleX} is the head's middle, {@code inward}
   * pulls every box towards it, {@code drop} lowers the whole antler and {@code z} is its centre
   * (all in model pixels).
   */
  static void addAntler(
      CubeListBuilder builder, float side, float middleX, float inward, float drop, float z) {
    // Main beam, rising from inside the head top past the ears.
    box(
        builder,
        side,
        middleX,
        2.2F - inward,
        3.2F - inward,
        -24.0F + drop,
        -15.5F + drop,
        BEAM,
        z);
    // Lower tine reaching out sideways, then its tip turning up.
    box(
        builder,
        side,
        middleX,
        2.6F - inward,
        6.2F - inward,
        -20.4F + drop,
        -19.6F + drop,
        TINE,
        z);
    box(builder, side, middleX, 5.2F - inward, 6.0F - inward, -22.6F + drop, -20.0F + drop, TIP, z);
    // Upper tine, shorter, and its tip.
    box(
        builder,
        side,
        middleX,
        2.6F - inward,
        5.0F - inward,
        -23.6F + drop,
        -22.8F + drop,
        TINE,
        z);
    box(builder, side, middleX, 4.3F - inward, 4.9F - inward, -25.6F + drop, -23.2F + drop, TIP, z);
    // Top of the beam bending outwards.
    box(
        builder,
        side,
        middleX,
        2.8F - inward,
        4.0F - inward,
        -25.0F + drop,
        -24.2F + drop,
        TINE,
        z);
  }

  /**
   * One antler box spanning {@code inner..outer} away from {@code middleX} on the given side,
   * {@code top..bottom} in y and {@code thickness} in z around {@code z}.
   */
  private static void box(
      CubeListBuilder builder,
      float side,
      float middleX,
      float inner,
      float outer,
      float top,
      float bottom,
      float thickness,
      float z) {
    float minX = middleX + (side < 0 ? -outer : inner);
    builder.addBox(minX, top, z - thickness / 2, outer - inner, bottom - top, thickness);
  }

  private static LayerDefinition createNose() {
    MeshDefinition mesh = new MeshDefinition();
    // Snout front at z -10, top at y -14: the nose sits on its upper front edge, 1 out.
    mesh.getRoot()
        .addOrReplaceChild(
            "nose",
            CubeListBuilder.create()
                .texOffs(16, 16)
                .addBox(-1.0F, -14.3F, -11.0F, 2.0F, 2.0F, 2.0F),
            PartPose.ZERO);
    return LayerDefinition.create(mesh, TEXTURE_SIZE, TEXTURE_SIZE);
  }

  @Override
  public void submit(
      PoseStack poseStack,
      SubmitNodeCollector submitNodeCollector,
      int lightCoords,
      LlamaRenderState state,
      float yRot,
      float xRot) {
    if (state.isInvisible || !SantaTrader.isReindeer(state)) {
      return;
    }
    poseStack.pushPose();
    LlamaModel parent = getParentModel();
    parent.root().translateAndRotate(poseStack);
    parent.root().getChild(HEAD).translateAndRotate(poseStack);
    int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
    OrderedSubmitNodeCollector collector = submitNodeCollector.order(ScarfLayers.ORDER);
    collector.submitModel(
        ANTLERS,
        Unit.INSTANCE,
        poseStack,
        renderType,
        lightCoords,
        overlay,
        ScarfLayers.UNTINTED,
        null,
        state.outlineColor);
    if (state instanceof ReindeerRenderState reindeer && reindeer.festiveseasons$hasRedNose()) {
      // Full brightness: the nose glows at night.
      collector.submitModel(
          NOSE,
          Unit.INSTANCE,
          poseStack,
          renderType,
          LightCoordsUtil.FULL_BRIGHT,
          overlay,
          ScarfLayers.UNTINTED,
          null,
          state.outlineColor);
    }
    poseStack.popPose();
  }
}
