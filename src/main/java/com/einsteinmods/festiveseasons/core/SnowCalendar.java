package com.einsteinmods.festiveseasons.core;

import java.time.Month;
import java.time.MonthDay;

/**
 * How white the snow is on a given day: it starts as a faint white on 1 December and grows every
 * day until it covers everything on 15 December, then stays until the Christmas look ends (6
 * January, {@link Holiday#CHRISTMAS}). Any day outside that ramp is full cover: the snow only shows
 * while the Christmas look does, so a day out of the window means the player chose Christmas by
 * hand and gets the finished look.
 */
public final class SnowCalendar {
  /** The first day with snow: every texture a little whiter. */
  static final MonthDay FIRST_FLAKES = MonthDay.of(Month.DECEMBER, 1);

  /** The first day everything is white. */
  static final MonthDay FULL_COVER = MonthDay.of(Month.DECEMBER, 15);

  /** Days from the first flakes to full cover, both included. */
  private static final int RAMP_DAYS =
      FULL_COVER.getDayOfMonth() - FIRST_FLAKES.getDayOfMonth() + 1;

  private SnowCalendar() {}

  /** How far every texture is mixed towards snow on {@code day}: above 0, at most 1. */
  public static float coverage(MonthDay day) {
    if (day.getMonth() != Month.DECEMBER || !day.isBefore(FULL_COVER)) {
      return 1.0F;
    }
    return (day.getDayOfMonth() - FIRST_FLAKES.getDayOfMonth() + 1) / (float) RAMP_DAYS;
  }
}
