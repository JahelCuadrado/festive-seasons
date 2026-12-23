package com.einsteinmods.festiveseasons.client.night;

import com.einsteinmods.festiveseasons.core.NightVisitors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.LeavesBlock;

/**
 * A pair of glowing eyes among the leaves: still, turned to the player, blinking now and then
 * ({@link NightVisitors#eyelids}). They shut when the player comes near, when the place is lit up
 * and when their leaves are gone. Per tick: one distance, one block and one light read.
 */
final class EyesParticle extends SingleQuadParticle {
  private static final float SIZE = 0.3F;
  private static final double SHY_DISTANCE = 6.0;

  private final TextureAtlasSprite open;
  private final TextureAtlasSprite half;
  private final BlockPos leaves;
  private final BlockPos front;
  private final int phase;

  EyesParticle(
      ClientLevel level,
      double x,
      double y,
      double z,
      BlockPos leaves,
      BlockPos front,
      int lifetime,
      int phase,
      TextureAtlasSprite open,
      TextureAtlasSprite half) {
    super(level, x, y, z, half);
    this.open = open;
    this.half = half;
    this.leaves = leaves;
    this.front = front;
    this.phase = phase;
    this.lifetime = lifetime;
    this.hasPhysics = false;
    this.quadSize = 0.0F;
  }

  @Override
  public void tick() {
    xo = x;
    yo = y;
    zo = z;
    if (++age >= lifetime) {
      remove();
      return;
    }
    if (lifetime - age > NightVisitors.EYES_LID_TICKS && isScared()) {
      lifetime = age + NightVisitors.EYES_LID_TICKS;
    }
    int lids = NightVisitors.eyelids(age, lifetime, phase);
    quadSize = lids == NightVisitors.EYES_SHUT ? 0.0F : SIZE;
    setSprite(lids == NightVisitors.EYES_OPEN ? open : half);
  }

  private boolean isScared() {
    LocalPlayer player = Minecraft.getInstance().player;
    return player == null
        || player.distanceToSqr(x, y, z) < SHY_DISTANCE * SHY_DISTANCE
        || !(level.getBlockState(leaves).getBlock() instanceof LeavesBlock)
        || level.getBrightness(LightLayer.BLOCK, front) > HalloweenNight.EYES_MAX_LIGHT;
  }

  @Override
  protected Layer getLayer() {
    return Layer.OPAQUE;
  }

  @Override
  protected int getLightCoords(float partialTick) {
    return LightCoordsUtil.FULL_BRIGHT;
  }
}
