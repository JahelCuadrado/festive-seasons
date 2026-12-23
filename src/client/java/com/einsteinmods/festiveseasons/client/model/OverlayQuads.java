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

  /** Slack for float positions read back from baked quads. */
  private static final float EPSILON = 1.0E-4F;

  private OverlayQuads() {}

  /**
   * True when {@code quad} lies in the block's outer plane on {@code face} with every vertex inside
   * the block: a plain cube face, whose UVs can be set from its position and stay in 0..1. False
   * for anything a resource pack or mod adds past or inside the cube (bushy leaves, tufts): those
   * must be left alone, or {@code materialBake} reads outside the sprite and the chunk mesh throws.
   * Allocation-free.
   */
  static boolean isCubeFace(MutableQuadView quad, Direction face) {
    for (int vertex = 0; vertex < 4; vertex++) {
      float x = quad.x(vertex);
      float y = quad.y(vertex);
      float z = quad.z(vertex);
      if (!inBlock(x) || !inBlock(y) || !inBlock(z)) {
        return false;
      }
      float plane =
          switch (face) {
            case UP -> y - 1.0F;
            case DOWN -> y;
            case NORTH -> z;
            case SOUTH -> z - 1.0F;
            case WEST -> x;
            case EAST -> x - 1.0F;
          };
      if (Math.abs(plane) > EPSILON) {
        return false;
      }
    }
    return true;
  }

  private static boolean inBlock(float value) {
    return value >= -EPSILON && value <= 1.0F + EPSILON;
  }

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
    SpriteBake.normalized(emitter, sprite, ChunkSectionLayer.CUTOUT);
    emitter.color(WHITE, WHITE, WHITE, WHITE);
  }
}
