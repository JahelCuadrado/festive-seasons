package com.einsteinmods.festiveseasons.core;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Month;
import java.time.MonthDay;
import org.junit.jupiter.api.Test;

class SeasonWindowTest {
  @Test
  void alwaysIsActiveAllYear() {
    assertTrue(SeasonWindow.ALWAYS.isActive(MonthDay.of(Month.JULY, 15)));
  }

  @Test
  void seasonRunsFromFirstOfDecemberToSixthOfJanuary() {
    SeasonWindow season = SeasonWindow.SEASON_ONLY;
    assertFalse(season.isActive(MonthDay.of(Month.NOVEMBER, 30)));
    assertTrue(season.isActive(MonthDay.of(Month.DECEMBER, 1)));
    assertTrue(season.isActive(MonthDay.of(Month.DECEMBER, 31)));
    assertTrue(season.isActive(MonthDay.of(Month.JANUARY, 1)));
    assertTrue(season.isActive(MonthDay.of(Month.JANUARY, 6)));
    assertFalse(season.isActive(MonthDay.of(Month.JANUARY, 7)));
    assertFalse(season.isActive(MonthDay.of(Month.JULY, 15)));
  }
}
