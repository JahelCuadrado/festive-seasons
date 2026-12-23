package com.einsteinmods.festiveseasons.client.model;

import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import com.einsteinmods.festiveseasons.core.PaperGarlands;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.StairsShape;
import org.jspecify.annotations.Nullable;

/**
 * Halloween's paper garland under the open front edge of straight stairs, where {@link
 * GarlandModel} hangs the Christmas lights (the two never show together): a string of paper bats
 * and pumpkins by turns, one a block ({@link PaperGarlands}). They glow like paper lanterns (drawn
 * at full brightness, no light in the world). Two block reads and one quad per straight stairs per
 * chunk rebuild.
 */
final class PaperGarlandModel extends WrapperBlockStateModel {
  /** The sprites use their top half. */
  private static final float HEIGHT = 0.5F;

  /** In front of the step, as the Christmas lights: never coplanar with it. */
  private static final float DEPTH = -3.0F / 64.0F;

  private final FestiveSprites sprites;
  private final Direction front;
  private final float bottom;

  private PaperGarlandModel(
      BlockStateModel wrapped, FestiveSprites sprites, Direction front, float bottom) {
    super(wrapped);
    this.sprites = sprites;
    this.front = front;
    this.bottom = bottom;
  }

  /** Wraps a stairs model, or returns it as is when the stairs turn a corner. */
  static BlockStateModel wrap(BlockStateModel model, BlockState state, FestiveSprites sprites) {
    if (state.getValue(StairBlock.SHAPE) != StairsShape.STRAIGHT) {
      return model;
    }
    float bottom = state.getValue(StairBlock.HALF) == Half.TOP ? 1.0F - HEIGHT : 0.0F;
    return new PaperGarlandModel(
        model, sprites, state.getValue(StairBlock.FACING).getOpposite(), bottom);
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
    if (!FestiveSeasonsState.look().halloween().paperGarlands()) {
      return;
    }
    LevelTreeView view = LevelTreeView.over(level);
    int x = pos.getX();
    int y = pos.getY();
    int z = pos.getZ();
    int nextX = x + front.getStepX();
    int nextZ = z + front.getStepZ();
    if (!view.blockAt(nextX, y, nextZ).isAir() || !view.blockAt(nextX, y - 1, nextZ).isAir()) {
      return;
    }
    OverlayQuads.square(
        emitter,
        front,
        0.0F,
        bottom,
        1.0F,
        bottom + HEIGHT,
        DEPTH,
        sprites.paperGarland(PaperGarlands.layout(x, z)),
        0.0F,
        0.0F,
        1.0F,
        HEIGHT);
    OverlayQuads.glow(emitter);
    emitter.emit();
  }

  @Override
  public @Nullable Object createGeometryKey(
      BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
    // Depends on the blocks around, so the geometry cannot be shared between positions.
    return FestiveSeasonsState.look().halloween().paperGarlands()
        ? null
        : wrapped.createGeometryKey(level, pos, state, random);
  }
}
