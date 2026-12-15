package com.einsteinmods.festiveseasons.client.model;

import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;

/**
 * Small helpers for the garland wrapper: one quad with a part of a sprite, cut out, white. UVs are
 * always a sub-rectangle of the sprite in 0..1, never past its edge (Fabric's translucency check
 * throws on UVs outside the sprite).
 */
final class OverlayQuads {
  private static final int WHITE = -1;

  private OverlayQuads() {}

  /**
   * A square on {@code side} ({@link MutableQuadView#square}) showing the sprite part {@code u0,
   * v0} (top left) to {@code u1, v1}, left to right and top to bottom of the square.
   */
  static void square(
      QuadEmitter emitter,
      Direction side,
      float left,
      float bottom,
      float right,
      float top,
      float depth,
      Material.Baked sprite,
      float u0,
      float v0,
      float u1,
      float v1) {
    emitter.square(side, left, bottom, right, top, depth);
    uvRectangle(emitter, u0, v0, u1, v1);
    finish(emitter, sprite);
  }

  /** Full brightness, no ambient occlusion, no side shading: garland lights. */
  static void glow(QuadEmitter emitter) {
    emitter.emissive(true);
    emitter.ambientOcclusion(TriState.FALSE);
    emitter.shadeDirectionOverride(Direction.UP);
  }

  /** Vertices 0-3 run top left, bottom left, bottom right, top right (vanilla's order). */
  static void uvRectangle(QuadEmitter emitter, float u0, float v0, float u1, float v1) {
    emitter.uv(0, u0, v0);
    emitter.uv(1, u0, v1);
    emitter.uv(2, u1, v1);
    emitter.uv(3, u1, v0);
  }

  static void finish(QuadEmitter emitter, Material.Baked sprite) {
    emitter.materialBake(sprite, MutableQuadView.BAKE_NORMALIZED);
    emitter.color(WHITE, WHITE, WHITE, WHITE);
    emitter.chunkLayer(ChunkSectionLayer.CUTOUT);
  }
}
