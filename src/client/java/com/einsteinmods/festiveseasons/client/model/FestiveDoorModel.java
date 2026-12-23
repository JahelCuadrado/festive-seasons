package com.einsteinmods.festiveseasons.client.model;

import com.einsteinmods.festiveseasons.client.FestiveLook;
import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.Renderer;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableMesh;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.SimpleModelWrapper;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * The upper half of a door with a wreath hanging on both of its faces: green with a bow at
 * Christmas, dry leaves with a little pumpkin at Halloween. Where the faces are comes from
 * vanilla's own outline ({@code DoorBlock#getShape}, which depends only on the state), worked out
 * once when the model is baked; meshing only emits two quads. The same two quads are also baked
 * into a model part for {@link #collectParts}: mods that draw the door themselves while it swings
 * (Fancy World Animations hides the block and draws its parts) would otherwise show it without the
 * wreath for the length of the animation.
 */
final class FestiveDoorModel extends WrapperBlockStateModel {
  /** The wreath hangs 1/16 in front of the door, like a real one on its hook. */
  private static final float WREATH_GAP = 1.0F / 16.0F;

  private static final int WHITE = -1;

  private final FestiveSprites sprites;
  private final Direction frontFace;
  private final float frontDepth;
  private final Direction backFace;
  private final float backDepth;
  private final BlockStateModelPart christmasPart;
  private final BlockStateModelPart leafPart;

  private FestiveDoorModel(
      BlockStateModel wrapped,
      FestiveSprites sprites,
      Direction frontFace,
      float frontDepth,
      Direction backFace,
      float backDepth) {
    super(wrapped);
    this.sprites = sprites;
    this.frontFace = frontFace;
    this.frontDepth = frontDepth;
    this.backFace = backFace;
    this.backDepth = backDepth;
    this.christmasPart = bakeWreathPart(sprites.doorWreath());
    this.leafPart = bakeWreathPart(sprites.leafWreath());
  }

  /** The two wreath quads as vanilla baked quads, for {@link #collectParts}. Once per bake. */
  private BlockStateModelPart bakeWreathPart(Material.Baked wreath) {
    MutableMesh mesh = Renderer.get().mutableMesh();
    QuadEmitter emitter = mesh.emitter();
    emitWreaths(emitter, wreath);
    QuadCollection.Builder quads = new QuadCollection.Builder();
    mesh.forEach(quad -> quads.addUnculledFace(quad.toBakedQuad(wreath.sprite())));
    return new SimpleModelWrapper(quads.build(), false, wreath);
  }

  private void emitWreaths(QuadEmitter emitter, Material.Baked wreath) {
    FestiveLeavesModel.overlay(emitter, frontFace, frontDepth, wreath, WHITE);
    emitter.emit();
    FestiveLeavesModel.overlay(emitter, backFace, backDepth, wreath, WHITE);
    emitter.emit();
  }

  /** Wraps the model of an upper door half; the faces follow the door's thin axis. */
  static BlockStateModel wrap(BlockStateModel model, BlockState state, FestiveSprites sprites) {
    AABB bounds = state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).bounds();
    boolean thinOnX = bounds.getXsize() < bounds.getZsize();
    Direction negative = thinOnX ? Direction.WEST : Direction.NORTH;
    Direction positive = thinOnX ? Direction.EAST : Direction.SOUTH;
    float minimum = (float) (thinOnX ? bounds.minX : bounds.minZ);
    float maximum = (float) (thinOnX ? bounds.maxX : bounds.maxZ);
    return new FestiveDoorModel(
        model, sprites, negative, minimum - WREATH_GAP, positive, 1.0F - maximum - WREATH_GAP);
  }

  @Override
  public void emitQuads(
      QuadEmitter emitter,
      BlockAndTintGetter level,
      BlockPos pos,
      BlockState state,
      RandomSource random,
      Predicate<@Nullable Direction> cullTest) {
    wrapped.emitQuads(emitter, level, pos, state, random, cullTest);
    FestiveLook look = FestiveSeasonsState.look();
    if (look.doorWreaths()) {
      emitWreaths(emitter, sprites.doorWreath());
    } else if (look.halloween().leafWreaths()) {
      emitWreaths(emitter, sprites.leafWreath());
    }
  }

  @Override
  public void collectParts(RandomSource random, List<BlockStateModelPart> parts) {
    wrapped.collectParts(random, parts);
    FestiveLook look = FestiveSeasonsState.look();
    if (look.doorWreaths()) {
      parts.add(christmasPart);
    } else if (look.halloween().leafWreaths()) {
      parts.add(leafPart);
    }
  }
}
