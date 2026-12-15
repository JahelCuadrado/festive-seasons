package com.einsteinmods.festiveseasons.client.model;

import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Shows either the vanilla model or its Christmas version (yule log for the cake, poinsettia for
 * the poppy), chosen by one volatile read each time the block is meshed or drawn. Both paths are
 * covered: chunk meshing ({@link #emitQuads}) and entity/block-entity drawing such as the iron
 * golem's flower ({@code BlockStateModelWrapper#update} calls {@link #collectParts}). Changing the
 * setting rebuilds chunks ({@code FestiveLook#meshesDifferFrom}).
 */
final class FestiveSwapModel extends WrapperBlockStateModel {
  private final BlockStateModel festive;
  private final FestiveSwap swap;

  FestiveSwapModel(BlockStateModel vanilla, BlockStateModel festive, FestiveSwap swap) {
    super(vanilla);
    this.festive = festive;
    this.swap = swap;
  }

  private BlockStateModel current() {
    return swap.shows(FestiveSeasonsState.look()) ? festive : wrapped;
  }

  @Override
  public void collectParts(RandomSource random, List<BlockStateModelPart> parts) {
    current().collectParts(random, parts);
  }

  @Override
  public Material.Baked particleMaterial() {
    return current().particleMaterial();
  }

  @Override
  public int materialFlags() {
    return current().materialFlags();
  }

  @Override
  public boolean hasMaterialFlag(int flag) {
    return current().hasMaterialFlag(flag);
  }

  @Override
  public void emitQuads(
      QuadEmitter emitter,
      BlockAndTintGetter level,
      BlockPos pos,
      BlockState state,
      RandomSource random,
      Predicate<@Nullable Direction> cullTest) {
    current().emitQuads(emitter, level, pos, state, random, cullTest);
  }

  @Override
  public @Nullable Object createGeometryKey(
      BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
    return current().createGeometryKey(level, pos, state, random);
  }

  @Override
  public Material.Baked particleMaterial(BlockAndTintGetter level, BlockPos pos, BlockState state) {
    return current().particleMaterial(level, pos, state);
  }

  @Override
  public int materialFlags(
      BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
    return current().materialFlags(level, pos, state, random);
  }

  @Override
  public boolean hasMaterialFlag(
      BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, int flag) {
    return current().hasMaterialFlag(level, pos, state, random, flag);
  }
}
