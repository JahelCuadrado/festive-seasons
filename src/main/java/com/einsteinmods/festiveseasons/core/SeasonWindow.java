package com.einsteinmods.festiveseasons.core;

import java.time.Month;
import java.time.MonthDay;

/**
 * When the Christmas look is shown. {@link #ALWAYS} keeps it on while the mod is installed; {@link
 * #SEASON_ONLY} limits it to 1 December - 6 January (Epiphany), both days included.
 */
public enum SeasonWindow {
  ALWAYS,
  SEASON_ONLY;

  static final MonthDay SEASON_START = MonthDay.of(Month.DECEMBER, 1);
  static final MonthDay SEASON_END = MonthDay.of(Month.JANUARY, 6);

  /** True when the Christmas look should show on {@code today}. */
  public boolean isActive(MonthDay today) {
    if (this == ALWAYS) {
      return true;
    }
    return !today.isBefore(SEASON_START) || !today.isAfter(SEASON_END);
  }
}
