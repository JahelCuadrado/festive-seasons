package com.einsteinmods.festiveseasons.core;

/**
 * Halloween night visitors, seen only by the local player: a few bats fluttering past every little
 * while, a whole flock now and then, and a glowing spirit floating near the ground. Pure timing and
 * shape rules; the client draws them as particles ({@code client/night/}).
 */
public final class NightVisitors {
  /** Two to five minutes between bat flocks, at 20 ticks per second. */
  public static final int BAT_MIN_DELAY = 2_400;

  public static final int BAT_MAX_DELAY = 6_000;

  /** Twenty to fifty seconds between a few loose bats (user, 2026-12-22: bats more often). */
  public static final int LOOSE_BAT_MIN_DELAY = 400;

  public static final int LOOSE_BAT_MAX_DELAY = 1_000;

  public static final int MAX_LOOSE_BATS = 3;

  /** A minute and a half to four minutes between spirits (user, 2026-12-22: never saw one). */
  public static final int SPIRIT_MIN_DELAY = 1_800;

  public static final int SPIRIT_MAX_DELAY = 4_800;

  /** Ticks until the next try when no spot in sight was fit for a spirit. */
  public static final int SPIRIT_RETRY_DELAY = 200;

  /** Eight to twenty-five seconds between pairs of eyes among the leaves. */
  public static final int EYES_MIN_DELAY = 160;

  public static final int EYES_MAX_DELAY = 500;

  /** Ticks until the next try when no dark leaves were in sight. */
  public static final int EYES_RETRY_DELAY = 60;

  /** Two to six minutes of night between the howls of a far-off wolf. */
  public static final int HOWL_MIN_DELAY = 2_400;

  public static final int HOWL_MAX_DELAY = 7_200;

  /** Two to five minutes of daylight between crows. */
  public static final int CAW_MIN_DELAY = 2_400;

  public static final int CAW_MAX_DELAY = 6_000;

  /** Five to twelve minutes between sleigh bells, besides those of Santa's own flight. */
  public static final int BELLS_MIN_DELAY = 6_000;

  public static final int BELLS_MAX_DELAY = 14_400;

  /** Bats beat their wings out of step by up to this many ticks. */
  public static final int BAT_PHASES = 10;

  /** How open a pair of eyes is: shut (not drawn), half shut or wide open. */
  public static final int EYES_SHUT = 0;

  public static final int EYES_HALF = 1;
  public static final int EYES_OPEN = 2;

  /** Ticks the lids take to open at first and to shut at the end. */
  public static final int EYES_LID_TICKS = 4;

  private static final int BLINK_EVERY = 52;
  private static final int BLINK_TICKS = 6;

  /** A big swarm, not a handful (user, 2026-12-18). */
  public static final int MIN_BATS = 20;

  public static final int MAX_BATS = 32;

  private NightVisitors() {}

  /** Ticks until the next visitor, from a roll in [0, 1) and its range. */
  public static int delay(double roll, int min, int max) {
    return min + (int) (Math.max(0.0, Math.min(roll, 1.0 - 1e-9)) * (max - min + 1));
  }

  /**
   * How open the eyes are at {@code age} of {@code lifetime} ticks: they open and shut through half
   * open and blink every few seconds, {@code phase} shifting each pair's blinks.
   */
  public static int eyelids(int age, int lifetime, int phase) {
    if (age <= 0 || age >= lifetime) {
      return EYES_SHUT;
    }
    if (age < EYES_LID_TICKS || lifetime - age < EYES_LID_TICKS) {
      return EYES_HALF;
    }
    int blink = Math.floorMod(age + phase, BLINK_EVERY);
    if (blink >= BLINK_TICKS) {
      return EYES_OPEN;
    }
    return blink == BLINK_TICKS / 2 || blink == BLINK_TICKS / 2 - 1 ? EYES_SHUT : EYES_HALF;
  }

  /**
   * Opacity or size factor 0..1 at {@code age} of {@code lifetime} ticks: rising over the first
   * {@code fade} ticks, falling over the last {@code fade}, so nothing pops in or out. Spirits use
   * it as opacity; bats as size, so they shrink away as distance does (seen fading, they looked
   * like they vanished in the air: user, 2026-12-22).
   */
  public static float fade(int age, int lifetime, int fade) {
    if (age <= 0 || age >= lifetime) {
      return 0.0F;
    }
    float in = Math.min(1.0F, age / (float) fade);
    float out = Math.min(1.0F, (lifetime - age) / (float) fade);
    return Math.min(in, out);
  }
}
