package com.einsteinmods.festiveseasons.client.entity;

import com.einsteinmods.festiveseasons.FestiveSeasons;
import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.animal.goat.GoatModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.GoatRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Unit;

/**
 * "Reindeer goats": adult goats wear reindeer antlers in place of their horns, a glowing red nose,
 * a red collar and a gold bell. Built on {@code GoatModel#createBodyLayer}: the head part (pivot 1,
 * 14, 0; its middle at x -0.5) holds the horns (x -2.99..-0.99 and -0.01..1.99, y -16..-9, z
 * -10..-8) and the face box {@code nose} (x -3..2, y -4..3, z -8..2, turned 0.9599 rad about x from
 * 0, -8, -8); the front of the body is the box x -5..6, y 6..20, z -8..3.
 *
 * <p>Each antler is drawn only while the goat has that horn ({@code GoatRenderState#hasLeftHorn},
 * {@code hasRightHorn}), so a goat that lost a horn still shows it; the horns themselves are hidden
 * in {@code GoatModelMixin}. Antlers and nose follow the head; the collar rings the front of the
 * body (the goat has no neck: its head sinks into the chest box) and the bell hangs from it, 0.95
 * in front of the chest. The nose is a 3x3x3 red cube over the snout tip: the face box is tilted so
 * its local top (y -4) is the face seen head-on and its local front (z -8) the snout's end, and the
 * cube pokes 1 out of both, hiding vanilla's dark mouth pixels. The collar is inflated 0.4 round
 * the body box, so no face lies in a vanilla plane. Up to five model submits per adult goat per
 * frame while the look is on. Babies (other model, other UVs) stay vanilla.
 */
public final class GoatReindeerLayer extends RenderLayer<GoatRenderState, GoatModel> {
  private static final Identifier TEXTURE =
      FestiveSeasons.id("textures/entity/santa/goat_reindeer.png");
  private static final int TEXTURE_WIDTH = 64;
  private static final int TEXTURE_HEIGHT = 32;
  private static final String HEAD = "head";

  /** The goat head's middle along x, between its horns. */
  private static final float HEAD_MIDDLE_X = -0.5F;

  /** Antlers sit where the horns are: 1.2 closer to the middle than the llama's, 6.5 lower. */
  private static final float ANTLER_INWARD = 1.2F;

  private static final float ANTLER_DROP = 6.5F;
  private static final float HORN_Z = -9.0F;

  /** Where the antler plane is painted: GOAT_ANTLER_UV in make_textures.py (collar at 16,0). */
  private static final int ANTLER_U = 32;

  private static final int ANTLER_V = 16;

  /** The face box's pose inside the head, copied from {@code GoatModel#createBodyLayer}. */
  private static final PartPose FACE_POSE =
      PartPose.offsetAndRotation(0.0F, -8.0F, -8.0F, 0.9599F, 0.0F, 0.0F);

  private static final Model.Simple LEFT_ANTLER = antler(1.0F);
  private static final Model.Simple RIGHT_ANTLER = antler(-1.0F);
  private static final Model.Simple NOSE =
      new Model.Simple(createNose().bakeRoot(), RenderTypes::entityCutout);
  private static final Model.Simple COLLAR =
      new Model.Simple(createCollar().bakeRoot(), RenderTypes::entityCutout);
  private static final Model.Simple BELL =
      new Model.Simple(createBell().bakeRoot(), RenderTypes::entityCutout);

  private final RenderType renderType = RenderTypes.entityCutout(TEXTURE);

  GoatReindeerLayer(RenderLayerParent<GoatRenderState, GoatModel> renderer) {
    super(renderer);
  }

  /** True when {@code state} is drawn as a reindeer: the look on, an adult, visible. */
  public static boolean isReindeer(GoatRenderState state) {
    return !state.isBaby && !state.isInvisible && FestiveSeasonsState.look().reindeerGoats();
  }

  private static Model.Simple antler(float side) {
    MeshDefinition mesh = new MeshDefinition();
    ReindeerLayer.addAntler(
        mesh.getRoot(),
        "antler",
        side,
        HEAD_MIDDLE_X,
        ANTLER_INWARD,
        ANTLER_DROP,
        HORN_Z,
        ANTLER_U,
        ANTLER_V);
    return new Model.Simple(
        LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT).bakeRoot(),
        RenderTypes::entityCutout);
  }

  private static LayerDefinition createNose() {
    MeshDefinition mesh = new MeshDefinition();
    // Face box space: centred across the face (x -3..2), over the edge where its head-on side (y
    // -4) meets the snout's end (z -8), 1 out of each and 2 into the box.
    mesh.getRoot()
        .addOrReplaceChild(
            "nose",
            CubeListBuilder.create().texOffs(16, 16).addBox(-2.0F, -5.0F, -9.0F, 3.0F, 3.0F, 3.0F),
            FACE_POSE);
    return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
  }

  private static LayerDefinition createCollar() {
    MeshDefinition mesh = new MeshDefinition();
    // Model root space: a ring round the front of the body (x -5..6, z -8..3) just under the jaw
    // (the face reaches down to y 14.3), inflated 0.4.
    mesh.getRoot()
        .addOrReplaceChild(
            "collar",
            CubeListBuilder.create()
                .texOffs(16, 0)
                .addBox(-5.0F, 13.0F, -8.0F, 11.0F, 2.0F, 11.0F, new CubeDeformation(0.4F)),
            PartPose.ZERO);
    return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
  }

  private static LayerDefinition createBell() {
    MeshDefinition mesh = new MeshDefinition();
    // Model root space: hanging from the collar's front (z -8.4) on the chest, centred on the head
    // (x 0.5); its back is inside the chest (front at z -8).
    mesh.getRoot()
        .addOrReplaceChild(
            "bell",
            CubeListBuilder.create().texOffs(0, 16).addBox(-0.5F, 15.0F, -8.95F, 2.0F, 2.0F, 1.5F),
            PartPose.ZERO);
    return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
  }

  @Override
  public void submit(
      PoseStack poseStack,
      SubmitNodeCollector submitNodeCollector,
      int lightCoords,
      GoatRenderState state,
      float yRot,
      float xRot) {
    if (!isReindeer(state)) {
      return;
    }
    int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
    OrderedSubmitNodeCollector collector = submitNodeCollector.order(ScarfLayers.ORDER);
    poseStack.pushPose();
    GoatModel parent = getParentModel();
    parent.root().translateAndRotate(poseStack);
    submit(collector, COLLAR, poseStack, lightCoords, overlay, state);
    submit(collector, BELL, poseStack, lightCoords, overlay, state);
    parent.root().getChild(HEAD).translateAndRotate(poseStack);
    if (state.hasLeftHorn) {
      submit(collector, LEFT_ANTLER, poseStack, lightCoords, overlay, state);
    }
    if (state.hasRightHorn) {
      submit(collector, RIGHT_ANTLER, poseStack, lightCoords, overlay, state);
    }
    // Full brightness: the nose glows at night.
    submit(collector, NOSE, poseStack, LightCoordsUtil.FULL_BRIGHT, overlay, state);
    poseStack.popPose();
  }

  private void submit(
      OrderedSubmitNodeCollector collector,
      Model.Simple model,
      PoseStack poseStack,
      int lightCoords,
      int overlay,
      GoatRenderState state) {
    collector.submitModel(
        model,
        Unit.INSTANCE,
        poseStack,
        renderType,
        lightCoords,
        overlay,
        ScarfLayers.UNTINTED,
        null,
        state.outlineColor);
  }
}
