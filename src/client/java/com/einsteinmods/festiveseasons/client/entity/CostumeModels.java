package com.einsteinmods.festiveseasons.client.entity;

import java.util.function.BiConsumer;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import org.jspecify.annotations.Nullable;

/**
 * The baked head and body pieces of every {@link Costume}, built once on first use (not in the
 * enum's constructor: {@link CostumeShapes} switches on the enum, which needs it initialised).
 * Pieces never move relative to their anchor, so the models are static and shared by every
 * villager.
 */
final class CostumeModels {
  private static final int TEXTURE_SIZE = 64;

  private static final Model.@Nullable Simple[] HEADS = bake(CostumeShapes::head);
  private static final Model.@Nullable Simple[] BODIES = bake(CostumeShapes::body);

  private CostumeModels() {}

  /** Head pieces of {@code costume}, drawn in head space, or null when it has none. */
  static Model.@Nullable Simple head(Costume costume) {
    return HEADS[costume.ordinal()];
  }

  /** Body pieces of {@code costume}, drawn in model root space, or null when it has none. */
  static Model.@Nullable Simple body(Costume costume) {
    return BODIES[costume.ordinal()];
  }

  /** One piece: a box at {@code x, y, z} of size {@code w, h, d} on a part posed by pivot/rot. */
  static void box(
      PartDefinition root,
      String name,
      int u,
      int v,
      float x,
      float y,
      float z,
      float w,
      float h,
      float d,
      float inflate,
      float pivotX,
      float pivotY,
      float pivotZ,
      float rotX,
      float rotY,
      float rotZ) {
    root.addOrReplaceChild(
        name,
        CubeListBuilder.create()
            .texOffs(u, v)
            .addBox(x, y, z, w, h, d, new CubeDeformation(inflate)),
        PartPose.offsetAndRotation(pivotX, pivotY, pivotZ, rotX, rotY, rotZ));
  }

  private static Model.@Nullable Simple[] bake(BiConsumer<Costume, PartDefinition> shapes) {
    Costume[] costumes = Costume.values();
    Model.@Nullable Simple[] models = new Model.Simple[costumes.length];
    for (Costume costume : costumes) {
      MeshDefinition mesh = new MeshDefinition();
      shapes.accept(costume, mesh.getRoot());
      ModelPart root = LayerDefinition.create(mesh, TEXTURE_SIZE, TEXTURE_SIZE).bakeRoot();
      // getAllParts lists the root itself first: one entry means no piece at all.
      models[costume.ordinal()] =
          root.getAllParts().size() > 1 ? new Model.Simple(root, RenderTypes::entityCutout) : null;
    }
    return models;
  }
}
