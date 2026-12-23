package com.einsteinmods.festiveseasons.client.model;

import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import java.util.Set;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadTransform;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Grass, ferns and bushes covered in snow where snow lands on them ({@link
 * LevelTreeView#snowReachesGround}, the rule of the ground they stand on: under trees and
 * see-through blocks too): every quad of the plant, both halves of tall ones, painted with the
 * snowy copy of its own sprite ({@link SnowPaint}), like the snowy leaves; also vines and glow
 * lichen, sugar cane, bamboo and cactus (the whole stem), saplings, mushrooms and berry bushes
 * (user, 2026-12-21). Flowers and leaf litter keep their colours.
 *
 * <p>Cost: per plant of a rebuilt section, one block read (stems and plants under see-through
 * blocks: up to 16, walking up) and one heightmap read, and one sprite lookup per quad (tinted
 * ones, while the snow grows, one biome colour read). Only while snowy roofs are on. No allocation.
 */
final class SnowyPlantModel extends WrapperBlockStateModel {
  /** The plants that turn white with the snow. */
  private static final Set<Block> SNOWY_PLANTS =
      Set.of(
          Blocks.SHORT_GRASS,
          Blocks.FERN,
          Blocks.TALL_GRASS,
          Blocks.LARGE_FERN,
          Blocks.BUSH,
          Blocks.RED_SHRUB,
          Blocks.FIREFLY_BUSH,
          Blocks.SHORT_DRY_GRASS,
          Blocks.TALL_DRY_GRASS,
          Blocks.DEAD_BUSH,
          Blocks.VINE,
          Blocks.GLOW_LICHEN,
          Blocks.SUGAR_CANE,
          Blocks.BAMBOO,
          Blocks.BAMBOO_SAPLING,
          Blocks.CACTUS,
          Blocks.BROWN_MUSHROOM,
          Blocks.RED_MUSHROOM,
          Blocks.SWEET_BERRY_BUSH);

  private final FestiveSprites sprites;
  private final QuadTransform paintSnow = this::paintSnow;

  private SnowyPlantModel(BlockStateModel wrapped, FestiveSprites sprites) {
    super(wrapped);
    this.sprites = sprites;
  }

  /** True for the plants this model paints. */
  static boolean paints(BlockState state) {
    Block block = state.getBlock();
    return SNOWY_PLANTS.contains(block) || block instanceof SaplingBlock;
  }

  static BlockStateModel wrap(BlockStateModel model, FestiveSprites sprites) {
    return new SnowyPlantModel(model, sprites);
  }

  @Override
  public void emitQuads(
      QuadEmitter emitter,
      BlockAndTintGetter level,
      BlockPos pos,
      BlockState state,
      RandomSource random,
      Predicate<@Nullable Direction> cullTest) {
    if (!FestiveSeasonsState.look().snowyRoofs()
        || !SnowSettling.hasSnow(
            LevelTreeView.over(level).snowReachesGround(pos.getX(), pos.getY(), pos.getZ()), pos)) {
      wrapped.emitQuads(emitter, level, pos, state, random, cullTest);
      return;
    }
    SnowPaint.at(level, pos, state);
    emitter.pushTransform(paintSnow);
    wrapped.emitQuads(emitter, level, pos, state, random, cullTest);
    emitter.popTransform();
    SnowPaint.done();
  }

  @Override
  public @Nullable Object createGeometryKey(
      BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
    // The snow depends on the sky above, so the geometry cannot be shared between positions.
    return FestiveSeasonsState.look().snowyRoofs()
        ? null
        : wrapped.createGeometryKey(level, pos, state, random);
  }

  private boolean paintSnow(MutableQuadView quad) {
    SnowPaint.snow(quad, sprites);
    return true;
  }
}
