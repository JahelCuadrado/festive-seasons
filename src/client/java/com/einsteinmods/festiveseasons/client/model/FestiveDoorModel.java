package com.einsteinmods.festiveseasons.client.model;

import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * The upper half of a door with a wreath hanging on both of its faces. Where the faces are comes
 * from vanilla's own outline ({@code DoorBlock#getShape}, which depends only on the state), worked
 * out once when the model is baked; meshing only emits two quads.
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
    if (!FestiveSeasonsState.look().doorWreaths()) {
      return;
    }
    FestiveLeavesModel.overlay(emitter, frontFace, frontDepth, sprites.doorWreath(), WHITE);
    emitter.emit();
    FestiveLeavesModel.overlay(emitter, backFace, backDepth, sprites.doorWreath(), WHITE);
    emitter.emit();
  }
}
