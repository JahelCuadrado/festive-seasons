package com.einsteinmods.festiveseasons.core;

import java.time.MonthDay;
import org.jspecify.annotations.Nullable;

/**
 * Which holiday look the player wants. {@link #AUTOMATIC} follows the calendar ({@link Holiday}
 * windows) and shows vanilla between holidays; {@link #CHRISTMAS} and {@link #HALLOWEEN} keep that
 * look all year; {@link #NONE} always shows vanilla.
 */
public enum HolidayChoice {
  AUTOMATIC,
  CHRISTMAS,
  HALLOWEEN,
  NONE;

  /** The holiday shown on {@code today}, or null for the vanilla look. */
  public @Nullable Holiday holidayOn(MonthDay today) {
    return switch (this) {
      case AUTOMATIC -> Holiday.on(today);
      case CHRISTMAS -> Holiday.CHRISTMAS;
      case HALLOWEEN -> Holiday.HALLOWEEN;
      case NONE -> null;
    };
  }
}
