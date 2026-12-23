package com.einsteinmods.festiveseasons.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Month;
import java.time.MonthDay;
import org.junit.jupiter.api.Test;

class SnowCalendarTest {
  private static float on(Month month, int day) {
    return SnowCalendar.coverage(MonthDay.of(month, day));
  }

  @Test
  void firstOfDecemberHasOnlyAFewFlakes() {
    float first = on(Month.DECEMBER, 1);
    assertTrue(first > 0.0F && first < 0.1F, "1 December: " + first);
  }

  @Test
  void growsEveryDayUntilTheFifteenth() {
    for (int day = 2; day <= 15; day++) {
      assertTrue(on(Month.DECEMBER, day) > on(Month.DECEMBER, day - 1), "day " + day);
    }
  }

  @Test
  void fullFromTheFifteenthToEpiphany() {
    assertEquals(1.0F, on(Month.DECEMBER, 15));
    assertEquals(1.0F, on(Month.DECEMBER, 31));
    assertEquals(1.0F, on(Month.JANUARY, 6));
  }

  @Test
  void fullWhenChristmasIsChosenOutsideItsWindow() {
    assertEquals(1.0F, on(Month.JULY, 10));
  }
}
