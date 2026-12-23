package com.einsteinmods.festiveseasons.client.entity;

import com.einsteinmods.festiveseasons.FestiveSeasons;
import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import com.einsteinmods.festiveseasons.core.MobCostumes;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Set;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;

/**
 * Halloween on monsters ({@link MobCostumes}): some wear a carved pumpkin over the head, and some
 * zombies and skeletons a joke knife through it. Every iron golem wears the pumpkin. The pumpkin is
 * a block-sized box shrunk to 10/16 like {@code CustomHeadLayer} does with a worn pumpkin, so its
 * pixels are vanilla's. Both are placed in the space of the model's own {@code head} part, moved
 * and stretched to each head by {@link Fit}, so they follow every nod. Babies and mobs already
 * wearing something are skipped.
 *
 * <p>Cost: {@link #pick} per visible living entity per frame (see the mixin); one model submit per
 * dressed mob per frame. No allocation.
 */
public final class MobCostumeLayer<
        S extends LivingEntityRenderState, M extends EntityModel<? super S>>
    extends RenderLayer<S, M> {
  private static final int TEXTURE_WIDTH = 64;
  private static final int TEXTURE_HEIGHT = 32;
  private static final float PIXEL = 1.0F / 16.0F;
  private static final float PUMPKIN_SCALE = 10.0F / 16.0F;

  /** Height of the middle of a humanoid's head over its neck. */
  private static final float HEAD_MIDDLE = 4.0F * PIXEL;

  /** The knife goes through the head slightly askew. */
  private static final float KNIFE_TILT = 0.17F;

  private static final Model.Simple PUMPKIN =
      new Model.Simple(pumpkinShape().bakeRoot(), RenderTypes::entityCutout);
  private static final Model.Simple KNIFE =
      new Model.Simple(knifeShape().bakeRoot(), RenderTypes::entityCutout);
  private static final RenderType PUMPKIN_TYPE = texture("pumpkin");
  private static final RenderType KNIFE_TYPE = texture("knife");

  /**
   * Mobs that dress up, all with one plain {@code head} part. Not the bogged (mushrooms grow out of
   * its head), nor villagers (they have costumes of their own), nor farm animals.
   */
  private static final Set<EntityType<?>> DRESSED =
      Set.of(
          EntityTypes.ZOMBIE,
          EntityTypes.HUSK,
          EntityTypes.DROWNED,
          EntityTypes.SKELETON,
          EntityTypes.STRAY,
          EntityTypes.WITHER_SKELETON,
          EntityTypes.PIGLIN,
          EntityTypes.PIGLIN_BRUTE,
          EntityTypes.ZOMBIFIED_PIGLIN,
          EntityTypes.ENDERMAN,
          EntityTypes.CREEPER);

  /** The only ones that also wear the knife: all with a humanoid's 8 pixels wide head. */
  private static final Set<EntityType<?>> KNIFED =
      Set.of(
          EntityTypes.ZOMBIE,
          EntityTypes.HUSK,
          EntityTypes.DROWNED,
          EntityTypes.SKELETON,
          EntityTypes.STRAY,
          EntityTypes.WITHER_SKELETON);

  /**
   * How a head differs from a humanoid's 8x8x8 one sitting on its neck: where the costume moves to
   * (pixels) and the size of the pumpkin. No pumpkin face may land in a plane of the head.
   *
   * @param y down from a humanoid's head
   * @param z towards the back (negative: the golem's head reaches forward of its neck)
   * @param pumpkin size of the pumpkin
   */
  enum Fit {
    HUMANOID(0.0F, 0.0F, 1.0F),
    PIGLIN(0.0F, 0.0F, 1.2F),
    /** Head 8x10x8 plus the nose, 2 pixels further out ({@code IronGolemModel}). */
    GOLEM(-3.4F, -1.5F, 1.24F);

    private final float y;
    private final float z;
    private final float pumpkin;

    Fit(float y, float z, float pumpkin) {
      this.y = y * PIXEL;
      this.z = z * PIXEL;
      this.pumpkin = pumpkin;
    }
  }

  private final Fit fit;

  MobCostumeLayer(RenderLayerParent<S, M> renderer, Fit fit) {
    super(renderer);
    this.fit = fit;
  }

  private static RenderType texture(String name) {
    Identifier id = FestiveSeasons.id("textures/entity/mob_costume/" + name + ".png");
    return RenderTypes.entityCutout(id);
  }

  private static LayerDefinition pumpkinShape() {
    MeshDefinition mesh = new MeshDefinition();
    mesh.getRoot()
        .addOrReplaceChild(
            "pumpkin",
            CubeListBuilder.create().texOffs(0, 0).addBox(-8.0F, -8.0F, -8.0F, 16.0F, 16.0F, 16.0F),
            PartPose.ZERO);
    return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
  }

  /**
   * Drawn with the middle of the head at the origin, as the pumpkin. Blade and handle start one
   * pixel inside the head, so the tilt leaves no gap.
   */
  private static LayerDefinition knifeShape() {
    MeshDefinition mesh = new MeshDefinition();
    mesh.getRoot()
        .addOrReplaceChild(
            "knife",
            CubeListBuilder.create()
                .texOffs(0, 0)
                .addBox(-10.0F, -1.5F, -0.5F, 7.0F, 3.0F, 1.0F)
                .texOffs(16, 0)
                .addBox(3.0F, -1.5F, -0.5F, 3.0F, 3.0F, 1.0F)
                .texOffs(24, 0)
                .addBox(6.0F, -2.0F, -1.0F, 1.0F, 4.0F, 2.0F)
                .texOffs(32, 0)
                .addBox(7.0F, -1.0F, -1.0F, 5.0F, 2.0F, 2.0F),
            PartPose.offsetAndRotation(0.0F, -2.0F, 0.0F, 0.0F, 0.0F, KNIFE_TILT));
    return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
  }

  /** Remembers in {@code state} the costume of {@code entity}. Allocation-free. */
  public static void pick(LivingEntity entity, LivingEntityRenderState state) {
    if (state instanceof MobCostumeState carrier) {
      carrier.festiveseasons$setMobCostume(
          FestiveSeasonsState.look().halloween().mobCostumes()
              ? costumeOf(entity)
              : MobCostumes.NONE);
    }
  }

  private static MobCostumes costumeOf(LivingEntity entity) {
    EntityType<?> type = entity.getType();
    if (type == EntityTypes.IRON_GOLEM) {
      return MobCostumes.PUMPKIN;
    }
    return DRESSED.contains(type)
        ? MobCostumes.of(entity.getUUID().hashCode(), KNIFED.contains(type))
        : MobCostumes.NONE;
  }

  /**
   * The costume drawn on {@code state}: the one picked for the mob if it is an adult, visible and
   * has nothing on its head. Allocation-free.
   */
  public static MobCostumes wornBy(LivingEntityRenderState state) {
    if (!(state instanceof MobCostumeState carrier)) {
      return MobCostumes.NONE;
    }
    MobCostumes costume = carrier.festiveseasons$mobCostume();
    if (costume == MobCostumes.NONE
        || state.isBaby
        || state.isInvisible
        || !state.headItem.isEmpty()
        || state.wornHeadType != null
        || (state instanceof HumanoidRenderState humanoid && !humanoid.headEquipment.isEmpty())) {
      return MobCostumes.NONE;
    }
    return costume;
  }

  @Override
  public void submit(
      PoseStack poseStack,
      SubmitNodeCollector submitNodeCollector,
      int lightCoords,
      S state,
      float yRot,
      float xRot) {
    MobCostumes costume = wornBy(state);
    if (costume == MobCostumes.NONE) {
      return;
    }
    boolean pumpkin = costume == MobCostumes.PUMPKIN;
    M parent = getParentModel();
    poseStack.pushPose();
    parent.root().translateAndRotate(poseStack);
    parent.root().getChild("head").translateAndRotate(poseStack);
    poseStack.translate(0.0F, fit.y - HEAD_MIDDLE, fit.z);
    if (pumpkin) {
      float scale = PUMPKIN_SCALE * fit.pumpkin;
      poseStack.scale(scale, scale, scale);
    }
    submitNodeCollector
        .order(ScarfLayers.ORDER)
        .submitModel(
            pumpkin ? PUMPKIN : KNIFE,
            Unit.INSTANCE,
            poseStack,
            pumpkin ? PUMPKIN_TYPE : KNIFE_TYPE,
            lightCoords,
            LivingEntityRenderer.getOverlayCoords(state, 0.0F),
            ScarfLayers.UNTINTED,
            null,
            state.outlineColor);
    poseStack.popPose();
  }
}
