package com.einsteinmods.festiveseasons.client.entity;

import com.einsteinmods.festiveseasons.FestiveSeasons;
import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.Predicate;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.animal.feline.AbstractFelineModel;
import net.minecraft.client.model.animal.llama.LlamaModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.npc.VillagerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.CatRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.LlamaRenderState;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Unit;

/**
 * Halloween's rigid pieces on single model parts. On tamed adult cats: bat wings. On the {@link
 * ReaperTrader}: his scythe and the little skull his llamas wear. Each hangs from the model part it
 * sits on, so it follows the animal when it walks or sits. One model submit per piece per dressed
 * animal per frame, no allocation. The box UVs go with {@code cat_wings()} and {@code
 * reaper_pieces()} in {@code tools/make_textures.py}.
 */
final class CostumePieceLayer<S extends LivingEntityRenderState, M extends EntityModel<? super S>>
    extends RenderLayer<S, M> {
  private static final Identifier CAT_WINGS =
      FestiveSeasons.id("textures/entity/mob_costume/cat_wings.png");

  private static final Identifier REAPER_PIECES =
      FestiveSeasons.id("textures/entity/reaper/pieces.png");

  private static final float SCYTHE_SLANT = 0.42F;

  /** How far each wing rises from the back. */
  private static final float WING_RISE = 0.65F;

  /** From the middle of the back to each wing's root. */
  private static final float SPINE_GAP = 0.8F;

  private final Model.Simple costume;
  private final RenderType type;
  private final String[] partPath;
  private final Predicate<S> worn;

  private CostumePieceLayer(
      RenderLayerParent<S, M> renderer,
      LayerDefinition shape,
      Identifier texture,
      Predicate<S> worn,
      String... partPath) {
    super(renderer);
    this.costume = new Model.Simple(shape.bakeRoot(), RenderTypes::entityCutout);
    this.type = RenderTypes.entityCutout(texture);
    this.partPath = partPath;
    this.worn = worn;
  }

  /** Behind the shoulders, on the top of the back (z -2). */
  static CostumePieceLayer<CatRenderState, AbstractFelineModel<CatRenderState>> batWings(
      RenderLayerParent<CatRenderState, AbstractFelineModel<CatRenderState>> cat) {
    return new CostumePieceLayer<>(
        cat, catWings(), CAT_WINGS, state -> state.collarColor != null && dressesPets(), "body");
  }

  /** A scythe slung across the reaper's back, its blade over his shoulder. */
  static CostumePieceLayer<VillagerRenderState, VillagerModel> scythe(
      RenderLayerParent<VillagerRenderState, VillagerModel> trader) {
    MeshDefinition mesh = new MeshDefinition();
    mesh.getRoot()
        .addOrReplaceChild(
            "scythe",
            CubeListBuilder.create()
                .texOffs(0, 0)
                .addBox(-0.5F, -20.0F, -0.5F, 1.0F, 38.0F, 1.0F)
                .texOffs(8, 0)
                .addBox(-0.5F, -20.0F, 0.0F, 15.0F, 8.0F, 0.0F),
            PartPose.offsetAndRotation(0.0F, 4.0F, 5.4F, 0.0F, 0.0F, SCYTHE_SLANT));
    return new CostumePieceLayer<>(
        trader, LayerDefinition.create(mesh, 64, 64), REAPER_PIECES, ReaperTrader::isReaper);
  }

  /** A little skull on the llama's collar, 0.1 in front of the decor shell (neck at z -6.5). */
  static CostumePieceLayer<LlamaRenderState, LlamaModel> skull(
      RenderLayerParent<LlamaRenderState, LlamaModel> llama) {
    MeshDefinition mesh = new MeshDefinition();
    mesh.getRoot()
        .addOrReplaceChild(
            "skull",
            CubeListBuilder.create().texOffs(8, 16).addBox(-1.5F, -4.0F, -8.6F, 3.0F, 3.0F, 2.0F),
            PartPose.ZERO);
    return new CostumePieceLayer<>(
        llama,
        LayerDefinition.create(mesh, 64, 64),
        REAPER_PIECES,
        ReaperTrader::isDressed,
        "head");
  }

  private static boolean dressesPets() {
    return FestiveSeasonsState.look().halloween().petCostumes();
  }

  private static LayerDefinition catWings() {
    MeshDefinition mesh = new MeshDefinition();
    PartDefinition root = mesh.getRoot();
    root.addOrReplaceChild(
        "right_wing",
        CubeListBuilder.create().texOffs(0, 0).addBox(-9.0F, 0.0F, 0.0F, 9.0F, 8.0F, 0.0F),
        PartPose.offsetAndRotation(-SPINE_GAP, 5.0F, -2.1F, 0.0F, WING_RISE, 0.0F));
    root.addOrReplaceChild(
        "left_wing",
        CubeListBuilder.create().mirror().texOffs(0, 0).addBox(0.0F, 0.0F, 0.0F, 9.0F, 8.0F, 0.0F),
        PartPose.offsetAndRotation(SPINE_GAP, 5.0F, -2.1F, 0.0F, -WING_RISE, 0.0F));
    return LayerDefinition.create(mesh, 32, 16);
  }

  @Override
  public void submit(
      PoseStack poseStack,
      SubmitNodeCollector submitNodeCollector,
      int lightCoords,
      S state,
      float yRot,
      float xRot) {
    if (state.isBaby || state.isInvisible || !worn.test(state)) {
      return;
    }
    M parent = getParentModel();
    poseStack.pushPose();
    parent.root().translateAndRotate(poseStack);
    ModelPart part = parent.root();
    for (String child : partPath) {
      part = part.getChild(child);
      part.translateAndRotate(poseStack);
    }
    submitNodeCollector
        .order(ScarfLayers.ORDER)
        .submitModel(
            costume,
            Unit.INSTANCE,
            poseStack,
            type,
            lightCoords,
            LivingEntityRenderer.getOverlayCoords(state, 0.0F),
            ScarfLayers.UNTINTED,
            null,
            state.outlineColor);
    poseStack.popPose();
  }
}
