package com.einsteinmods.festiveseasons.core;

import java.time.Month;
import java.time.MonthDay;
import org.jspecify.annotations.Nullable;

/**
 * A holiday with a look of its own and the days it shows by itself, both ends included. Windows
 * never overlap, so a day belongs to at most one holiday.
 */
public enum Holiday {
  /** 15 October - 5 November: the run-up to Halloween and the Day of the Dead. */
  HALLOWEEN(MonthDay.of(Month.OCTOBER, 15), MonthDay.of(Month.NOVEMBER, 5)),
  /** 1 December - 6 January (Epiphany). */
  CHRISTMAS(MonthDay.of(Month.DECEMBER, 1), MonthDay.of(Month.JANUARY, 6));

  private static final Holiday[] ALL = values();

  private final MonthDay start;
  private final MonthDay end;

  Holiday(MonthDay start, MonthDay end) {
    this.start = start;
    this.end = end;
  }

  /** True when {@code day} is inside this holiday's window (a window may wrap past New Year). */
  boolean contains(MonthDay day) {
    if (start.isAfter(end)) {
      return !day.isBefore(start) || !day.isAfter(end);
    }
    return !day.isBefore(start) && !day.isAfter(end);
  }

  /** The holiday whose window holds {@code day}, or null between holidays. */
  static @Nullable Holiday on(MonthDay day) {
    for (Holiday holiday : ALL) {
      if (holiday.contains(day)) {
        return holiday;
      }
    }
    return null;
  }
}
