package com.einsteinmods.festiveseasons.client.model;

import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadAtlas;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.Material;

/**
 * Bakes a quad's normalized (0..1) UVs onto a block-atlas sprite without reading its pixels.
 *
 * <p>Fabric's {@code materialBake} reads the sprite's image to pick the chunk layer ({@code
 * ModelHelper#computeTransparency}). On a resource reload the chunk builder threads still mesh
 * sections with the old models for a moment after the new atlas is uploaded and the old images are
 * freed, so that read threw "Image is not allocated" and crashed the client (user's test instance,
 * 2026-12-21). Here the layer comes from a stored value or the caller, never the image.
 *
 * <p>Cost: four UV writes and three field sets per quad, no allocation.
 */
final class SpriteBake {
  private SpriteBake() {}

  /** Same result as {@code materialBake(material, BAKE_NORMALIZED)}, with {@code layer} given. */
  static void normalized(MutableQuadView quad, Material.Baked material, ChunkSectionLayer layer) {
    TextureAtlasSprite sprite = material.sprite();
    for (int vertex = 0; vertex < 4; vertex++) {
      quad.uv(vertex, sprite.getU(quad.u(vertex)), sprite.getV(quad.v(vertex)));
    }
    quad.atlas(QuadAtlas.BLOCK);
    quad.animated(sprite.contents().isAnimated());
    quad.chunkLayer(layer);
  }

  /**
   * The chunk layer for the whole of {@code material}'s sprite, from the transparency vanilla
   * stores when the sprite loads (no pixel read).
   */
  static ChunkSectionLayer layerOf(Material.Baked material) {
    return ChunkSectionLayer.byTransparency(material.sprite().transparency());
  }
}
