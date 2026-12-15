package com.einsteinmods.festiveseasons.client.entity;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;

/**
 * What a Christmas snow golem wears, laid out on vanilla's {@code SnowGolemModel} pivots and moved
 * as it moves ({@code SnowGolemModel#setupAnim}): on the head, a copy of the head box carrying the
 * coal face, a carrot nose and a woolly hat with a pompom; round the neck, a scarf that turns with
 * the upper body. Texture: {@code textures/entity/snow_golem/christmas.png}, vanilla box UVs.
 *
 * <p>No box shares a plane with the golem or another box: the head copy is the golem's own head box
 * (identical vertices, drawn over it like vanilla's crack layers), the nose sinks 1/2 into the
 * head, the hat's cuff is 1/2 wider than the head, the scarf 1/2 wider than the body.
 */
final class SnowGolemDressModel extends EntityModel<LivingEntityRenderState> {
  private static final int TEXTURE_SIZE = 64;
  private static final float HEAD_Y = 4.0F;
  private static final float UPPER_BODY_Y = 13.0F;

  /** The upper body turns a quarter as far as the head ({@code SnowGolemModel#setupAnim}). */
  private static final float UPPER_BODY_TURN = 0.25F;

  private final ModelPart head;
  private final ModelPart scarf;

  SnowGolemDressModel() {
    super(createLayer().bakeRoot());
    this.head = root.getChild("head");
    this.scarf = root.getChild("scarf");
  }

  private static LayerDefinition createLayer() {
    MeshDefinition mesh = new MeshDefinition();
    PartDefinition root = mesh.getRoot();
    root.addOrReplaceChild(
        "head",
        CubeListBuilder.create()
            // Vanilla head box: same size and deformation, so the face lies exactly on it.
            .texOffs(0, 0)
            .addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F, new CubeDeformation(-0.5F))
            .texOffs(32, 0)
            .addBox(-0.5F, -4.25F, -7.0F, 1.0F, 1.0F, 4.0F)
            // Wool beanie: +-4 around the +-3.5 head, y -9.5..-6.5 (covers the head's top pixel).
            .texOffs(0, 16)
            .addBox(-4.0F, -9.5F, -4.0F, 8.0F, 3.0F, 8.0F)
            // Pompom, sunk one pixel into the beanie.
            .texOffs(44, 0)
            .addBox(-1.5F, -11.5F, -1.5F, 3.0F, 3.0F, 3.0F),
        PartPose.offset(0.0F, HEAD_Y, 0.0F));
    root.addOrReplaceChild(
        "scarf",
        CubeListBuilder.create()
            .texOffs(0, 36)
            .addBox(-5.0F, -11.0F, -5.0F, 10.0F, 2.0F, 10.0F)
            .texOffs(44, 24)
            .addBox(1.0F, -9.5F, -5.75F, 2.0F, 5.0F, 1.0F),
        PartPose.offset(0.0F, UPPER_BODY_Y, 0.0F));
    return LayerDefinition.create(mesh, TEXTURE_SIZE, TEXTURE_SIZE);
  }

  @Override
  public void setupAnim(LivingEntityRenderState state) {
    super.setupAnim(state);
    head.yRot = state.yRot * Mth.DEG_TO_RAD;
    head.xRot = state.xRot * Mth.DEG_TO_RAD;
    scarf.yRot = state.yRot * Mth.DEG_TO_RAD * UPPER_BODY_TURN;
  }
}
