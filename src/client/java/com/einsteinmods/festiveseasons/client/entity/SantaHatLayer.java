package com.einsteinmods.festiveseasons.client.entity;

import com.einsteinmods.festiveseasons.FestiveSeasons;
import com.einsteinmods.festiveseasons.client.FestiveLook;
import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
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

/**
 * A Santa hat on adult villagers, zombie villagers and wandering traders and, with "Santa hats on
 * monsters", on adult zombies, husks, drowned, skeletons, strays, wither skeletons, piglins, piglin
 * brutes and zombified piglins: red velvet with a white fur brim, a tip bent backwards and a
 * pompom. Placed like {@code CustomHeadLayer} places head items (model root, then the head's own
 * pose), so it follows every nod and shake.
 *
 * <p>The vanilla head is 8x10x8 and its hat layer (profession and biome hats, the trader's hood) is
 * inflated by 0.5-0.51; the cap here is inflated by 0.6, so no face of the Santa hat lies in a
 * vanilla plane. Humanoid heads ({@code HumanoidModel}: 8 tall, top at y -8, headwear shell 0.5)
 * are 2 shorter than villager heads, so the hat is lowered by {@link #HUMANOID_HEAD_DROP} there;
 * the wider headwear shells of the drowned and stray outer layers are hidden under the hat ({@code
 * HumanoidModelMixin}). Piglin heads are 10 wide instead of 8, so their hat is widened by {@link
 * #PIGLIN_WIDTH} (their headwear shell is empty). Three boxes: cap, tip and pompom. Babies (other
 * head sizes) and heads already wearing something are skipped. One model submit per visible adult
 * per frame while the look is on. Under the hat, vanilla's own villager hat is hidden ({@code
 * VillagerModelMixin}, {@code HumanoidModelMixin}), so a farmer's straw hat never pokes through.
 */
public final class SantaHatLayer<
        S extends LivingEntityRenderState, M extends EntityModel<? super S> & HeadedModel>
    extends RenderLayer<S, M> {
  private static final Identifier TEXTURE = FestiveSeasons.id("textures/entity/santa_hat.png");
  private static final int TEXTURE_SIZE = 64;

  /**
   * Tip hinge height. Leaning by {@link #TIP_LEAN} lifts the tip's front bottom edge 1.29 px above
   * the hinge, so the hinge sits 1.6 px under the cap top (-11.6): that edge stays 0.3 px inside
   * the cap instead of floating 0.7 px above it.
   */
  private static final float TIP_PIVOT_Y = -10.0F;

  private static final float TIP_PIVOT_Z = 1.0F;

  /** Radians the tip flops backwards (negative X rotation tips the top towards +Z). */
  private static final float TIP_LEAN = -0.7F;

  /** Blocks between a villager's head top (y -10) and a humanoid's (y -8). */
  private static final float HUMANOID_HEAD_DROP = 2.0F / 16.0F;

  /** Piglin head width over a humanoid's (10 / 8). */
  private static final float PIGLIN_WIDTH = 10.0F / 8.0F;

  /** One per game: the hat never moves relative to the head, so its pose is static. */
  private static final Model.Simple HAT =
      new Model.Simple(createLayer().bakeRoot(), RenderTypes::entityCutout);

  private static final RenderType RENDER_TYPE = RenderTypes.entityCutout(TEXTURE);
  private final float headDrop;
  private final float widthScale;

  private SantaHatLayer(RenderLayerParent<S, M> renderer, float headDrop, float widthScale) {
    super(renderer);
    this.headDrop = headDrop;
    this.widthScale = widthScale;
  }

  /** For villager-shaped heads (villagers, zombie villagers, wandering traders). */
  static <S extends LivingEntityRenderState, M extends EntityModel<? super S> & HeadedModel>
      SantaHatLayer<S, M> onVillagerHead(RenderLayerParent<S, M> renderer) {
    return new SantaHatLayer<>(renderer, 0.0F, 1.0F);
  }

  /** For {@code HumanoidModel} heads (zombies, skeletons and their variants). */
  static <S extends LivingEntityRenderState, M extends EntityModel<? super S> & HeadedModel>
      SantaHatLayer<S, M> onHumanoidHead(RenderLayerParent<S, M> renderer) {
    return new SantaHatLayer<>(renderer, HUMANOID_HEAD_DROP, 1.0F);
  }

  /** For piglin heads (piglins, brutes, zombified piglins): humanoid height, 10 wide. */
  static <S extends LivingEntityRenderState, M extends EntityModel<? super S> & HeadedModel>
      SantaHatLayer<S, M> onPiglinHead(RenderLayerParent<S, M> renderer) {
    return new SantaHatLayer<>(renderer, HUMANOID_HEAD_DROP, PIGLIN_WIDTH);
  }

  private static LayerDefinition createLayer() {
    MeshDefinition mesh = new MeshDefinition();
    PartDefinition hat =
        mesh.getRoot()
            .addOrReplaceChild(
                "hat",
                CubeListBuilder.create()
                    // Cap pulled down over the head like vanilla's hats: +-4.6, y -11.6..-6.4 (head
                    // top at -10, vanilla hat shell +-4.51); the white fur band, painted on its
                    // rim, sits on the forehead.
                    .texOffs(0, 0)
                    .addBox(-4.0F, -11.0F, -4.0F, 8.0F, 4.0F, 8.0F, new CubeDeformation(0.6F)),
                PartPose.ZERO);
    // The tip flops back over the head, the pompom at its end.
    hat.addOrReplaceChild(
        "tip",
        CubeListBuilder.create()
            .texOffs(0, 16)
            .addBox(-2.0F, -4.0F, -2.0F, 4.0F, 4.0F, 4.0F)
            .texOffs(32, 0)
            .addBox(-1.5F, -6.5F, -1.5F, 3.0F, 3.0F, 3.0F),
        PartPose.offsetAndRotation(0.0F, TIP_PIVOT_Y, TIP_PIVOT_Z, TIP_LEAN, 0.0F, 0.0F));
    return LayerDefinition.create(mesh, TEXTURE_SIZE, TEXTURE_SIZE);
  }

  /**
   * True when this layer draws the hat on {@code state}: its setting on ("Santa hats" for villagers
   * and zombie villagers, also the Santa costume for the wandering trader, "Santa hats on monsters"
   * for the monsters listed in {@link #isHattedMonster}), an adult, visible, with nothing on its
   * head. Any other entity type never wears one. Allocation-free.
   */
  public static boolean isWornBy(LivingEntityRenderState state) {
    FestiveLook look = FestiveSeasonsState.look();
    EntityType<?> type = state.entityType;
    boolean wanted;
    if (type == EntityTypes.VILLAGER || type == EntityTypes.ZOMBIE_VILLAGER) {
      wanted = look.santaHats();
    } else if (type == EntityTypes.WANDERING_TRADER) {
      wanted = look.santaHats() || look.santaTrader();
    } else {
      wanted = look.monsterHats() && isHattedMonster(type);
    }
    return wanted
        && !state.isBaby
        && !state.isInvisible
        && state.headItem.isEmpty()
        && state.wornHeadType == null
        && !(state instanceof HumanoidRenderState humanoid && !humanoid.headEquipment.isEmpty());
  }

  /** Monsters with a plain {@code HumanoidModel} head that get the hat. */
  static boolean isHattedMonster(EntityType<?> type) {
    return type == EntityTypes.ZOMBIE
        || type == EntityTypes.HUSK
        || type == EntityTypes.DROWNED
        || type == EntityTypes.SKELETON
        || type == EntityTypes.STRAY
        || type == EntityTypes.WITHER_SKELETON
        || isPiglin(type);
  }

  /** Monsters with a piglin head (10 wide), drawn with {@link #onPiglinHead}. */
  static boolean isPiglin(EntityType<?> type) {
    return type == EntityTypes.PIGLIN
        || type == EntityTypes.PIGLIN_BRUTE
        || type == EntityTypes.ZOMBIFIED_PIGLIN;
  }

  @Override
  public void submit(
      PoseStack poseStack,
      SubmitNodeCollector submitNodeCollector,
      int lightCoords,
      S state,
      float yRot,
      float xRot) {
    if (!isWornBy(state)) {
      return;
    }
    poseStack.pushPose();
    M parent = getParentModel();
    parent.root().translateAndRotate(poseStack);
    parent.translateToHead(poseStack);
    if (headDrop != 0.0F) {
      poseStack.translate(0.0F, headDrop, 0.0F);
    }
    if (widthScale != 1.0F) {
      poseStack.scale(widthScale, 1.0F, 1.0F);
    }
    submitHat(poseStack, submitNodeCollector, lightCoords, state);
    poseStack.popPose();
  }

  /** Draws the hat at the current pose (a villager head's frame: head top at y -10/16). */
  static void submitHat(
      PoseStack poseStack,
      SubmitNodeCollector submitNodeCollector,
      int lightCoords,
      LivingEntityRenderState state) {
    submitNodeCollector
        .order(ScarfLayers.ORDER)
        .submitModel(
            HAT,
            Unit.INSTANCE,
            poseStack,
            RENDER_TYPE,
            lightCoords,
            LivingEntityRenderer.getOverlayCoords(state, 0.0F),
            ScarfLayers.UNTINTED,
            null,
            state.outlineColor);
  }
}
