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
 * <p>No face lies in a vanilla plane: the flat antlers rise behind the ears from inside the neck
 * top, turned about y. The bell hangs 0.1 in front of the decor shell (neck front at z -6.5); the
 * nose pokes 1 out of the snout's front. One model submit per adult trader llama per frame, plus
 * one for the nose of one llama, only while the look is on.
 */
final class ReindeerLayer extends RenderLayer<LlamaRenderState, LlamaModel> {
  private static final Identifier TEXTURE =
      FestiveSeasons.id("textures/entity/santa/reindeer_antlers.png");
  private static final int TEXTURE_SIZE = 32;
  private static final String HEAD = "head";

  /** Antler plane size in model pixels; must match {@code ANTLER_SHAPE} in make_textures.py. */
  private static final float ANTLER_WIDTH = 12.0F;

  private static final float ANTLER_HEIGHT = 16.0F;

  /** The antler's base: its inner edge from the head's middle, and its bottom (inside the neck). */
  private static final float ANTLER_INNER = 2.2F;

  private static final float ANTLER_BASE_Y = -15.5F;

  /** Each plane turns this far about y, outer end back, so it also shows from the side. */
  private static final float ANTLER_TURN = 0.6F;

  /**
   * Each plane leans this far outwards about z, tip away from the head. Small: the antler's own C
   * shape sweeps outwards and back in (user's reference photos, 2026-12-22).
   */
  private static final float ANTLER_LEAN = 0.1F;

  /** The antler planes' z, behind the ears. */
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
    addAntler(root, "left_antler", 1.0F, 0.0F, 0.0F, 0.0F, ANTLER_Z, 0, 0);
    addAntler(root, "right_antler", -1.0F, 0.0F, 0.0F, 0.0F, ANTLER_Z, 0, 0);
    // Gold bell on the collar, 0.1 in front of the decor shell's neck front (z -6.5).
    root.addOrReplaceChild(
        "bell",
        CubeListBuilder.create().texOffs(0, 16).addBox(-1.0F, -4.0F, -8.6F, 2.0F, 2.0F, 2.0F),
        PartPose.ZERO);
    return LayerDefinition.create(mesh, TEXTURE_SIZE, TEXTURE_SIZE);
  }

  /**
   * One flat antler on the given side (-1 right, +1 left) as a child of {@code parent}: a plane 12
   * wide and 16 tall (a box with no depth, its two faces painted at {@code u, v} by {@code
   * paint_antler()} in make_textures.py), drawn for the llama head with its base inside the neck
   * top 2.2 from the middle, turned {@link #ANTLER_TURN} about y and leaning {@link #ANTLER_LEAN}
   * outwards. Flat like vanilla's own flat parts (user, 2026-12-21: more Minecraft-like than the
   * old boxes). Other heads reuse it: {@code middleX} is the head's middle, {@code inward} pulls
   * the base towards it, {@code drop} lowers it and {@code z} is the plane's z (all in model
   * pixels). The right antler mirrors the texture.
   */
  static void addAntler(
      PartDefinition parent,
      String name,
      float side,
      float middleX,
      float inward,
      float drop,
      float z,
      int u,
      int v) {
    CubeListBuilder plane = CubeListBuilder.create().texOffs(u, v).mirror(side < 0);
    plane.addBox(
        side < 0 ? -ANTLER_WIDTH : 0.0F, -ANTLER_HEIGHT, 0.0F, ANTLER_WIDTH, ANTLER_HEIGHT, 0.0F);
    parent.addOrReplaceChild(
        name,
        plane,
        PartPose.offsetAndRotation(
            middleX + side * (ANTLER_INNER - inward),
            ANTLER_BASE_Y + drop,
            z,
            0.0F,
            side * ANTLER_TURN,
            side * ANTLER_LEAN));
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
