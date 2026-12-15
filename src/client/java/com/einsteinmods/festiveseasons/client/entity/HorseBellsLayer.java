package com.einsteinmods.festiveseasons.client.entity;

import com.einsteinmods.festiveseasons.FestiveSeasons;
import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.EquineRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Unit;

/**
 * "Horse bells": a leather collar with five small gold bells round the neck of adult horses,
 * donkeys and mules. Placed in the pose of {@code head_parts} ({@code
 * AbstractEquineModel#createBodyMesh}: neck box x -2.05..1.95, y -6..6, z -2..5, mane z
 * 5.01..7.01), so it follows every nod, the grazing head and rearing; the model root carries each
 * renderer's mesh scale (horse 1.1, donkey 0.87, mule 0.92).
 *
 * <p>The strap runs round the lower neck just above the body (y -1..1) inflated 0.5, outside
 * vanilla's neck and its horse armor shell (no inflation there) and away from the saddle's bridle
 * (head, 0.22) and reins (only shown while ridden, behind the neck at this height); the mane pokes
 * through it. The bells hang 0.9 in front of and beside the strap. One model submit per adult
 * horse, donkey or mule per frame while the look is on; babies (other models) stay vanilla.
 */
final class HorseBellsLayer<S extends EquineRenderState, M extends EntityModel<S>>
    extends RenderLayer<S, M> {
  private static final Identifier TEXTURE = FestiveSeasons.id("textures/entity/horse_bells.png");
  private static final int TEXTURE_SIZE = 32;
  private static final String HEAD_PARTS = "head_parts";
  private static final float BELL = 1.5F;

  private static final Model.Simple COLLAR =
      new Model.Simple(createCollar().bakeRoot(), RenderTypes::entityCutout);

  private final RenderType renderType = RenderTypes.entityCutout(TEXTURE);

  HorseBellsLayer(RenderLayerParent<S, M> renderer) {
    super(renderer);
  }

  private static LayerDefinition createCollar() {
    MeshDefinition mesh = new MeshDefinition();
    CubeListBuilder collar =
        CubeListBuilder.create()
            .texOffs(0, 0)
            .addBox(-2.05F, -1.0F, -2.0F, 4.0F, 2.0F, 7.0F, new CubeDeformation(0.5F))
            .texOffs(0, 16);
    // One bell under the throat, two along each side; their tops sit inside the strap.
    collar.addBox(-0.8F, 1.0F, -3.4F, BELL, BELL, BELL);
    for (float z : new float[] {0.0F, 3.0F}) {
      collar.addBox(2.25F, 1.0F, z, BELL, BELL, BELL);
      collar.addBox(-3.85F, 1.0F, z, BELL, BELL, BELL);
    }
    mesh.getRoot().addOrReplaceChild("collar", collar, PartPose.ZERO);
    return LayerDefinition.create(mesh, TEXTURE_SIZE, TEXTURE_SIZE);
  }

  @Override
  public void submit(
      PoseStack poseStack,
      SubmitNodeCollector submitNodeCollector,
      int lightCoords,
      S state,
      float yRot,
      float xRot) {
    if (state.isBaby || state.isInvisible || !FestiveSeasonsState.look().horseBells()) {
      return;
    }
    poseStack.pushPose();
    M parent = getParentModel();
    parent.root().translateAndRotate(poseStack);
    parent.root().getChild(HEAD_PARTS).translateAndRotate(poseStack);
    submitNodeCollector
        .order(ScarfLayers.ORDER)
        .submitModel(
            COLLAR,
            Unit.INSTANCE,
            poseStack,
            renderType,
            lightCoords,
            LivingEntityRenderer.getOverlayCoords(state, 0.0F),
            ScarfLayers.UNTINTED,
            null,
            state.outlineColor);
    poseStack.popPose();
  }
}
