package com.einsteinmods.festiveseasons.client.night;

import com.einsteinmods.festiveseasons.FestiveSeasons;
import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import com.einsteinmods.festiveseasons.client.HalloweenLook;
import com.einsteinmods.festiveseasons.core.NightVisitors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Halloween night visitors for the local player only (no entities, nothing in the world): now and
 * then one to three bats ({@link ModelBatParticle}) flutter past, more rarely a whole flock, and a
 * {@link SpiritParticle} floats near the ground some way in front of the player; {@link
 * EyesParticle}s open among dark leaves. Only at night, in a dimension with a day cycle, while the
 * game is not paused; bats only when the player is under the open sky.
 *
 * <p>Cost: one countdown per visitor per client tick ({@link #tick}), nothing else while none is
 * due. A visit adds a few bats, a flock (20-32) or one spirit (plus its trail, one tiny particle
 * every 3 ticks) to vanilla's particle engine for 10-15 seconds; sprites are looked up only then. A
 * pair of eyes casts up to {@link #EYES_TRIES} rays every few seconds. A spirit looks at up to
 * {@link #SPIRIT_TRIES} spots, one heightmap read and one line-of-sight ray each, every minute or
 * more.
 */
public final class HalloweenNight {
  private static final Identifier SPIRIT_SPRITE = FestiveSeasons.id("spirit");
  private static final Identifier WISP_SPRITE = FestiveSeasons.id("spirit_wisp");

  /** Bats start this far from the player and fly off to as far beyond. */
  private static final double FLOCK_REACH = 52.0;

  /** They cross this far in front of the player, not over the head where nobody looks. */
  private static final double CROSSING_AHEAD = 9.0;

  private static final double FLOCK_SIDE_OFFSET = 6.0;
  private static final double FLOCK_MIN_HEIGHT = 4.0;
  private static final double FLOCK_EXTRA_HEIGHT = 4.0;
  private static final double FLOCK_SPEED = 0.35;

  /** Swarm shape around its centre: long along the flight, wide across, flat in height. */
  private static final double FLOCK_SPREAD_ALONG = 5.0;

  private static final double FLOCK_SPREAD_ACROSS = 3.5;
  private static final double FLOCK_SPREAD_UP = 1.5;

  /** Each bat flies at the flock's speed give or take this share, so the swarm stretches. */
  private static final double FLOCK_SPEED_JITTER = 0.15;

  /** Loose bats fly lower and closer than a flock. */
  private static final double LOOSE_MIN_HEIGHT = 1.5;

  private static final double LOOSE_EXTRA_HEIGHT = 3.0;
  private static final double LOOSE_SPREAD = 1.5;

  private static final double SPIRIT_MIN_DISTANCE = 9.0;
  private static final double SPIRIT_EXTRA_DISTANCE = 9.0;

  /** Spirits show up within this angle of where the player looks. */
  private static final float SPIRIT_HALF_VIEW = 35.0F * Mth.DEG_TO_RAD;

  /** Highest step between the player's feet and the spirit's ground. */
  private static final int SPIRIT_MAX_STEP = 6;

  private static final int SPIRIT_TRIES = 8;

  /** Not the plain heightmap: under trees it put spirits on top of the canopy, out of sight. */
  private static final Heightmap.Types SPIRIT_GROUND = Heightmap.Types.MOTION_BLOCKING_NO_LEAVES;

  private static final double SPIRIT_HOVER = 1.0;
  private static final double SPIRIT_DRIFT = 0.02;
  private static final int SPIRIT_MIN_LIFETIME = 200;
  private static final int SPIRIT_EXTRA_LIFETIME = 60;

  /** Eyes only open where no lamp shines. */
  static final int EYES_MAX_LIGHT = 3;

  private static final Identifier EYES_OPEN_SPRITE = FestiveSeasons.id("eyes_open");
  private static final Identifier EYES_HALF_SPRITE = FestiveSeasons.id("eyes_half");
  private static final double EYES_MIN_DISTANCE = 8.0;
  private static final double EYES_MAX_DISTANCE = 24.0;
  private static final float EYES_HALF_VIEW = 40.0F * Mth.DEG_TO_RAD;

  /** Rays go from a little downwards to into the treetops. */
  private static final float EYES_LOWEST = -8.0F * Mth.DEG_TO_RAD;

  private static final float EYES_HIGHEST = 20.0F * Mth.DEG_TO_RAD;
  private static final int EYES_TRIES = 8;

  /** Out of the leaves, so the turned quad does not sink into them. */
  private static final double EYES_OUT = 0.12;

  private static final int EYES_MIN_LIFETIME = 140;
  private static final int EYES_EXTRA_LIFETIME = 120;
  private static final int UNSET = -1;

  private static int ticksToBats = UNSET;
  private static int ticksToLooseBats = UNSET;
  private static int ticksToSpirit = UNSET;
  private static int ticksToEyes = UNSET;

  private HalloweenNight() {}

  /** Client tick: counts down to the next visitor and sends it when due. */
  public static void tick(Minecraft minecraft) {
    HalloweenLook look = FestiveSeasonsState.look().halloween();
    ClientLevel level = minecraft.level;
    LocalPlayer player = minecraft.player;
    if ((!look.batFlocks() && !look.nightSpirits() && !look.watchingEyes())
        || level == null
        || player == null
        || minecraft.isPaused()
        || !level.isDarkOutside()) {
      return;
    }
    RandomSource random = level.getRandom();
    if (look.batFlocks()) {
      if (ticksToBats == UNSET) {
        ticksToBats = batDelay(random);
      } else if (--ticksToBats <= 0) {
        ticksToBats = batDelay(random);
        if (level.canSeeSky(BlockPos.containing(player.getEyePosition()))) {
          sendFlockPast(minecraft, level, player);
        }
      }
      if (ticksToLooseBats == UNSET) {
        ticksToLooseBats = looseBatDelay(random);
      } else if (--ticksToLooseBats <= 0) {
        ticksToLooseBats = looseBatDelay(random);
        if (level.canSeeSky(BlockPos.containing(player.getEyePosition()))) {
          sendLooseBats(minecraft, level, player);
        }
      }
    }
    if (look.nightSpirits()) {
      if (ticksToSpirit == UNSET) {
        ticksToSpirit = spiritDelay(random);
      } else if (--ticksToSpirit <= 0) {
        ticksToSpirit =
            sendSpirit(minecraft, level, player)
                ? spiritDelay(random)
                : NightVisitors.SPIRIT_RETRY_DELAY;
      }
    }
    if (look.watchingEyes()) {
      if (ticksToEyes == UNSET) {
        ticksToEyes = eyesDelay(random);
      } else if (--ticksToEyes <= 0) {
        ticksToEyes =
            sendEyes(minecraft, level, player) ? eyesDelay(random) : NightVisitors.EYES_RETRY_DELAY;
      }
    }
  }

  /** A flock crossing the sky in front of the player. */
  public static void sendFlockPast(Minecraft minecraft, ClientLevel level, LocalPlayer player) {
    float yaw = player.getYRot() * Mth.DEG_TO_RAD;
    double x = player.getX() - Mth.sin(yaw) * CROSSING_AHEAD;
    double z = player.getZ() + Mth.cos(yaw) * CROSSING_AHEAD;
    sendFlock(minecraft, level, x, player.getEyeY(), z, 1.0);
  }

  /** One to three bats fluttering past low in front of the player. */
  public static void sendLooseBats(Minecraft minecraft, ClientLevel level, LocalPlayer player) {
    RandomSource random = level.getRandom();
    float yaw = player.getYRot() * Mth.DEG_TO_RAD;
    sendBats(
        minecraft,
        level,
        player.getX() - Mth.sin(yaw) * CROSSING_AHEAD,
        player.getEyeY() + LOOSE_MIN_HEIGHT + random.nextDouble() * LOOSE_EXTRA_HEIGHT,
        player.getZ() + Mth.cos(yaw) * CROSSING_AHEAD,
        FLOCK_SPEED,
        1 + random.nextInt(NightVisitors.MAX_LOOSE_BATS),
        LOOSE_SPREAD,
        LOOSE_SPREAD,
        LOOSE_SPREAD / 2.0);
  }

  /**
   * A flock crossing over the point x, y, z (y: eye height) in a random direction, at {@code
   * speedFactor} times the normal speed (the showcase slows it down to photograph it).
   */
  public static void sendFlock(
      Minecraft minecraft, ClientLevel level, double x, double y, double z, double speedFactor) {
    RandomSource random = level.getRandom();
    sendBats(
        minecraft,
        level,
        x + spread(random, FLOCK_SIDE_OFFSET),
        y + FLOCK_MIN_HEIGHT + random.nextDouble() * FLOCK_EXTRA_HEIGHT,
        z + spread(random, FLOCK_SIDE_OFFSET),
        FLOCK_SPEED * speedFactor,
        NightVisitors.MIN_BATS
            + random.nextInt(NightVisitors.MAX_BATS - NightVisitors.MIN_BATS + 1),
        FLOCK_SPREAD_ALONG,
        FLOCK_SPREAD_ACROSS,
        FLOCK_SPREAD_UP);
  }

  /** {@code bats} bats whose middle passes through x, y, z halfway along their flight. */
  private static void sendBats(
      Minecraft minecraft,
      ClientLevel level,
      double x,
      double y,
      double z,
      double speed,
      int bats,
      double spreadAlong,
      double spreadAcross,
      double spreadUp) {
    RandomSource random = level.getRandom();
    float angle = random.nextFloat() * Mth.TWO_PI;
    double dirX = Mth.cos(angle);
    double dirZ = Mth.sin(angle);
    double startX = x - dirX * FLOCK_REACH;
    double startZ = z - dirZ * FLOCK_REACH;
    int lifetime = (int) (2.0 * FLOCK_REACH / speed);
    for (int i = 0; i < bats; i++) {
      double own = speed * (1.0 + spread(random, FLOCK_SPEED_JITTER));
      double along = spread(random, spreadAlong);
      double across = spread(random, spreadAcross);
      double batX = startX + dirX * along - dirZ * across;
      double batY = y + spread(random, spreadUp);
      double batZ = startZ + dirZ * along + dirX * across;
      BatFlight flight =
          new BatFlight(
              dirX * own,
              (random.nextDouble() - 0.5) * 0.02,
              dirZ * own,
              lifetime,
              random.nextInt(NightVisitors.BAT_PHASES));
      minecraft.particleEngine.add(new ModelBatParticle(level, batX, batY, batZ, flight));
    }
  }

  /** A spirit hovering over the ground (or the floor under the trees) at x, z. */
  public static void sendSpiritAt(Minecraft minecraft, ClientLevel level, double x, double z) {
    RandomSource random = level.getRandom();
    int groundY = level.getHeight(SPIRIT_GROUND, Mth.floor(x), Mth.floor(z));
    TextureAtlas atlas = minecraft.getAtlasManager().getAtlasOrThrow(AtlasIds.PARTICLES);
    float drift = random.nextFloat() * Mth.TWO_PI;
    minecraft.particleEngine.add(
        new SpiritParticle(
            level,
            x,
            groundY + SPIRIT_HOVER,
            z,
            Mth.cos(drift) * SPIRIT_DRIFT,
            Mth.sin(drift) * SPIRIT_DRIFT,
            SPIRIT_MIN_LIFETIME + random.nextInt(SPIRIT_EXTRA_LIFETIME),
            atlas.getSprite(SPIRIT_SPRITE),
            atlas.getSprite(WISP_SPRITE)));
  }

  /**
   * A spirit in front of the player, on ground at about the player's height and in plain sight.
   * False when no such spot was found (in a cave, facing a wall): nothing is sent then.
   */
  public static boolean sendSpirit(Minecraft minecraft, ClientLevel level, LocalPlayer player) {
    RandomSource random = level.getRandom();
    Vec3 eyes = player.getEyePosition();
    for (int attempt = 0; attempt < SPIRIT_TRIES; attempt++) {
      float yaw = player.getYRot() * Mth.DEG_TO_RAD + (float) spread(random, SPIRIT_HALF_VIEW);
      double distance = SPIRIT_MIN_DISTANCE + random.nextDouble() * SPIRIT_EXTRA_DISTANCE;
      double x = player.getX() - Mth.sin(yaw) * distance;
      double z = player.getZ() + Mth.cos(yaw) * distance;
      if (!level.getChunkSource().hasChunk(Mth.floor(x) >> 4, Mth.floor(z) >> 4)) {
        continue;
      }
      int ground = level.getHeight(SPIRIT_GROUND, Mth.floor(x), Mth.floor(z));
      if (Math.abs(ground - player.getBlockY()) <= SPIRIT_MAX_STEP
          && inSight(level, player, eyes, new Vec3(x, ground + SPIRIT_HOVER, z))) {
        sendSpiritAt(minecraft, level, x, z);
        return true;
      }
    }
    return false;
  }

  /**
   * A pair of eyes on the first dark leaves a ray from the player meets, some way off. False when
   * none was found (no trees in sight, all lit): nothing is sent then.
   */
  public static boolean sendEyes(Minecraft minecraft, ClientLevel level, LocalPlayer player) {
    RandomSource random = level.getRandom();
    Vec3 from = player.getEyePosition();
    for (int attempt = 0; attempt < EYES_TRIES; attempt++) {
      float yaw = player.getYRot() * Mth.DEG_TO_RAD + (float) spread(random, EYES_HALF_VIEW);
      float up = Mth.lerp(random.nextFloat(), EYES_LOWEST, EYES_HIGHEST);
      Vec3 reach =
          new Vec3(-Mth.sin(yaw) * Mth.cos(up), Mth.sin(up), Mth.cos(yaw) * Mth.cos(up))
              .scale(EYES_MAX_DISTANCE);
      BlockHitResult hit =
          level.clip(
              new ClipContext(
                  from, from.add(reach), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
      Direction face = hit.getDirection();
      BlockPos front = hit.getBlockPos().relative(face);
      if (hit.getType() == HitResult.Type.BLOCK
          && face.getAxis().isHorizontal()
          && hit.getLocation().distanceToSqr(from) >= EYES_MIN_DISTANCE * EYES_MIN_DISTANCE
          && level.getBlockState(hit.getBlockPos()).getBlock() instanceof LeavesBlock
          && level.getBrightness(LightLayer.BLOCK, front) <= EYES_MAX_LIGHT) {
        addEyes(minecraft, level, hit, front);
        return true;
      }
    }
    return false;
  }

  private static void addEyes(
      Minecraft minecraft, ClientLevel level, BlockHitResult hit, BlockPos front) {
    RandomSource random = level.getRandom();
    TextureAtlas atlas = minecraft.getAtlasManager().getAtlasOrThrow(AtlasIds.PARTICLES);
    Vec3 spot = hit.getLocation();
    minecraft.particleEngine.add(
        new EyesParticle(
            level,
            spot.x + hit.getDirection().getStepX() * EYES_OUT,
            spot.y,
            spot.z + hit.getDirection().getStepZ() * EYES_OUT,
            hit.getBlockPos(),
            front,
            EYES_MIN_LIFETIME + random.nextInt(EYES_EXTRA_LIFETIME),
            random.nextInt(EYES_MIN_LIFETIME),
            atlas.getSprite(EYES_OPEN_SPRITE),
            atlas.getSprite(EYES_HALF_SPRITE)));
  }

  private static boolean inSight(ClientLevel level, LocalPlayer player, Vec3 from, Vec3 to) {
    ClipContext ray =
        new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player);
    return level.clip(ray).getType() == HitResult.Type.MISS;
  }

  private static double spread(RandomSource random, double half) {
    return (random.nextDouble() * 2.0 - 1.0) * half;
  }

  private static int batDelay(RandomSource random) {
    return NightVisitors.delay(
        random.nextDouble(), NightVisitors.BAT_MIN_DELAY, NightVisitors.BAT_MAX_DELAY);
  }

  private static int looseBatDelay(RandomSource random) {
    return NightVisitors.delay(
        random.nextDouble(), NightVisitors.LOOSE_BAT_MIN_DELAY, NightVisitors.LOOSE_BAT_MAX_DELAY);
  }

  private static int eyesDelay(RandomSource random) {
    return NightVisitors.delay(
        random.nextDouble(), NightVisitors.EYES_MIN_DELAY, NightVisitors.EYES_MAX_DELAY);
  }

  private static int spiritDelay(RandomSource random) {
    return NightVisitors.delay(
        random.nextDouble(), NightVisitors.SPIRIT_MIN_DELAY, NightVisitors.SPIRIT_MAX_DELAY);
  }
}
