package com.einsteinmods.festiveseasons.client.model;

import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import com.einsteinmods.festiveseasons.core.PumpkinFaces;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * A carved pumpkin or jack o'lantern that, at Halloween, shows one of several faces picked by its
 * position ({@link PumpkinFaces#pick}); vanilla's face is one of them. Only chunk meshing changes:
 * the item, a worn pumpkin and other entity paths ({@link #collectParts}, untouched) keep vanilla's
 * face, so nothing that has no position flickers between faces. Cost: one hash per pumpkin per
 * chunk rebuild, nothing per frame.
 */
final class PumpkinFacesModel extends WrapperBlockStateModel {
  /** Our faces, index {@code n - 1} for face {@code n}, already turned to this state's facing. */
  private final BlockStateModel[] faces;

  PumpkinFacesModel(BlockStateModel vanilla, List<BlockStateModel> faces) {
    super(vanilla);
    if (faces.size() != PumpkinFaces.OWN_FACES) {
      throw new IllegalArgumentException("expected " + PumpkinFaces.OWN_FACES + " faces");
    }
    this.faces = faces.toArray(BlockStateModel[]::new);
  }

  private BlockStateModel at(BlockPos pos) {
    if (!FestiveSeasonsState.look().halloween().pumpkinFaces()) {
      return wrapped;
    }
    int face = PumpkinFaces.pick(pos.getX(), pos.getY(), pos.getZ());
    return face == PumpkinFaces.VANILLA_FACE ? wrapped : faces[face - 1];
  }

  @Override
  public void emitQuads(
      QuadEmitter emitter,
      BlockAndTintGetter level,
      BlockPos pos,
      BlockState state,
      RandomSource random,
      Predicate<@Nullable Direction> cullTest) {
    at(pos).emitQuads(emitter, level, pos, state, random, cullTest);
  }

  @Override
  public @Nullable Object createGeometryKey(
      BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
    return at(pos).createGeometryKey(level, pos, state, random);
  }
}
