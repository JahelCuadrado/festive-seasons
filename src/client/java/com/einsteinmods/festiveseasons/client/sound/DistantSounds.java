package com.einsteinmods.festiveseasons.client.sound;

import com.einsteinmods.festiveseasons.FestiveSeasons;
import com.einsteinmods.festiveseasons.client.FestiveLook;
import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import com.einsteinmods.festiveseasons.client.sky.SantaSleigh;
import com.einsteinmods.festiveseasons.core.NightVisitors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;

/**
 * Quiet background sounds from far away, on the Ambient/Environment volume: at Halloween a wolf
 * howls now and then at night and crows caw by day, at Christmas sleigh bells pass by now and then,
 * and always while Santa's sleigh crosses the moon. Only in the Overworld. The clips are made by
 * {@code tools/make_sounds.py}.
 *
 * <p>Per client tick: a settings read, a couple of comparisons and one countdown; the only
 * allocation is the sound instance, every few minutes.
 */
public final class DistantSounds {
  public static final Identifier WOLF_HOWL = FestiveSeasons.id("ambient.wolf_howl");
  public static final Identifier SLEIGH_BELLS = FestiveSeasons.id("ambient.sleigh_bells");

  public static final Identifier CROW_CAW = FestiveSeasons.id("ambient.crow_caw");

  private static final SoundEvent CROW_CAW_EVENT = SoundEvent.createVariableRangeEvent(CROW_CAW);
  private static final SoundEvent WOLF_HOWL_EVENT = SoundEvent.createVariableRangeEvent(WOLF_HOWL);
  private static final SoundEvent SLEIGH_BELLS_EVENT =
      SoundEvent.createVariableRangeEvent(SLEIGH_BELLS);

  private static final float PITCH_SPREAD = 0.06F;

  /** The bells start this long after take-off, to be loudest with the sleigh on the moon. */
  private static final int TAKE_OFF_TICKS = 50;

  private static final int UNSET = -1;

  private static int ticksToHowl = UNSET;
  private static int ticksToCaw = UNSET;
  private static int ticksToBells = UNSET;
  private static boolean sleighWasFlying;

  private DistantSounds() {}

  /** Client tick, after {@link SantaSleigh#tick}: counts down to the next far-off sound. */
  public static void tick(Minecraft minecraft) {
    FestiveLook look = FestiveSeasonsState.look();
    ClientLevel level = minecraft.level;
    boolean halloween = look.halloween().sounds();
    boolean bells = look.sleighBells();
    if ((!halloween && !bells)
        || level == null
        || minecraft.isPaused()
        || level.dimension() != Level.OVERWORLD) {
      return;
    }
    RandomSource random = level.getRandom();
    if (halloween && level.isDarkOutside()) {
      if (ticksToHowl == UNSET) {
        ticksToHowl = howlDelay(random);
      } else if (--ticksToHowl <= 0) {
        ticksToHowl = howlDelay(random);
        howl(minecraft);
      }
    } else if (halloween) {
      if (ticksToCaw == UNSET) {
        ticksToCaw = cawDelay(random);
      } else if (--ticksToCaw <= 0) {
        ticksToCaw = cawDelay(random);
        caw(minecraft);
      }
    }
    if (bells) {
      boolean flying = SantaSleigh.isFlying();
      boolean takingOff = flying && !sleighWasFlying;
      sleighWasFlying = flying;
      if (ticksToBells == UNSET) {
        ticksToBells = bellsDelay(random);
      }
      if (takingOff) {
        ticksToBells = TAKE_OFF_TICKS;
      } else if (--ticksToBells <= 0) {
        ticksToBells = bellsDelay(random);
        ringBells(minecraft);
      }
    }
  }

  /** A crow cawing somewhere around. */
  public static void caw(Minecraft minecraft) {
    play(minecraft, CROW_CAW_EVENT);
  }

  /** A lone wolf howling somewhere far off. */
  public static void howl(Minecraft minecraft) {
    play(minecraft, WOLF_HOWL_EVENT);
  }

  /** A sleigh passing far off, five to seven seconds. */
  public static void ringBells(Minecraft minecraft) {
    play(minecraft, SLEIGH_BELLS_EVENT);
  }

  /** The volume of each sound is in {@code sounds.json}. */
  private static void play(Minecraft minecraft, SoundEvent sound) {
    float pitch = 1.0F + (RandomSource.create().nextFloat() * 2.0F - 1.0F) * PITCH_SPREAD;
    minecraft.getSoundManager().play(SimpleSoundInstance.forLocalAmbience(sound, pitch, 1.0F));
  }

  private static int cawDelay(RandomSource random) {
    return NightVisitors.delay(
        random.nextDouble(), NightVisitors.CAW_MIN_DELAY, NightVisitors.CAW_MAX_DELAY);
  }

  private static int howlDelay(RandomSource random) {
    return NightVisitors.delay(
        random.nextDouble(), NightVisitors.HOWL_MIN_DELAY, NightVisitors.HOWL_MAX_DELAY);
  }

  private static int bellsDelay(RandomSource random) {
    return NightVisitors.delay(
        random.nextDouble(), NightVisitors.BELLS_MIN_DELAY, NightVisitors.BELLS_MAX_DELAY);
  }
}
