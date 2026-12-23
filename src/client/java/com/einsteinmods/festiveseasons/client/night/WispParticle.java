package com.einsteinmods.festiveseasons.client.night;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.LightCoordsUtil;

/** A speck of a spirit's trail: glows, rises a little, shrinks and fades in about a second. */
final class WispParticle extends SingleQuadParticle {
  private static final int LIFETIME = 24;
  private static final float SIZE = 0.12F;
  private static final double RISE = 0.01;

  private final float startAlpha;

  WispParticle(
      ClientLevel level, double x, double y, double z, float alpha, TextureAtlasSprite sprite) {
    super(level, x, y, z, sprite);
    this.startAlpha = alpha * 0.7F;
    this.alpha = startAlpha;
    this.lifetime = LIFETIME;
    this.hasPhysics = false;
    this.quadSize = SIZE;
  }

  @Override
  public void tick() {
    xo = x;
    yo = y;
    zo = z;
    if (age++ >= lifetime) {
      remove();
      return;
    }
    y += RISE;
    float left = 1.0F - age / (float) lifetime;
    alpha = startAlpha * left;
    quadSize = SIZE * (0.4F + 0.6F * left);
  }

  @Override
  protected int getLightCoords(float partialTick) {
    return LightCoordsUtil.FULL_BRIGHT;
  }

  @Override
  protected Layer getLayer() {
    return Layer.TRANSLUCENT;
  }
}
